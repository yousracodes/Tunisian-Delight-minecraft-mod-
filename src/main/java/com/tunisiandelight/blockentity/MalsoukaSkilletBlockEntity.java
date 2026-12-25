package com.tunisiandelight.blockentity;

import com.tunisiandelight.block.MalsoukaSkilletBlock;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.block.SkilletBlock;
import vectorwing.farmersdelight.common.block.entity.HeatableBlockEntity;
import vectorwing.farmersdelight.common.block.entity.SkilletBlockEntity;
import vectorwing.farmersdelight.common.registry.ModSounds;

/**
 * Malsouka cooking on a skillet: 4 dabs of dough cover the pan, the film cooks for
 * 2 seconds, and then there are 4 seconds to lift it off before it burns away.
 */
public class MalsoukaSkilletBlockEntity extends BlockEntity implements HeatableBlockEntity {
    public static final int DABS_NEEDED = 4;
    public static final int READY_TICKS = 40;
    public static final int BURN_TICKS = READY_TICKS + 80;
    /** An unfinished film dries out this long after the last dab. */
    private static final int DRY_OUT_TICKS = 100;
    private static final int MIN_TICKS_BETWEEN_DABS = 4;

    private ItemStack skilletStack = new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.SKILLET.get());
    private int dabs = 0;
    /** Ticks since the last dab while unfinished, then ticks spent cooking. */
    private int timer = 0;

    private long lastHitTime = 0L;
    private long lastDabTime = 0L;
    private boolean revertingToSkillet = false;

    public MalsoukaSkilletBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MALSOUKA_SKILLET.get(), pos, state);
    }

    /** Runs on both sides; the client only advances the timer so the film browns smoothly. */
    public static void tick(Level level, BlockPos pos, BlockState state, MalsoukaSkilletBlockEntity skillet) {
        boolean complete = skillet.isComplete();
        if (complete && !skillet.isHeated(level, pos)) {
            return;
        }
        skillet.timer++;
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        skillet.setChanged();

        if (!complete) {
            if (skillet.timer >= DRY_OUT_TICKS) {
                skillet.spawnParticles(serverLevel, ParticleTypes.SMOKE, 6);
                skillet.revertToPlainSkillet();
            }
            return;
        }

        if (skillet.timer == READY_TICKS) {
            level.playSound(null, pos, ModSounds.BLOCK_SKILLET_SIZZLE.get(), SoundSource.BLOCKS, 0.8F, 1.3F);
            skillet.spawnParticles(serverLevel, ParticleTypes.CLOUD, 5);
            skillet.sync();
        } else if (skillet.timer >= BURN_TICKS) {
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 0.8F);
            skillet.spawnParticles(serverLevel, ParticleTypes.LARGE_SMOKE, 10);
            skillet.revertToPlainSkillet();
        } else if (skillet.timer > BURN_TICKS - 30 && skillet.timer % 5 == 0) {
            // About to burn: darker smoke as a warning
            skillet.spawnParticles(serverLevel, ParticleTypes.SMOKE, 3);
        }
    }

    /**
     * Server side: one hit with Wheat Dough. Holding the attack button re-sends the hit
     * every tick in survival, so a hit only counts after the button was let go.
     */
    public void hitWithDough(Player player, ItemStack dough) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long now = level.getGameTime();
        boolean buttonHeld = dabs > 0 && now - lastHitTime <= 1;
        lastHitTime = now;
        if (isComplete() || buttonHeld || (dabs > 0 && now - lastDabTime < MIN_TICKS_BETWEEN_DABS)) {
            return;
        }

        lastDabTime = now;
        dabs++;
        timer = 0;
        // The whole sheet costs one dough, paid when the film is finished
        if (isComplete() && !player.getAbilities().instabuild) {
            dough.shrink(1);
        }
        level.playSound(null, worldPosition, ModSounds.BLOCK_SKILLET_ADD_FOOD.get(), SoundSource.BLOCKS,
                0.8F, 0.9F + dabs * 0.1F);
        spawnParticles(serverLevel, ParticleTypes.POOF, 2);
        sync();
    }

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            if (!isComplete()) {
                player.displayClientMessage(Component.translatable(
                        "message.tunisiandelight.malsouka_keep_dabbing", dabs, DABS_NEEDED), true);
            } else if (!isReady()) {
                player.displayClientMessage(Component.translatable(
                        "message.tunisiandelight.malsouka_still_wet"), true);
            } else if (!player.getItemInHand(hand).isEmpty()) {
                player.displayClientMessage(Component.translatable(
                        "message.tunisiandelight.malsouka_needs_empty_hand"), true);
            } else {
                player.setItemInHand(hand, new ItemStack(ModItems.MALSOUKA.get()));
                level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.1F);
                revertToPlainSkillet();
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void revertToPlainSkillet() {
        if (level == null || level.isClientSide) {
            return;
        }
        revertingToSkillet = true;
        BlockState current = getBlockState();
        level.setBlock(worldPosition, vectorwing.farmersdelight.common.registry.ModBlocks.SKILLET.get()
                .defaultBlockState()
                .setValue(SkilletBlock.FACING, current.getValue(MalsoukaSkilletBlock.FACING))
                .setValue(SkilletBlock.SUPPORT, current.getValue(MalsoukaSkilletBlock.SUPPORT)), Block.UPDATE_ALL);
        if (level.getBlockEntity(worldPosition) instanceof SkilletBlockEntity plainSkillet) {
            plainSkillet.setSkilletItem(skilletStack.copy());
        }
    }

    public void dropContentsOnBreak() {
        if (level == null || revertingToSkillet) {
            return;
        }
        if (isReady()) {
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                    new ItemStack(ModItems.MALSOUKA.get()));
        }
        Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                skilletStack.copy());
    }

    private void spawnParticles(ServerLevel serverLevel, ParticleOptions particle, int count) {
        serverLevel.sendParticles(particle,
                worldPosition.getX() + 0.5D, worldPosition.getY() + 0.2D, worldPosition.getZ() + 0.5D,
                count, 0.2D, 0.03D, 0.2D, 0.01D);
    }

    public void setSkilletStack(ItemStack stack) {
        if (!stack.isEmpty()) {
            this.skilletStack = stack.copy();
        }
    }

    public int getDabs() {
        return dabs;
    }

    public int getTimer() {
        return timer;
    }

    public boolean isComplete() {
        return dabs >= DABS_NEEDED;
    }

    public boolean isReady() {
        return isComplete() && timer >= READY_TICKS;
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
        tag.put("SkilletItem", skilletStack.save(new CompoundTag()));
        tag.putInt("Dabs", dabs);
        tag.putInt("Timer", timer);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        setSkilletStack(ItemStack.of(tag.getCompound("SkilletItem")));
        dabs = tag.getInt("Dabs");
        timer = tag.getInt("Timer");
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
