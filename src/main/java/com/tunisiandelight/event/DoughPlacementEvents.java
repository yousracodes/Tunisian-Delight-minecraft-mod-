package com.tunisiandelight.event;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/**
 * Right-clicking the top of a plain solid block with Farmer's Delight Wheat Dough
 * places a dough ball (Yoyo Dough) that can be flattened and cut with a Yoyo Cutter.
 * Blocks with their own interaction (cutting board, ovens, crafting table, chests...)
 * are left alone so dough still works in them.
 */
@Mod.EventBusSubscriber(modid = TunisianDelight.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class DoughPlacementEvents {

    @SubscribeEvent
    public static void onRightClickWithDough(PlayerInteractEvent.RightClickBlock event) {
        ItemStack held = event.getItemStack();
        if (!held.is(vectorwing.farmersdelight.common.registry.ModItems.WHEAT_DOUGH.get())) {
            return;
        }
        if (event.getFace() != Direction.UP) {
            return;
        }

        Level level = event.getLevel();
        BlockPos clickedPos = event.getPos();
        BlockState clicked = level.getBlockState(clickedPos);

        // Don't steal clicks from interactive blocks
        if (level.getBlockEntity(clickedPos) != null || clicked.getMenuProvider(level, clickedPos) != null) {
            return;
        }
        if (!clicked.isFaceSturdy(level, clickedPos, Direction.UP)) {
            return;
        }

        BlockPos placePos = clickedPos.above();
        if (!level.getBlockState(placePos).canBeReplaced()) {
            return;
        }

        Player player = event.getEntity();
        if (!level.isClientSide) {
            level.setBlock(placePos, ModBlocks.YOYO_DOUGH.get().defaultBlockState(), Block.UPDATE_ALL);
            level.playSound(null, placePos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
