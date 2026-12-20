package com.tunisiandelight.blockentity;

import com.tunisiandelight.block.KanounBlock;
import com.tunisiandelight.menu.KanounMenu;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Kanoun (Tunisian clay brazier): coal goes in through a small screen, flint & steel lights it,
 * and the four spots on the grill rack cook anything a vanilla Smoker can, at Smoker speed.
 */
public class KanounBlockEntity extends BlockEntity implements MenuProvider {
    public static final int GRILL_SLOTS = 4;
    public static final int FUEL_SLOT = 4;
    public static final int SLOT_COUNT = 5;

    // ContainerData layout shared with the menu/screen
    public static final int DATA_BURN_TIME = 0;
    public static final int DATA_BURN_TOTAL = 1;
    public static final int DATA_PROGRESS_START = 2;  // 2..5
    public static final int DATA_TOTAL_START = 6;     // 6..9
    public static final int DATA_LIT = 10;
    public static final int DATA_COUNT = 11;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot < GRILL_SLOTS) {
                cookProgress[slot] = 0;
                cookTotal[slot] = 0;
            }
            sync();
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < GRILL_SLOTS ? 1 : 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == FUEL_SLOT ? isFuel(stack) : canGrill(stack);
        }
    };

    private final int[] cookProgress = new int[GRILL_SLOTS];
    private final int[] cookTotal = new int[GRILL_SLOTS];
    @SuppressWarnings("unchecked")
    private final RecipeManager.CachedCheck<net.minecraft.world.Container, SmokingRecipe>[] recipeChecks =
            new RecipeManager.CachedCheck[GRILL_SLOTS];
    private int burnTime = 0;
    private int burnTotal = 0;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == DATA_BURN_TIME) return burnTime;
            if (index == DATA_BURN_TOTAL) return burnTotal;
            if (index == DATA_LIT) return isLit() ? 1 : 0;
            if (index >= DATA_PROGRESS_START && index < DATA_TOTAL_START) return cookProgress[index - DATA_PROGRESS_START];
            if (index >= DATA_TOTAL_START && index < DATA_LIT) return cookTotal[index - DATA_TOTAL_START];
            return 0;
        }

        @Override
        public void set(int index, int value) {
            // Server-authoritative; the client copy is a SimpleContainerData.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public KanounBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.KANOUN.get(), pos, state);
        for (int i = 0; i < GRILL_SLOTS; i++) {
            recipeChecks[i] = RecipeManager.createCheck(RecipeType.SMOKING);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, KanounBlockEntity kanoun) {
        boolean lit = state.getValue(KanounBlock.LIT);
        if (!lit) {
            return;
        }

        // Coal burns steadily while the kanoun is lit, like a real brazier.
        if (kanoun.burnTime > 0) {
            kanoun.burnTime--;
        }
        if (kanoun.burnTime <= 0 && !kanoun.consumeFuel()) {
            level.setBlock(pos, state.setValue(KanounBlock.LIT, Boolean.FALSE), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.2F);
            kanoun.burnTotal = 0;
            kanoun.setChanged();
            return;
        }

        for (int i = 0; i < GRILL_SLOTS; i++) {
            ItemStack stack = kanoun.inventory.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            SimpleContainer wrapper = new SimpleContainer(stack);
            Optional<SmokingRecipe> recipe = kanoun.recipeChecks[i].getRecipeFor(wrapper, level);
            if (recipe.isEmpty()) {
                continue; // already cooked (or not grillable): it just waits on the rack
            }
            if (kanoun.cookTotal[i] <= 0) {
                kanoun.cookTotal[i] = recipe.get().getCookingTime();
            }
            kanoun.cookProgress[i]++;
            if (kanoun.cookProgress[i] >= kanoun.cookTotal[i]) {
                ItemStack result = recipe.get().assemble(wrapper, level.registryAccess());
                kanoun.inventory.setStackInSlot(i, result.copy()); // resets progress via onContentsChanged
                level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.8F, 1.3F);
                if (level instanceof ServerLevel serverLevel) {
                    double[] spot = KanounBlock.grillSpot(i);
                    serverLevel.sendParticles(ParticleTypes.SMOKE,
                            pos.getX() + spot[0], pos.getY() + 0.72D, pos.getZ() + spot[1],
                            4, 0.04D, 0.02D, 0.04D, 0.01D);
                }
            }
        }
        kanoun.setChanged();
    }

    private boolean consumeFuel() {
        ItemStack fuel = inventory.getStackInSlot(FUEL_SLOT);
        if (!isFuel(fuel)) {
            return false;
        }
        int time = ForgeHooks.getBurnTime(fuel, RecipeType.SMOKING);
        if (time <= 0) {
            return false;
        }
        burnTime = time;
        burnTotal = time;
        inventory.extractItem(FUEL_SLOT, 1, false);
        return true;
    }

    /** Called when the player strikes flint & steel on it. Returns false when there is no coal. */
    public boolean tryLight() {
        if (level == null) {
            return false;
        }
        if (burnTime <= 0 && !consumeFuel()) {
            return false;
        }
        level.setBlock(worldPosition, getBlockState().setValue(KanounBlock.LIT, Boolean.TRUE), Block.UPDATE_ALL);
        setChanged();
        return true;
    }

    /** Puts out the fire; any unburnt time on the current coal is kept for the next lighting. */
    public void extinguish() {
        if (level != null) {
            level.setBlock(worldPosition, getBlockState().setValue(KanounBlock.LIT, Boolean.FALSE), Block.UPDATE_ALL);
            setChanged();
        }
    }

    public boolean isLit() {
        return getBlockState().getValue(KanounBlock.LIT);
    }

    public static boolean isFuel(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModTags.KANOUN_FUEL);
    }

    /** True for anything with a vanilla/modded Smoker recipe. */
    public boolean canGrill(ItemStack stack) {
        if (stack.isEmpty() || level == null) {
            return false;
        }
        return level.getRecipeManager().getRecipeFor(RecipeType.SMOKING, new SimpleContainer(stack), level).isPresent();
    }

    /** Places one of the held item onto a free grill spot. */
    public boolean addToGrill(Player player, ItemStack held) {
        if (!canGrill(held)) {
            return false;
        }
        for (int i = 0; i < GRILL_SLOTS; i++) {
            if (inventory.getStackInSlot(i).isEmpty()) {
                inventory.setStackInSlot(i, held.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                return true;
            }
        }
        return false;
    }

    /** Takes one finished (no longer grillable) item off the rack, if any. */
    public boolean takeCooked(Player player) {
        for (int i = 0; i < GRILL_SLOTS; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty() && !canGrill(stack)) {
                ItemStack taken = stack.copy();
                inventory.setStackInSlot(i, ItemStack.EMPTY);
                if (!player.getInventory().add(taken)) {
                    player.drop(taken, false);
                }
                return true;
            }
        }
        return false;
    }

    public ItemStack getGrillItem(int slot) {
        return inventory.getStackInSlot(slot);
    }

    public IItemHandler getInventory() {
        return inventory;
    }

    public ContainerData getData() {
        return data;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < SLOT_COUNT; i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(i));
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.tunisiandelight.kanoun");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new KanounMenu(id, playerInventory, this, data);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putIntArray("CookProgress", cookProgress);
        tag.putIntArray("CookTotal", cookTotal);
        tag.putInt("BurnTime", burnTime);
        tag.putInt("BurnTotal", burnTotal);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        inventory.deserializeNBT(tag.getCompound("Inventory"));
        int[] prog = tag.getIntArray("CookProgress");
        int[] tot = tag.getIntArray("CookTotal");
        for (int i = 0; i < GRILL_SLOTS; i++) {
            cookProgress[i] = i < prog.length ? prog[i] : 0;
            cookTotal[i] = i < tot.length ? tot[i] : 0;
        }
        burnTime = tag.getInt("BurnTime");
        burnTotal = tag.getInt("BurnTotal");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
