package com.tunisiandelight.event;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.OiledSkilletBlock;
import com.tunisiandelight.blockentity.OiledSkilletBlockEntity;
import com.tunisiandelight.registry.ModBlocks;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vectorwing.farmersdelight.common.block.SkilletBlock;
import vectorwing.farmersdelight.common.block.entity.SkilletBlockEntity;

@Mod.EventBusSubscriber(modid = TunisianDelight.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class SkilletOilEvents {

    /** The skillet item (with its enchantments and damage) behind a placed Farmer's Delight skillet. */
    static ItemStack copySkilletItem(SkilletBlockEntity skillet) {
        CompoundTag tag = skillet.writeSkilletItem(new CompoundTag());
        return tag.contains("Skillet")
                ? ItemStack.of(tag.getCompound("Skillet"))
                : new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.SKILLET.get());
    }

    @SubscribeEvent
    public static void onRightClickSkillet(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        if (!state.is(vectorwing.farmersdelight.common.registry.ModBlocks.SKILLET.get())) {
            return;
        }

        ItemStack held = event.getItemStack();
        if (held.isEmpty() || !held.is(ModTags.COOKING_OIL)) {
            return;
        }

        // Only pour oil into an empty skillet
        if (level.getBlockEntity(pos) instanceof SkilletBlockEntity fdSkillet && fdSkillet.hasStoredStack()) {
            return;
        }

        if (!level.isClientSide) {
            ItemStack savedSkillet = level.getBlockEntity(pos) instanceof SkilletBlockEntity fdSkillet
                    ? copySkilletItem(fdSkillet)
                    : ItemStack.EMPTY;

            BlockState oiledState = ModBlocks.OILED_SKILLET.get().defaultBlockState()
                    .setValue(OiledSkilletBlock.FACING, state.getValue(SkilletBlock.FACING))
                    .setValue(OiledSkilletBlock.SUPPORT, state.getValue(SkilletBlock.SUPPORT));

            level.setBlock(pos, oiledState, Block.UPDATE_ALL);

            if (level.getBlockEntity(pos) instanceof OiledSkilletBlockEntity oiledBE) {
                oiledBE.setSkilletStack(savedSkillet);
                oiledBE.setOilLevel(OiledSkilletBlockEntity.OIL_PER_BOTTLE);
            }

            Player player = event.getEntity();
            OiledSkilletBlockEntity.consumeOilItem(player, event.getHand(), held);

            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.95F, 1.0F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SPLASH,
                        pos.getX() + 0.5D, pos.getY() + 0.22D, pos.getZ() + 0.5D,
                        8, 0.18D, 0.03D, 0.18D, 0.04D);
            }
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
