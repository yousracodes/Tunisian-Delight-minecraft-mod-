package com.tunisiandelight.blockentity;

import com.tunisiandelight.block.TabounaOvenBlock;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import org.jetbrains.annotations.Nullable;

public class TabounaOvenBlockEntity extends BlockEntity {
    public static final int SLOT_COUNT = 4;
    private static final int MAX_FUEL_TICKS = 6400;
    private static final int RESIDUAL_WARMTH_MAX = 400; // 20s lingering clay warmth

    private final NonNullList<ItemStack> wallItems = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final int[] bakeProgress = new int[SLOT_COUNT];
    private final int[] bakeTotal = new int[SLOT_COUNT];

    private int fuelTicks = 0;
    private int warmthTicks = 0;

    public TabounaOvenBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TABOUNA_OVEN.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TabounaOvenBlockEntity oven) {
        boolean dirty = false;
        boolean isLit = state.getValue(TabounaOvenBlock.LIT);

        if (isLit) {
            if (oven.fuelTicks > 0) {
                oven.fuelTicks--;
                oven.warmthTicks = RESIDUAL_WARMTH_MAX;
                dirty = true;
            } else if (oven.warmthTicks > 0) {
                oven.warmthTicks--;
                dirty = true;
            } else {
                level.setBlock(pos, state.setValue(TabounaOvenBlock.LIT, Boolean.FALSE), Block.UPDATE_ALL);
                isLit = false;
                dirty = true;
            }
        }

        if (isLit || oven.warmthTicks > 0) {
            for (int i = 0; i < SLOT_COUNT; i++) {
                ItemStack stack = oven.wallItems.get(i);
                if (!stack.isEmpty() && oven.bakeTotal[i] > 0 && oven.bakeProgress[i] < oven.bakeTotal[i]) {
                    oven.bakeProgress[i]++;
                    if (oven.bakeProgress[i] >= oven.bakeTotal[i]) {
                        // Transform into finished baked item on the wall
                        ItemStack output = getBakeResult(stack);
                        if (!output.isEmpty()) {
                            oven.wallItems.set(i, output);
                        }
                        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, 1.5F);
                        if (level instanceof ServerLevel serverLevel) {
                            serverLevel.sendParticles(ParticleTypes.CLOUD,
                                    pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                                    4, 0.15D, 0.05D, 0.15D, 0.02D);
                        }
                    }
                    dirty = true;
                }
            }
        }

        if (dirty) {
            oven.setChanged();
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Light the oven with Flint & Steel or Fire Charge
        if (held.is(Items.FLINT_AND_STEEL) || held.is(Items.FIRE_CHARGE)) {
            if (!getBlockState().getValue(TabounaOvenBlock.LIT)) {
                if (fuelTicks <= 0) {
                    if (!level.isClientSide) {
                        player.displayClientMessage(Component.translatable("message.tunisiandelight.tabouna_needs_fuel"), true);
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
                if (!level.isClientSide) {
                    level.setBlock(worldPosition, getBlockState().setValue(TabounaOvenBlock.LIT, Boolean.TRUE), Block.UPDATE_ALL);
                    warmthTicks = RESIDUAL_WARMTH_MAX;
                    level.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                    if (held.is(Items.FLINT_AND_STEEL)) {
                        held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                    } else if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    sync();
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // 2. Bread Paddle harvests all finished loaves cleanly
        if (held.is(ModItems.BREAD_PADDLE.get())) {
            int harvested = harvestFinished(player, true);
            if (harvested > 0) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // 3. Add furnace fuel (sticks, charcoal, coal, planks, etc.)
        int burnTime = ForgeHooks.getBurnTime(held, RecipeType.SMELTING);
        if (burnTime > 0 && !isBakeable(held) && fuelTicks < MAX_FUEL_TICKS) {
            if (!level.isClientSide) {
                fuelTicks = Math.min(MAX_FUEL_TICKS, fuelTicks + burnTime);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                level.playSound(null, worldPosition, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8F, 0.9F);
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4. Slap bakeable dough onto an empty inner clay wall
        if (isBakeable(held)) {
            int emptySlot = findEmptySlot();
            if (emptySlot != -1) {
                if (!level.isClientSide) {
                    ItemStack single = held.copy();
                    single.setCount(1);
                    wallItems.set(emptySlot, single);
                    bakeProgress[emptySlot] = 0;
                    bakeTotal[emptySlot] = getBakeTime(single);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, worldPosition, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.65F, 1.25F);
                    sync();
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // 5. Empty hand: harvest one finished loaf (or crouch to take raw dough back)
        if (held.isEmpty()) {
            if (harvestFinished(player, false) > 0) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (player.isShiftKeyDown()) {
                for (int i = SLOT_COUNT - 1; i >= 0; i--) {
                    if (!wallItems.get(i).isEmpty()) {
                        if (!level.isClientSide) {
                            giveOrDrop(player, wallItems.get(i).copy());
                            wallItems.set(i, ItemStack.EMPTY);
                            bakeProgress[i] = 0;
                            bakeTotal[i] = 0;
                            level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
                            sync();
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
            }
        }

        return InteractionResult.PASS;
    }

    private int harvestFinished(Player player, boolean harvestAll) {
        int count = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!wallItems.get(i).isEmpty() && isSlotFinished(i)) {
                if (level != null && !level.isClientSide) {
                    giveOrDrop(player, wallItems.get(i).copy());
                    wallItems.set(i, ItemStack.EMPTY);
                    bakeProgress[i] = 0;
                    bakeTotal[i] = 0;
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CLOUD,
                                worldPosition.getX() + 0.5D, worldPosition.getY() + 1.05D, worldPosition.getZ() + 0.5D,
                                5, 0.2D, 0.08D, 0.2D, 0.03D);
                    }
                }
                count++;
                if (!harvestAll) {
                    break;
                }
            }
        }
        if (count > 0 && level != null && !level.isClientSide) {
            level.playSound(null, worldPosition, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.75F, 1.35F);
            sync();
        }
        return count;
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private int findEmptySlot() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (wallItems.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isBakeable(ItemStack stack) {
        return !getBakeResult(stack).isEmpty();
    }

    public static ItemStack getBakeResult(ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        Item item = input.getItem();
        if (item == vectorwing.farmersdelight.common.registry.ModItems.WHEAT_DOUGH.get()) {
            return new ItemStack(ModItems.KHOBZ_TABOUNA.get());
        }
        if (item == ModItems.RAW_MAKROUDH.get()) {
            return new ItemStack(ModItems.MAKROUDH.get());
        }
        if (item == ModItems.RAW_YOYO.get()) {
            return new ItemStack(ModItems.YOYO.get());
        }
        if (item == Items.POTATO) {
            return new ItemStack(Items.BAKED_POTATO);
        }
        return ItemStack.EMPTY;
    }

    public static int getBakeTime(ItemStack input) {
        if (input.is(ModItems.RAW_MAKROUDH.get())) {
            return 320;
        }
        if (input.is(ModItems.RAW_YOYO.get())) {
            return 300;
        }
        return 400; // 20 seconds for Khobz Tabouna
    }

    public ItemStack getWallItem(int slot) {
        return wallItems.get(slot);
    }

    public float getProgressRatio(int slot) {
        if (bakeTotal[slot] <= 0) {
            return 1.0F;
        }
        return Math.min(1.0F, (float) bakeProgress[slot] / (float) bakeTotal[slot]);
    }

    public boolean isSlotFinished(int slot) {
        return !wallItems.get(slot).isEmpty() && (bakeTotal[slot] <= 0 || bakeProgress[slot] >= bakeTotal[slot]);
    }

    public boolean hasAnyFinished() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (isSlotFinished(i)) {
                return true;
            }
        }
        return false;
    }

    public int getComparatorSignal() {
        int occupied = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!wallItems.get(i).isEmpty()) {
                occupied++;
            }
        }
        return (int) Math.ceil((occupied / (float) SLOT_COUNT) * 15.0F);
    }

    public void dropContents(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, wallItems);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, wallItems);
        tag.putIntArray("BakeProgress", bakeProgress);
        tag.putIntArray("BakeTotal", bakeTotal);
        tag.putInt("FuelTicks", fuelTicks);
        tag.putInt("WarmthTicks", warmthTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        wallItems.clear();
        ContainerHelper.loadAllItems(tag, wallItems);
        int[] prog = tag.getIntArray("BakeProgress");
        int[] tot = tag.getIntArray("BakeTotal");
        for (int i = 0; i < SLOT_COUNT; i++) {
            bakeProgress[i] = i < prog.length ? prog[i] : 0;
            bakeTotal[i] = i < tot.length ? tot[i] : 0;
        }
        fuelTicks = tag.getInt("FuelTicks");
        warmthTicks = tag.getInt("WarmthTicks");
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
