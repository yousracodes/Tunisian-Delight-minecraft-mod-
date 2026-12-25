package com.tunisiandelight.blockentity;

import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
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
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Mehres (مهراس): a brass mortar with a built-in pestle.
 * Drop up to four ingredients in, then right-click with an empty hand to pound.
 * Each pound is one hit; after enough hits the contents turn into the result.
 */
public class MortarBlockEntity extends BlockEntity {
    public static final int SLOTS = 4;
    /** Length of one pestle stroke in ticks; also the minimum time between two hits. */
    public static final int POUND_TICKS = 7;
    private static final int EVENT_POUND = 1;

    /**
     * A mortar recipe: an exact set of ingredients (or a whole multiple of it) and a result per set.
     * A paste fills the bowl and sounds wetter as it comes together; a powder doesn't.
     */
    public record MortarRecipe(Map<Item, Integer> ingredients, Item result, int resultCount, int hits, boolean paste) {
    }

    private static List<MortarRecipe> recipes;

    /** Built lazily: items aren't registered yet when this class loads. */
    public static List<MortarRecipe> getRecipes() {
        if (recipes == null) {
            recipes = List.of(
                    recipe(Map.of(ModItems.DRIED_MLOUKHIA_LEAVES, 1), ModItems.MLOUKHIA_POWDER, 1, 4, false),
                    // Soft boiled peppers: quick to pound
                    harissa(ModItems.BOILED_RED_PEPPER, ModItems.HARISSA, 2, 5),
                    // Tough sun-dried peppers: more work, but a bigger batch
                    harissa(ModItems.DRIED_RED_PEPPER, ModItems.HARISSA_ARBI, 3, 8)
            );
        }
        return recipes;
    }

    private static MortarRecipe harissa(Supplier<? extends Item> pepper, Supplier<? extends Item> out, int count, int hits) {
        return recipe(Map.of(pepper, 2, vectorwing.farmersdelight.common.registry.ModItems.ONION, 1, ModItems.OLIVE_OIL, 1),
                out, count, hits, true);
    }

    private static MortarRecipe recipe(Map<Supplier<? extends Item>, Integer> in, Supplier<? extends Item> out,
                                       int count, int hits, boolean paste) {
        Map<Item, Integer> ingredients = new HashMap<>();
        in.forEach((item, n) -> ingredients.put(item.get(), n));
        return new MortarRecipe(Map.copyOf(ingredients), out.get(), count, hits, paste);
    }

    public static boolean isIngredient(ItemStack stack) {
        return !stack.isEmpty() && getRecipes().stream().anyMatch(r -> r.ingredients().containsKey(stack.getItem()));
    }

    private final ItemStackHandler inventory = new ItemStackHandler(SLOTS) {
        @Override
        protected void onContentsChanged(int slot) {
            hits = 0;
            sync();
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    private ItemStack output = ItemStack.EMPTY;
    private int hits = 0;
    /** Game time of the last pound (both sides; drives the pestle animation and the cooldown). */
    private long lastPoundTime = -1000L;

    public MortarBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MORTAR.get(), pos, state);
    }

    // ---- Recipe matching ----

    private record Match(MortarRecipe recipe, int batches) {
    }

