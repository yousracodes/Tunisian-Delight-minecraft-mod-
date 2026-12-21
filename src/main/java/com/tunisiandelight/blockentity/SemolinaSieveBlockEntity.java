package com.tunisiandelight.blockentity;

import com.tunisiandelight.block.SemolinaSieveBlock;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.function.Supplier;

/**
 * Semolina Sieve / Ghorbel (غربال) BlockEntity.
 * <ul>
 *   <li>Top face accepts input items; horizontal sides accept water; bottom face extracts finished output.</li>
 *   <li>Passive slow sifting runs automatically when a valid recipe is loaded; manual shaking/rubbing
 *       accelerates the cycle ~5x and drives energetic orbital swirl animation, pitch-rising brush sounds,
 *       and falling grain particles.</li>
 * </ul>
 */
public class SemolinaSieveBlockEntity extends BlockEntity {
    public static final int MAX_INPUT_STACK = 4;
    public static final int MAX_WATER_MB = 1000;
    public static final int WATER_PER_BATCH = 250;

    private static final int EVENT_MANUAL_SHAKE = 1;
    private static final int MANUAL_SHAKE_HOLD_TICKS = 7;

    private static final float PASSIVE_WORK_PER_TICK = 0.22F;
    private static final float MANUAL_WORK_PER_TICK = 1.25F;

    private static final DustParticleOptions SEMOLINA_DUST =
            new DustParticleOptions(new Vector3f(0.93F, 0.78F, 0.36F), 0.65F);
    private static final DustParticleOptions FLOUR_DUST =
            new DustParticleOptions(new Vector3f(0.96F, 0.94F, 0.88F), 0.65F);

    public enum MeshRequirement {
        ANY,
        COARSE_ONLY,
        FINE_ONLY
    }

    public record SieveRecipe(
            Item input,
            int inputCount,
            boolean requiresWater,
            MeshRequirement mesh,
            Item output,
            int outputCount,
            float workRequired,
            boolean pelletResult
    ) {
        public boolean matches(ItemStack stack, int waterMb, boolean fineMesh) {
            if (stack.isEmpty() || !stack.is(input) || stack.getCount() < inputCount) {
                return false;
            }
            if (requiresWater && waterMb < WATER_PER_BATCH) {
                return false;
            }
            return switch (mesh) {
                case ANY -> true;
                case COARSE_ONLY -> !fineMesh;
                case FINE_ONLY -> fineMesh;
            };
        }
    }

    private static List<SieveRecipe> recipes;

    public static List<SieveRecipe> getRecipes() {
        if (recipes == null) {
            Supplier<Item> wheatDough = () -> vectorwing.farmersdelight.common.registry.ModItems.WHEAT_DOUGH.get();
            recipes = List.of(
                    // Semolina + Water -> Raw Couscous (checked first so watered semolina rolls into couscous on either mesh)
                    new SieveRecipe(ModItems.SEMOLINA.get(), 2, true, MeshRequirement.ANY,
                            ModItems.RAW_COUSCOUS.get(), 2, 75.0F, true),
                    // Wheat (Coarse) -> Semolina
                    new SieveRecipe(Items.WHEAT, 1, false, MeshRequirement.COARSE_ONLY,
                            ModItems.SEMOLINA.get(), 1, 55.0F, false),
                    // Wheat (Fine) -> Fine Flour
                    new SieveRecipe(Items.WHEAT, 1, false, MeshRequirement.FINE_ONLY,
                            ModItems.FINE_FLOUR.get(), 1, 65.0F, false),
                    // Dry Semolina (Fine) -> Fine Flour
                    new SieveRecipe(ModItems.SEMOLINA.get(), 1, false, MeshRequirement.FINE_ONLY,
                            ModItems.FINE_FLOUR.get(), 1, 55.0F, false),
                    // Wheat Dough (Fine) -> Raw Nwasser
                    new SieveRecipe(wheatDough.get(), 1, false, MeshRequirement.FINE_ONLY,
                            ModItems.RAW_NWASSER.get(), 1, 65.0F, false),
                    // Wheat Dough (Coarse) -> Raw Mhammes
                    new SieveRecipe(wheatDough.get(), 1, false, MeshRequirement.COARSE_ONLY,
                            ModItems.RAW_MHAMMES.get(), 1, 65.0F, true)
            );
        }
        return recipes;
    }

    public static boolean isIngredient(ItemStack stack) {
        return !stack.isEmpty() && getRecipes().stream().anyMatch(r -> stack.is(r.input()));
    }

