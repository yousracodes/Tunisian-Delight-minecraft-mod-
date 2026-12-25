package com.tunisiandelight.blockentity;

import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Drying Rack (منشر): four hanging spots that slowly dry herbs and leaves in direct sunlight.
 * Drying only advances in daytime under open sky; rain or shade pauses it without losing anything.
 * Hoppers can insert dryable items from the top/sides and pull dried items out from below.
 */
public class DryingRackBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    /** Ticks of direct sunlight needed per bundle (1 minute). */
    public static final int DRYING_TIME = 1200;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            progress[slot] = 0;
            sync();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    private final int[] progress = new int[SLOTS];

    private final LazyOptional<IItemHandler> inputHandler = LazyOptional.of(() -> new AutomationHandler(true));
    private final LazyOptional<IItemHandler> outputHandler = LazyOptional.of(() -> new AutomationHandler(false));

    public DryingRackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRYING_RACK.get(), pos, state);
    }

    /** What an item turns into after drying, or EMPTY if it can't be dried. */
    public static ItemStack getDryingResult(ItemStack stack) {
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        // Any fresh date (ours or another mod's) dries into our Dried Date, the Makroudh filling
        if (stack.is(ModTags.DATE)) {
            return new ItemStack(ModItems.DRIED_DATE.get());
        }
        if (stack.is(ModTags.RED_PEPPER)) {
            return new ItemStack(ModItems.DRIED_RED_PEPPER.get());
        }
        Item result = Map.<Item, Item>of(
                ModItems.MLOUKHIA_LEAVES.get(), ModItems.DRIED_MLOUKHIA_LEAVES.get()
        ).get(stack.getItem());
        return result == null ? ItemStack.EMPTY : new ItemStack(result);
    }

    public static boolean canDry(ItemStack stack) {
        return !getDryingResult(stack).isEmpty();
    }

    /** True while the rack sits in direct sunlight: daytime, open sky, no rain on it. */
    public static boolean isInSun(Level level, BlockPos pos) {
        BlockPos above = pos.above();
        return level.isDay() && level.canSeeSky(above) && !level.isRainingAt(above);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DryingRackBlockEntity rack) {
        if (!isInSun(level, pos)) {
            return;
        }
        boolean changed = false;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = rack.inventory.getStackInSlot(i);
            if (!canDry(stack)) {
                continue;
            }
            changed = true;
            if (++rack.progress[i] >= DRYING_TIME) {
                rack.inventory.setStackInSlot(i, getDryingResult(stack)); // resets progress
                level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 0.6F, 1.4F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.WHITE_ASH,
                            pos.getX() + 0.5D, pos.getY() + 0.55D, pos.getZ() + 0.5D,
                            6, 0.3D, 0.15D, 0.1D, 0.0D);
                }
            }
        }
        if (changed) {
            rack.setChanged();
        }
    }

    /** Hangs one of the held item on a free spot. */
    public boolean addItem(Player player, ItemStack held) {
        if (!canDry(held)) {
            return false;
        }
        for (int i = 0; i < SLOTS; i++) {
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

    /** Takes a dried bundle if there is one, otherwise the last raw bundle hung. */
    public boolean takeItem(Player player) {
        int slot = -1;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty() && !canDry(stack)) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            for (int i = SLOTS - 1; i >= 0; i--) {
                if (!inventory.getStackInSlot(i).isEmpty()) {
                    slot = i;
                    break;
                }
            }
        }
        if (slot < 0) {
            return false;
        }
        ItemStack taken = inventory.getStackInSlot(slot).copy();
        inventory.setStackInSlot(slot, ItemStack.EMPTY);
        if (!player.getInventory().add(taken)) {
            player.drop(taken, false);
        }
        return true;
    }

    public ItemStack getItem(int slot) {
        return inventory.getStackInSlot(slot);
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < SLOTS; i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(i));
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---- Automation ----

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return (side == Direction.DOWN ? outputHandler : inputHandler).cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        inputHandler.invalidate();
        outputHandler.invalidate();
    }

    /** Input side accepts only dryable items; output side gives only finished (dried) items. */
    private class AutomationHandler implements IItemHandler {
        private final boolean input;

        AutomationHandler(boolean input) {
            this.input = input;
        }

        @Override
        public int getSlots() {
            return SLOTS;
        }

        @Override
        public @NotNull ItemStack getStackInSlot(int slot) {
            return inventory.getStackInSlot(slot);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            if (!input || !canDry(stack)) {
                return stack;
            }
            return inventory.insertItem(slot, stack, simulate);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack current = inventory.getStackInSlot(slot);
            if (input || current.isEmpty() || canDry(current)) {
                return ItemStack.EMPTY;
            }
            return inventory.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return input && canDry(stack);
        }
    }

    // ---- Save / sync ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putIntArray("Progress", progress);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        inventory.deserializeNBT(tag.getCompound("Inventory"));
        int[] saved = tag.getIntArray("Progress");
        for (int i = 0; i < SLOTS; i++) {
            progress[i] = i < saved.length ? saved[i] : 0;
        }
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
