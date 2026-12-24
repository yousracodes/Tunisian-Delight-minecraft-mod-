package com.tunisiandelight.blockentity;

import com.tunisiandelight.block.OiledSkilletBlock;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.block.SkilletBlock;
import vectorwing.farmersdelight.common.block.entity.SkilletBlockEntity;

import java.util.Optional;

public class OiledSkilletBlockEntity extends BlockEntity {
    public static final int MAX_OIL = 6;
    public static final int OIL_PER_BOTTLE = 3;
    public static final int FRY_SLOTS = 4;
    public static final int FRY_TIME_TICKS = 140; // 7 seconds in hot oil

    private int oilLevel = OIL_PER_BOTTLE;
    private int fryCountTowardsOilUse = 0;
    private ItemStack skilletStack = new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.SKILLET.get());
    private final NonNullList<ItemStack> items = NonNullList.withSize(FRY_SLOTS, ItemStack.EMPTY);
    private final int[] cookTime = new int[FRY_SLOTS];
    private final boolean[] cooked = new boolean[FRY_SLOTS];

    private boolean revertingToSkillet = false;

    public OiledSkilletBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OILED_SKILLET.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, OiledSkilletBlockEntity skillet) {
        if (skillet.oilLevel <= 0 && skillet.isEmpty()) {
            skillet.revertToPlainSkillet();
            return;
        }
        if (!skillet.isHeated() || skillet.oilLevel <= 0) {
            return;
        }

        boolean changed = false;
        for (int i = 0; i < FRY_SLOTS; i++) {
            ItemStack stack = skillet.items.get(i);
            if (stack.isEmpty() || skillet.cooked[i]) {
                continue;
            }
            ItemStack result = resolveFriedOutput(level, stack);
            if (result.isEmpty()) {
                continue;
            }

            skillet.cookTime[i]++;
            if (skillet.cookTime[i] >= FRY_TIME_TICKS) {
                skillet.items.set(i, result);
                skillet.cooked[i] = true;
                skillet.cookTime[i] = 0;

                // Consume 1 oil unit for every 2 fried items (1 bottle = 6 fried items!)
                skillet.fryCountTowardsOilUse++;
                if (skillet.fryCountTowardsOilUse >= 2) {
                    skillet.fryCountTowardsOilUse = 0;
                    skillet.oilLevel = Math.max(0, skillet.oilLevel - 1);
                }

                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.55F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.POOF,
                            pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D,
                            4, 0.18D, 0.05D, 0.18D, 0.02D);
                }
                changed = true;
            } else if (skillet.cookTime[i] % 20 == 0) {
                changed = true;
            }
        }

        if (changed) {
            skillet.sync();
        }
    }

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Refill oil with any compatible cooking oil (#tunisiandelight:cooking_oil)
        if (!held.isEmpty() && held.is(ModTags.COOKING_OIL) && oilLevel < MAX_OIL) {
            if (!level.isClientSide) {
                oilLevel = Math.min(MAX_OIL, oilLevel + OIL_PER_BOTTLE);
                consumeOilItem(player, hand, held);
                level.playSound(null, worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.9F, 1.0F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.SPLASH,
                            worldPosition.getX() + 0.5D, worldPosition.getY() + 0.22D, worldPosition.getZ() + 0.5D,
                            6, 0.18D, 0.03D, 0.18D, 0.03D);
                }
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Collect finished fried items first on empty hand (or any non-fryable item)
        if (held.isEmpty() || resolveFriedOutput(level, held).isEmpty()) {
            // Prefer taking cooked items first
            for (int i = FRY_SLOTS - 1; i >= 0; i--) {
                if (!items.get(i).isEmpty() && cooked[i]) {
                    return takeItemFromSlot(player, i);
                }
            }
            // If empty hand (or sneaking), allow retrieving uncooked items too
            if (held.isEmpty()) {
                for (int i = FRY_SLOTS - 1; i >= 0; i--) {
                    if (!items.get(i).isEmpty()) {
                        return takeItemFromSlot(player, i);
                    }
                }
            }
            return InteractionResult.PASS;
        }

        // 3. Place a fryable item into the hot oil
        if (oilLevel > 0) {
            int empty = findEmptySlot();
            if (empty != -1) {
                if (!level.isClientSide) {
                    ItemStack single = held.copy();
                    single.setCount(1);
                    items.set(empty, single);
                    cookTime[empty] = 0;
                    cooked[empty] = false;
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS,
                            0.5F, isHeated() ? 1.45F : 1.0F);
                    sync();
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        return InteractionResult.PASS;
    }

    private InteractionResult takeItemFromSlot(Player player, int slot) {
        if (level == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack out = items.get(slot).copy();
            if (!player.getInventory().add(out)) {
                player.drop(out, false);
            }
            items.set(slot, ItemStack.EMPTY);
            cookTime[slot] = 0;
            cooked[slot] = false;
            level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.1F);

            if (oilLevel <= 0 && isEmpty()) {
                revertToPlainSkillet();
            } else {
                sync();
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void consumeOilItem(Player player, InteractionHand hand, ItemStack held) {
        if (player.getAbilities().instabuild) {
            return;
        }
        ItemStack remainder = held.getCraftingRemainingItem();
        held.shrink(1);
        if (!remainder.isEmpty()) {
            if (held.isEmpty()) {
                player.setItemInHand(hand, remainder);
            } else if (!player.getInventory().add(remainder)) {
                player.drop(remainder, false);
            }
        }
    }

    public static ItemStack resolveFriedOutput(Level level, ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (input.is(ModItems.RAW_YOYO.get())) {
            return new ItemStack(ModItems.YOYO.get());
        }
        if (input.is(ModItems.RAW_MAKROUDH.get())) {
            return new ItemStack(ModItems.MAKROUDH.get());
        }
        if (input.is(ModItems.MALSOUKA.get())) {
            return new ItemStack(ModItems.EGG_BRIK.get());
        }
        if (input.is(ModItems.RAW_FRICASSE.get())) {
            return new ItemStack(ModItems.FRICASSE_BUN.get());
        }
        if (input.is(ModItems.RAW_KEFTA.get())) {
            return new ItemStack(ModItems.KEFTA.get());
        }
        // Fallback: allow frying any standard campfire-cookable food in hot oil!
        SimpleContainer inv = new SimpleContainer(input.copyWithCount(1));
        Optional<CampfireCookingRecipe> recipe = level.getRecipeManager()
                .getRecipeFor(RecipeType.CAMPFIRE_COOKING, inv, level);
        return recipe.map(r -> r.assemble(inv, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    public void revertToPlainSkillet() {
        if (level == null || level.isClientSide) {
            return;
        }
        revertingToSkillet = true;
        BlockState current = getBlockState();
        BlockState plainSkillet = vectorwing.farmersdelight.common.registry.ModBlocks.SKILLET.get()
                .defaultBlockState()
                .setValue(SkilletBlock.FACING, current.getValue(OiledSkilletBlock.FACING))
                .setValue(SkilletBlock.SUPPORT, current.getValue(OiledSkilletBlock.SUPPORT));
        level.setBlock(worldPosition, plainSkillet, Block.UPDATE_ALL);
        if (level.getBlockEntity(worldPosition) instanceof SkilletBlockEntity fdSkillet && !skilletStack.isEmpty()) {
            fdSkillet.setSkilletItem(skilletStack.copy());
        }
    }

    public void setSkilletStack(ItemStack stack) {
        if (!stack.isEmpty()) {
            this.skilletStack = stack.copy();
        }
    }

    public void setOilLevel(int oilLevel) {
        this.oilLevel = Math.max(0, Math.min(MAX_OIL, oilLevel));
    }

    public int getOilLevel() {
        return oilLevel;
    }

    public float getOilSurfaceY() {
        return (1.4F + (oilLevel / (float) MAX_OIL) * 1.8F) / 16.0F;
    }

    public boolean isHeated() {
        if (level == null) {
            return false;
        }
        return level.getBlockState(worldPosition.below())
                .is(vectorwing.farmersdelight.common.tag.ModTags.HEAT_SOURCES);
    }

    public boolean isActivelyFrying() {
        if (!isHeated() || oilLevel <= 0) {
            return false;
        }
        for (int i = 0; i < FRY_SLOTS; i++) {
            if (!items.get(i).isEmpty() && !cooked[i]) {
                return true;
            }
        }
        return false;
    }

    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public NonNullList<ItemStack> getItems() {
        return items;
    }

    public boolean isSlotCooked(int slot) {
        return slot >= 0 && slot < FRY_SLOTS && cooked[slot];
    }

    public void dropContentsOnBreak(Level level, BlockPos pos) {
        if (revertingToSkillet) {
            return;
        }
        Containers.dropContents(level, pos, items);
        if (!skilletStack.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), skilletStack.copy());
        } else {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                    new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.SKILLET.get()));
        }
    }

    private int findEmptySlot() {
        for (int i = 0; i < FRY_SLOTS; i++) {
            if (items.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("OilLevel", oilLevel);
        tag.putInt("FryCount", fryCountTowardsOilUse);
        tag.put("SkilletItem", skilletStack.save(new CompoundTag()));
        ContainerHelper.saveAllItems(tag, items);
        tag.putIntArray("CookTime", cookTime);
        byte[] cookedBytes = new byte[FRY_SLOTS];
        for (int i = 0; i < FRY_SLOTS; i++) {
            cookedBytes[i] = (byte) (cooked[i] ? 1 : 0);
        }
        tag.putByteArray("Cooked", cookedBytes);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        oilLevel = tag.getInt("OilLevel");
        fryCountTowardsOilUse = tag.getInt("FryCount");
        if (tag.contains("SkilletItem")) {
            skilletStack = ItemStack.of(tag.getCompound("SkilletItem"));
        }
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        int[] savedTimes = tag.getIntArray("CookTime");
        for (int i = 0; i < Math.min(FRY_SLOTS, savedTimes.length); i++) {
            cookTime[i] = savedTimes[i];
        }
        byte[] savedCooked = tag.getByteArray("Cooked");
        for (int i = 0; i < Math.min(FRY_SLOTS, savedCooked.length); i++) {
            cooked[i] = savedCooked[i] != 0;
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