    private final ItemStackHandler inputHandler = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            work = 0.0F;
            sync();
        }

        @Override
        public int getSlotLimit(int slot) {
            return MAX_INPUT_STACK;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isIngredient(stack);
        }
    };

    private final ItemStackHandler outputHandler = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            sync();
        }
    };

    private final FluidTank waterTank = new FluidTank(MAX_WATER_MB, fs -> fs.getFluid() == Fluids.WATER) {
        @Override
        protected void onContentsChanged() {
            sync();
        }
    };

    // Capability wrappers for directional automation: top = insert input, bottom = extract output, sides = water
    private final IItemHandler topInsertOnly = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return inputHandler.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return inputHandler.insertItem(slot, stack, simulate);
        }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return inputHandler.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return inputHandler.isItemValid(slot, stack); }
    };

    private final IItemHandler bottomExtractOnly = new IItemHandler() {
        @Override public int getSlots() { return 1; }
        @Override public @NotNull ItemStack getStackInSlot(int slot) { return outputHandler.getStackInSlot(slot); }
        @Override public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) { return stack; }
        @Override public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
            return outputHandler.extractItem(slot, amount, simulate);
        }
        @Override public int getSlotLimit(int slot) { return outputHandler.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, @NotNull ItemStack stack) { return false; }
    };

    private final LazyOptional<IItemHandler> topCap = LazyOptional.of(() -> topInsertOnly);
    private final LazyOptional<IItemHandler> bottomCap = LazyOptional.of(() -> bottomExtractOnly);
    private final LazyOptional<IFluidHandler> waterCap = LazyOptional.of(() -> waterTank);

    private float work = 0.0F;
    private int manualShakeTicks = 0;
    private int soundCooldown = 0;

    // Client-side smooth animation state (interpolated with partialTick)
    private float shakeEnergy = 0.0F;
    private float prevShakeEnergy = 0.0F;
    private float swirlPhase = 0.0F;
    private float prevSwirlPhase = 0.0F;

    public SemolinaSieveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SEMOLINA_SIEVE.get(), pos, state);
    }

    // ---- Tickers ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, SemolinaSieveBlockEntity sieve) {
        boolean wasManual = sieve.manualShakeTicks > 0;
        if (sieve.manualShakeTicks > 0) {
            sieve.manualShakeTicks--;
        }

        SieveRecipe recipe = sieve.findActiveRecipe();
        if (recipe == null || !sieve.canFitOutput(recipe)) {
            if (sieve.work > 0.0F) {
                sieve.work = 0.0F;
                sieve.sync();
            }
            return;
        }

        boolean manual = wasManual;
        float gain = manual ? MANUAL_WORK_PER_TICK : PASSIVE_WORK_PER_TICK;
        sieve.work += gain;

        // Sound & particle feedback only while manually shaking
        if (manual) {
            if (sieve.soundCooldown > 0) {
                sieve.soundCooldown--;
            } else {
                float progress = Mth.clamp(sieve.work / recipe.workRequired(), 0.0F, 1.0F);
                float pitch = 0.85F + progress * 0.42F + (level.random.nextFloat() - 0.5F) * 0.06F;
                level.playSound(null, pos,
                        recipe.pelletResult() || recipe.requiresWater() ? SoundEvents.BRUSH_GRAVEL : SoundEvents.BRUSH_SAND,
                        SoundSource.BLOCKS, 0.55F, pitch);
                sieve.soundCooldown = 5;
            }

            if (level instanceof ServerLevel serverLevel) {
                DustParticleOptions dust = recipe.output() == ModItems.FINE_FLOUR.get() ? FLOUR_DUST : SEMOLINA_DUST;
                double cx = pos.getX() + 0.5D + (level.random.nextDouble() - 0.5D) * 0.42D;
                double cz = pos.getZ() + 0.5D + (level.random.nextDouble() - 0.5D) * 0.42D;
                // Under-mesh sifted dust
                serverLevel.sendParticles(dust, cx, pos.getY() + 0.07D, cz,
                        2, 0.06D, 0.01D, 0.06D, 0.01D);
                // Upward grain hop when vigorously shaking
                if (level.random.nextFloat() < 0.55F) {
                    ItemStack sample = sieve.getInput();
                    if (!sample.isEmpty()) {
                        serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, sample),
                                pos.getX() + 0.5D + (level.random.nextDouble() - 0.5D) * 0.36D,
                                pos.getY() + 0.24D,
                                pos.getZ() + 0.5D + (level.random.nextDouble() - 0.5D) * 0.36D,
                                1, 0.04D, 0.06D, 0.04D, 0.035D);
                    }
                }
            }
        } else {
            sieve.soundCooldown = 0;
        }

        // Complete batch
        if (sieve.work >= recipe.workRequired()) {
            sieve.completeRecipe(recipe);
        } else if (level.getGameTime() % 6 == 0) {
            // Keep client progress bar / grain morph smoothly synced
            sieve.sync();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SemolinaSieveBlockEntity sieve) {
        sieve.prevShakeEnergy = sieve.shakeEnergy;
        sieve.prevSwirlPhase = sieve.swirlPhase;

        if (sieve.manualShakeTicks > 0) {
            sieve.manualShakeTicks--;
        }

        boolean active = sieve.hasActiveRecipe();
        float targetEnergy = (sieve.manualShakeTicks > 0 && active) ? 1.0F : 0.0F;

        // Smooth momentum ramp-up and inertia decay
        float rate = targetEnergy > sieve.shakeEnergy ? 0.32F : 0.11F;
        sieve.shakeEnergy = Mth.lerp(rate, sieve.shakeEnergy, targetEnergy);
        if (sieve.shakeEnergy < 0.005F && targetEnergy == 0.0F) {
            sieve.shakeEnergy = 0.0F;
        }

        if (sieve.shakeEnergy > 0.005F) {
            sieve.swirlPhase += 0.18F + 0.58F * sieve.shakeEnergy;
            if (sieve.swirlPhase > Mth.TWO_PI * 100.0F) {
                sieve.swirlPhase -= Mth.TWO_PI * 100.0F;
                sieve.prevSwirlPhase -= Mth.TWO_PI * 100.0F;
            }
        }
    }

    private void completeRecipe(SieveRecipe recipe) {
        ItemStack in = inputHandler.getStackInSlot(0);
        in.shrink(recipe.inputCount());
        inputHandler.setStackInSlot(0, in);

        if (recipe.requiresWater()) {
            waterTank.drain(WATER_PER_BATCH, IFluidHandler.FluidAction.EXECUTE);
        }

        ItemStack out = outputHandler.getStackInSlot(0);
        if (out.isEmpty()) {
            outputHandler.setStackInSlot(0, new ItemStack(recipe.output(), recipe.outputCount()));
        } else if (out.is(recipe.output())) {
            out.grow(recipe.outputCount());
            outputHandler.setStackInSlot(0, out);
        }

        work = 0.0F;
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.BAMBOO_WOOD_STEP, SoundSource.BLOCKS, 0.75F, 1.35F);
            level.playSound(null, worldPosition, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.45F, 1.25F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(recipe.output())),
                        worldPosition.getX() + 0.5D, worldPosition.getY() + 0.28D, worldPosition.getZ() + 0.5D,
                        8, 0.16D, 0.07D, 0.16D, 0.05D);
            }
        }
        sync();
    }

    // ---- Recipe helpers ----

    @Nullable
    public SieveRecipe findActiveRecipe() {
        ItemStack in = inputHandler.getStackInSlot(0);
        if (in.isEmpty()) {
            return null;
        }
        boolean fine = isFineMesh();
        int water = waterTank.getFluidAmount();
        for (SieveRecipe recipe : getRecipes()) {
            if (recipe.matches(in, water, fine)) {
                return recipe;
            }
        }
        return null;
    }

    public boolean hasActiveRecipe() {
        SieveRecipe r = findActiveRecipe();
        return r != null && canFitOutput(r);
    }

    private boolean canFitOutput(SieveRecipe recipe) {
        ItemStack out = outputHandler.getStackInSlot(0);
        if (out.isEmpty()) {
            return true;
        }
        return out.is(recipe.output()) && out.getCount() + recipe.outputCount() <= out.getMaxStackSize();
    }

    public boolean needsWaterHint() {
        ItemStack in = getInput();
        return !in.isEmpty() && in.is(ModItems.SEMOLINA.get()) && !isFineMesh() && waterTank.getFluidAmount() < WATER_PER_BATCH;
    }

    public boolean needsMoreInputHint() {
        ItemStack in = getInput();
        return !in.isEmpty() && in.is(ModItems.SEMOLINA.get()) && in.getCount() < 2
                && waterTank.getFluidAmount() >= WATER_PER_BATCH;
    }

    // ---- Player interactions ----

    public boolean addIngredient(Player player, ItemStack held) {
        if (!outputHandler.getStackInSlot(0).isEmpty() || !isIngredient(held)) {
            return false;
        }
        ItemStack existing = inputHandler.getStackInSlot(0);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameTags(existing, held)) {
            return false;
        }
        if (existing.getCount() >= MAX_INPUT_STACK) {
            return false;
        }
        ItemStack inserted = existing.isEmpty() ? held.copyWithCount(1) : existing.copyWithCount(existing.getCount() + 1);
        inputHandler.setStackInSlot(0, inserted);
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        return true;
    }

    public boolean addWater(int amountMb) {
        int filled = waterTank.fill(new FluidStack(Fluids.WATER, amountMb), IFluidHandler.FluidAction.EXECUTE);
        if (filled > 0 && level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SPLASH,
                    worldPosition.getX() + 0.5D, worldPosition.getY() + 0.25D, worldPosition.getZ() + 0.5D,
                    8, 0.18D, 0.05D, 0.18D, 0.04D);
        }
        return filled > 0;
    }

    public void pulseManualShake() {
        if (level == null) {
            return;
        }
        manualShakeTicks = MANUAL_SHAKE_HOLD_TICKS;
        level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_MANUAL_SHAKE, 0);
    }

    public boolean takeOutput(Player player) {
        ItemStack out = outputHandler.getStackInSlot(0);
        if (out.isEmpty()) {
            return false;
        }
        giveTo(player, out.copy());
        outputHandler.setStackInSlot(0, ItemStack.EMPTY);
        return true;
    }

    public boolean takeInput(Player player) {
        ItemStack in = inputHandler.getStackInSlot(0);
        if (in.isEmpty()) {
            return false;
        }
        giveTo(player, in.copyWithCount(1));
        in.shrink(1);
        inputHandler.setStackInSlot(0, in);
        return true;
    }

    private static void giveTo(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        ItemStack in = inputHandler.getStackInSlot(0);
        if (!in.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D, in);
        }
        ItemStack out = outputHandler.getStackInSlot(0);
        if (!out.isEmpty()) {
            Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D, out);
        }
    }

    public int getComparatorSignal() {
        if (!outputHandler.getStackInSlot(0).isEmpty()) {
            return 15;
        }
        if (inputHandler.getStackInSlot(0).isEmpty()) {
            return 0;
        }
        return 1 + Math.round(getProgressRatio() * 13.0F);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_MANUAL_SHAKE) {
            manualShakeTicks = MANUAL_SHAKE_HOLD_TICKS;
            return true;
        }
        return super.triggerEvent(id, param);
    }

    // ---- Rendering accessors ----

    public boolean isFineMesh() {
        return getBlockState().hasProperty(SemolinaSieveBlock.FINE_MESH)
                && getBlockState().getValue(SemolinaSieveBlock.FINE_MESH);
    }

    public ItemStack getInput() {
        return inputHandler.getStackInSlot(0);
    }

    public ItemStack getOutput() {
        return outputHandler.getStackInSlot(0);
    }

    public int getWaterAmount() {
        return waterTank.getFluidAmount();
    }

    public boolean isWet() {
        return waterTank.getFluidAmount() >= WATER_PER_BATCH;
    }

    public float getProgressRatio() {
        SieveRecipe r = findActiveRecipe();
        if (r == null || r.workRequired() <= 0.0F) {
            return 0.0F;
        }
        return Mth.clamp(work / r.workRequired(), 0.0F, 1.0F);
    }

    public float getShakeEnergy(float partialTick) {
        return Mth.lerp(partialTick, prevShakeEnergy, shakeEnergy);
    }

    public float getSwirlPhase(float partialTick) {
        return Mth.lerp(partialTick, prevSwirlPhase, swirlPhase);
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
        } else if (cap == ForgeCapabilities.FLUID_HANDLER) {
            if (side == null || side.getAxis().isHorizontal()) {
                return waterCap.cast();
            }
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        topCap.invalidate();
        bottomCap.invalidate();
        waterCap.invalidate();
    }

    // ---- Persistence & Sync ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Input", inputHandler.serializeNBT());
        tag.put("Output", outputHandler.serializeNBT());
        tag.put("Water", waterTank.writeToNBT(new CompoundTag()));
        tag.putFloat("Work", work);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Input")) {
            inputHandler.deserializeNBT(tag.getCompound("Input"));
        }
        if (tag.contains("Output")) {
            outputHandler.deserializeNBT(tag.getCompound("Output"));
        }
        if (tag.contains("Water")) {
            waterTank.readFromNBT(tag.getCompound("Water"));
        }
        work = tag.getFloat("Work");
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