    @Nullable
    private Match findMatch() {
        Map<Item, Integer> contents = new HashMap<>();
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                contents.merge(stack.getItem(), 1, Integer::sum);
            }
        }
        if (contents.isEmpty()) {
            return null;
        }
        for (MortarRecipe recipe : getRecipes()) {
            if (!recipe.ingredients().keySet().equals(contents.keySet())) {
                continue;
            }
            int batches = -1;
            boolean ok = true;
            for (Map.Entry<Item, Integer> e : recipe.ingredients().entrySet()) {
                int have = contents.get(e.getKey());
                if (have % e.getValue() != 0) {
                    ok = false;
                    break;
                }
                int b = have / e.getValue();
                if (batches == -1) {
                    batches = b;
                } else if (batches != b) {
                    ok = false;
                    break;
                }
            }
            if (ok && batches > 0) {
                return new Match(recipe, batches);
            }
        }
        return null;
    }

    public boolean hasValidRecipe() {
        return findMatch() != null;
    }

    // ---- Interactions ----

    public boolean addIngredient(Player player, ItemStack held) {
        if (!output.isEmpty() || !isIngredient(held)) {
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

    /** One stroke of the pestle. Returns false if still mid-stroke or there's nothing to grind. */
    public boolean pound(Player player) {
        if (level == null || level.getGameTime() - lastPoundTime < POUND_TICKS) {
            return false;
        }
        Match match = findMatch();
        if (match == null) {
            return false;
        }
        lastPoundTime = level.getGameTime();
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_POUND, 0);

        ItemStack sample = firstIngredient();
        hits++;
        level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.12F, 1.7F + level.random.nextFloat() * 0.2F);
        boolean wet = match.recipe().paste() && hits * 2 > match.recipe().hits();
        level.playSound(null, worldPosition, wet ? SoundEvents.SLIME_BLOCK_HIT : SoundEvents.GRAVEL_HIT,
                SoundSource.BLOCKS, 0.8F, 0.9F);
        if (level instanceof ServerLevel serverLevel && !sample.isEmpty()) {
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, sample),
                    worldPosition.getX() + 0.5D, worldPosition.getY() + 0.4D, worldPosition.getZ() + 0.5D,
                    5, 0.12D, 0.05D, 0.12D, 0.06D);
        }

        if (hits >= match.recipe().hits()) {
            for (int i = 0; i < SLOTS; i++) {
                // Hand back containers, like the empty olive oil bottle
                ItemStack container = inventory.getStackInSlot(i).getCraftingRemainingItem();
                inventory.setStackInSlot(i, ItemStack.EMPTY);
                if (!container.isEmpty()) {
                    giveTo(player, container);
                }
            }
            output = new ItemStack(match.recipe().result(), match.recipe().resultCount() * match.batches());
            hits = 0;
            level.playSound(null, worldPosition, match.recipe().paste() ? SoundEvents.SLIME_BLOCK_PLACE : SoundEvents.SAND_BREAK,
                    SoundSource.BLOCKS, 0.9F, 1.2F);
        }
        sync();
        return true;
    }

    public boolean takeOutput(Player player) {
        if (output.isEmpty()) {
            return false;
        }
        giveTo(player, output);
        output = ItemStack.EMPTY;
        sync();
        return true;
    }

    /** Takes the last ingredient back out (resets grinding progress). */
    public boolean takeIngredient(Player player) {
        for (int i = SLOTS - 1; i >= 0; i--) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                giveTo(player, stack.copy());
                inventory.setStackInSlot(i, ItemStack.EMPTY);
                return true;
            }
        }
        return false;
    }

    private static void giveTo(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_POUND) {
            if (level != null) {
                lastPoundTime = level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    // ---- Rendering accessors ----

    public ItemStack getIngredient(int slot) {
        return inventory.getStackInSlot(slot);
    }

    public ItemStack getOutput() {
        return output;
    }

    private ItemStack firstIngredient() {
        for (int i = 0; i < SLOTS; i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                return inventory.getStackInSlot(i);
            }
        }
        return ItemStack.EMPTY;
    }

    /** 0 = untouched, approaching 1 = almost ground. */
    public float getGrindRatio() {
        Match match = findMatch();
        return match == null ? 0.0F : Math.min(1.0F, hits / (float) match.recipe().hits());
    }

    /** The paste being pounded or waiting to be collected, or null for powders and an empty bowl. */
    @Nullable
    public Item getPaste() {
        if (!output.isEmpty()) {
            return getRecipes().stream().anyMatch(r -> r.paste() && output.is(r.result())) ? output.getItem() : null;
        }
        Match match = findMatch();
        return match != null && match.recipe().paste() ? match.recipe().result() : null;
    }

    /** Ticks (with partial) since the last pound, for the pestle animation. */
    public float getTicksSincePound(float partialTick) {
        if (level == null) {
            return Float.MAX_VALUE;
        }
        return (level.getGameTime() - lastPoundTime) + partialTick;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < SLOTS; i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(i));
        }
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ---- Save / sync ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.put("Output", output.save(new CompoundTag()));
        tag.putInt("Hits", hits);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        inventory.deserializeNBT(tag.getCompound("Inventory"));
        output = ItemStack.of(tag.getCompound("Output"));
        hits = tag.getInt("Hits");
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
