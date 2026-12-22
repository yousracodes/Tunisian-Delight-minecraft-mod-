package com.tunisiandelight.blockentity;

import com.tunisiandelight.block.OlivePressBlock;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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

/**
 * Olive Press / Ma'sra (معصرة زيتون).
 * <p>
 * Four olives make one pressing. Each turn of the handle lowers the plate a third of the way, so three
 * turns press a batch. Olives put in by hand wait for the player; olives fed in by automation are
 * pressed by the integrated mechanism, which turns on its own (20 seconds a batch).
 * Once the plate is down the oil drips into the glass jar (one bottle-equivalent portion) and the
 * crushed olives leave one Olive Pomace. The jar holds four portions; collect them with a glass bottle.
 * <p>
 * Automation: top accepts olives; sides accept olives or glass bottles (filled from the jar
 * automatically); bottom extracts bottled oil and pomace. The comparator reads the jar's fullness.
 */
public class OlivePressBlockEntity extends BlockEntity {
    public static final int MAX_OLIVES = 8;
    public static final int OLIVES_PER_PRESSING = 4;
    public static final int MAX_OIL = 4;
    public static final int MAX_POMACE = 16;
    public static final int MAX_BOTTLES = 16;

    /** Self-turning pressing time for one batch fed by automation (20 s). */
    public static final int PRESS_TICKS = 400;
    /** Ticks one handle turn takes; also the minimum time between two turns. */
    public static final int TURN_TICKS = 12;
    /** Each manual turn lowers the plate this much (three turns press a batch). */
    private static final float TURN_DEPTH = 1.0F / 3.0F;
    /** Oil drips into the jar for this long after the plate bottoms out. */
    public static final int DRIP_TICKS = 50;

    public static final int SLOT_OLIVES = 0;
    public static final int SLOT_BOTTLES = 1;
    public static final int SLOT_OIL_OUT = 2;
    public static final int SLOT_POMACE = 3;

    private static final int EVENT_TURN = 1;

    private final ItemStackHandler inventory = new ItemStackHandler(4) {
        @Override
        protected void onContentsChanged(int slot) {
            sync();
        }

        @Override
        public int getSlotLimit(int slot) {
            return switch (slot) {
                case SLOT_OLIVES -> MAX_OLIVES;
                case SLOT_BOTTLES -> MAX_BOTTLES;
                case SLOT_OIL_OUT -> 16;
                default -> MAX_POMACE;
            };
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return switch (slot) {
                case SLOT_OLIVES -> isOlive(stack);
                case SLOT_BOTTLES -> stack.is(Items.GLASS_BOTTLE);
                case SLOT_OIL_OUT -> stack.is(ModItems.OLIVE_OIL.get());
                default -> stack.is(ModItems.OLIVE_POMACE.get());
            };
        }
    };

    // ---- Directional automation views ----

    /** Top: olives only. */
    private final IItemHandler topHandler = new RangedInsertOnly(SLOT_OLIVES, SLOT_OLIVES);
    /** Sides: olives or glass bottles. */
    private final IItemHandler sideHandler = new RangedInsertOnly(SLOT_OLIVES, SLOT_BOTTLES);
    /** Bottom: bottled oil and pomace, extract only. */
    private final IItemHandler bottomHandler = new IItemHandler() {
        @Override public int getSlots() { return 2; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(SLOT_OIL_OUT + slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) { return stack; }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return inventory.extractItem(SLOT_OIL_OUT + slot, amount, simulate);
        }
        @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(SLOT_OIL_OUT + slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return false; }
    };

    private final LazyOptional<IItemHandler> topCap = LazyOptional.of(() -> topHandler);
    private final LazyOptional<IItemHandler> sideCap = LazyOptional.of(() -> sideHandler);
    private final LazyOptional<IItemHandler> bottomCap = LazyOptional.of(() -> bottomHandler);

    /** How far the plate is lowered for the current batch, 0..1. */
    private float pressDepth = 0.0F;
    /** Ticks left in the current manual turn (server). */
    private int turnTicks = 0;
    /** Ticks left of oil dripping into the jar; the portion lands when it reaches 0. */
    private int dripTicks = 0;
    /** Bottle-equivalent portions of oil in the jar. */
    private int oil = 0;
    private long lastTurnTime = -1000L;
    /** True when the olives in the basin came in through automation: the press then turns by itself. */
    private boolean automated = false;

    // Client-side smoothed plate depth (the server only syncs every few ticks)
    private float shownDepth = 0.0F;
    private float prevShownDepth = 0.0F;

    public OlivePressBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.OLIVE_PRESS.get(), pos, state);
    }

    public static boolean isOlive(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModTags.OLIVE);
    }

    // ---- Tickers ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, OlivePressBlockEntity press) {
        // Fill glass bottles fed in by automation
        press.autoBottle();

        if (press.dripTicks > 0) {
            press.dripTicks--;
            if (press.dripTicks % 12 == 0) {
                level.playSound(null, pos, SoundEvents.BEEHIVE_DRIP, SoundSource.BLOCKS, 0.6F, 0.8F + level.random.nextFloat() * 0.3F);
            }
            if (press.dripTicks == 0) {
                press.oil = Math.min(MAX_OIL, press.oil + 1);
                press.pressDepth = 0.0F;
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.5F, 0.7F);
                press.sync();
            }
            return;
        }

        if (!press.canPress()) {
            press.turnTicks = 0;
            // Olives taken out mid-press: the plate springs back up
            if (press.pressDepth > 0.0F && press.getOlives().getCount() < OLIVES_PER_PRESSING) {
                press.pressDepth = 0.0F;
                press.sync();
            }
            return;
        }

        // Hand-filled presses only move when the handle is turned
        float gain = press.automated ? 1.0F / PRESS_TICKS : 0.0F;
        if (press.turnTicks > 0) {
            press.turnTicks--;
            gain += TURN_DEPTH / TURN_TICKS;
        }
        press.pressDepth = Math.min(1.0F, press.pressDepth + gain);

        if (press.pressDepth >= 1.0F) {
            press.finishPressing();
        } else if (gain > 0.0F && level.getGameTime() % (press.turnTicks > 0 ? 2 : 8) == 0) {
            press.sync();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, OlivePressBlockEntity press) {
        press.prevShownDepth = press.shownDepth;
        float target = press.dripTicks > 0 ? 1.0F : press.pressDepth;
        // Ease toward the synced depth; rise back slower so the screw visibly unwinds
        float rate = target > press.shownDepth ? 0.35F : 0.12F;
        press.shownDepth = Mth.lerp(rate, press.shownDepth, target);
        if (Math.abs(press.shownDepth - target) < 0.001F) {
            press.shownDepth = target;
        }

        if (press.dripTicks > 0) {
            press.dripTicks--;
            if (level.getGameTime() % 3 == 0) {
                Direction front = state.getValue(OlivePressBlock.FACING);
                double reach = 6.5D / 16.0D; // spout tip, over the glass jar
                level.addParticle(ParticleTypes.FALLING_HONEY,
                        pos.getX() + 0.5D + front.getStepX() * reach + (level.random.nextDouble() - 0.5D) * 0.04D,
                        pos.getY() + 5.9D / 16.0D,
                        pos.getZ() + 0.5D + front.getStepZ() * reach + (level.random.nextDouble() - 0.5D) * 0.04D,
                        0.0D, 0.0D, 0.0D);
            }
        }
    }

    private void finishPressing() {
        ItemStack olives = getOlives();
        ItemStack sample = olives.copyWithCount(1);
        olives.shrink(OLIVES_PER_PRESSING);
        inventory.setStackInSlot(SLOT_OLIVES, olives);

        ItemStack pomace = inventory.getStackInSlot(SLOT_POMACE);
        inventory.setStackInSlot(SLOT_POMACE, pomace.isEmpty()
                ? new ItemStack(ModItems.OLIVE_POMACE.get())
                : pomace.copyWithCount(pomace.getCount() + 1));

        pressDepth = 1.0F;
        turnTicks = 0;
        dripTicks = DRIP_TICKS;
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, 0.8F, 0.8F);
            if (level instanceof ServerLevel serverLevel && !sample.isEmpty()) {
                serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, sample),
                        worldPosition.getX() + 0.5D, worldPosition.getY() + 0.3D, worldPosition.getZ() + 0.6D,
                        10, 0.18D, 0.04D, 0.18D, 0.05D);
            }
        }
        sync();
    }

    private void autoBottle() {
        ItemStack bottles = inventory.getStackInSlot(SLOT_BOTTLES);
        ItemStack out = inventory.getStackInSlot(SLOT_OIL_OUT);
        if (oil <= 0 || bottles.isEmpty() || out.getCount() >= inventory.getSlotLimit(SLOT_OIL_OUT)) {
            return;
        }
        oil--;
        inventory.setStackInSlot(SLOT_BOTTLES, bottles.copyWithCount(bottles.getCount() - 1));
        inventory.setStackInSlot(SLOT_OIL_OUT, out.isEmpty()
                ? new ItemStack(ModItems.OLIVE_OIL.get())
                : out.copyWithCount(out.getCount() + 1));
    }

    // ---- State ----

    /** Enough olives, room for the oil and the pomace, and not still dripping. */
    public boolean canPress() {
        return dripTicks == 0
                && getOlives().getCount() >= OLIVES_PER_PRESSING
                && oil < MAX_OIL
                && inventory.getStackInSlot(SLOT_POMACE).getCount() < MAX_POMACE;
    }

    public boolean isDripping() {
        return dripTicks > 0;
    }

    public boolean isOilFull() {
        return oil >= MAX_OIL;
    }

    public boolean isPomaceFull() {
        return inventory.getStackInSlot(SLOT_POMACE).getCount() >= MAX_POMACE;
    }

    // ---- Player interactions ----

    /** Puts as many of the held olives as fit in the basin. Returns how many went in. */
    public int addOlives(Player player, ItemStack held) {
        if (!isOlive(held)) {
            return 0;
        }
        ItemStack olives = getOlives();
        if (!olives.isEmpty() && !ItemStack.isSameItemSameTags(olives, held)) {
            return 0;
        }
        int room = MAX_OLIVES - olives.getCount();
        int moved = Math.min(room, held.getCount());
        if (moved <= 0) {
            return 0;
        }
        automated = false; // a player filled it: wait for them to turn the handle
        inventory.setStackInSlot(SLOT_OLIVES, held.copyWithCount(olives.getCount() + moved));
        if (!player.getAbilities().instabuild) {
            held.shrink(moved);
        }
        return moved;
    }

    /** One turn of the handle. Returns false if a turn is still in progress or nothing can be pressed. */
    public boolean turnHandle() {
        if (level == null || !canPress() || level.getGameTime() - lastTurnTime < TURN_TICKS) {
            return false;
        }
        lastTurnTime = level.getGameTime();
        turnTicks = TURN_TICKS;
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_TURN, 0);
        level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.35F, 0.55F + pressDepth * 0.2F);
        level.playSound(null, worldPosition, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.6F, 0.8F);
        sync();
        return true;
    }

    /** Fills one glass bottle from the jar. */
    public boolean fillBottle() {
        if (oil <= 0) {
            return false;
        }
        oil--;
        sync();
        return true;
    }

    public boolean takeBottledOil(Player player) {
        ItemStack out = inventory.getStackInSlot(SLOT_OIL_OUT);
        if (out.isEmpty()) {
            return false;
        }
        giveTo(player, out.copy());
        inventory.setStackInSlot(SLOT_OIL_OUT, ItemStack.EMPTY);
        return true;
    }

    public boolean takePomace(Player player) {
        ItemStack pomace = inventory.getStackInSlot(SLOT_POMACE);
        if (pomace.isEmpty()) {
            return false;
        }
        giveTo(player, pomace.copy());
        inventory.setStackInSlot(SLOT_POMACE, ItemStack.EMPTY);
        return true;
    }

    /** Takes the olives back out of the basin (cancels the current pressing). */
    public boolean takeOlives(Player player) {
        ItemStack olives = getOlives();
        if (olives.isEmpty() || isDripping()) {
            return false;
        }
        giveTo(player, olives.copy());
        pressDepth = 0.0F; // before the slot change, which syncs to the client
        inventory.setStackInSlot(SLOT_OLIVES, ItemStack.EMPTY);
        return true;
    }

    private static void giveTo(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < inventory.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(i));
        }
        // Oil left in the jar spills; it needs a bottle to be carried away
    }

    public int getComparatorSignal() {
        return Math.round(oil * 15.0F / MAX_OIL);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_TURN) {
            if (level != null) {
                lastTurnTime = level.getGameTime();
            }
            return true;
        }
        return super.triggerEvent(id, param);
    }

    // ---- Rendering accessors ----

    public ItemStack getOlives() {
        return inventory.getStackInSlot(SLOT_OLIVES);
    }

    public int getOil() {
        return oil;
    }

    /** Oil level in the jar in portions, including the batch currently dripping in (0..MAX_OIL). */
    public float getShownOil(float partialTick) {
        float dripping = dripTicks > 0 ? 1.0F - Math.max(0.0F, dripTicks - partialTick) / DRIP_TICKS : 0.0F;
        return Math.min(MAX_OIL, oil + dripping);
    }

    /** Smoothed plate depth, 0 = raised, 1 = pressed down. */
    public float getShownDepth(float partialTick) {
        return Mth.lerp(partialTick, prevShownDepth, shownDepth);
    }

    // ---- Capabilities ----

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            if (side == Direction.UP) {
                return topCap.cast();
            }
            if (side == Direction.DOWN) {
                return bottomCap.cast();
            }
            return sideCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        topCap.invalidate();
        sideCap.invalidate();
        bottomCap.invalidate();
    }

    /** Insert-only view of a contiguous range of slots. */
    private class RangedInsertOnly implements IItemHandler {
        private final int first;
        private final int count;

        RangedInsertOnly(int first, int last) {
            this.first = first;
            this.count = last - first + 1;
        }

        @Override public int getSlots() { return count; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return inventory.getStackInSlot(first + slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            ItemStack rest = inventory.insertItem(first + slot, stack, simulate);
            if (!simulate && first + slot == SLOT_OLIVES && rest.getCount() < stack.getCount()) {
                automated = true; // fed by a hopper: the integrated mechanism turns by itself
            }
            return rest;
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(first + slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return inventory.isItemValid(first + slot, stack); }
    }

    // ---- Persistence & sync ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putFloat("PressDepth", pressDepth);
        tag.putInt("DripTicks", dripTicks);
        tag.putInt("Oil", oil);
        tag.putBoolean("Automated", automated);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
        pressDepth = tag.getFloat("PressDepth");
        dripTicks = tag.getInt("DripTicks");
        oil = Mth.clamp(tag.getInt("Oil"), 0, MAX_OIL);
        automated = tag.getBoolean("Automated");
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

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }
}
