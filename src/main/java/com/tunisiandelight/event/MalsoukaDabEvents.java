package com.tunisiandelight.event;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.MalsoukaSkilletBlock;
import com.tunisiandelight.blockentity.MalsoukaSkilletBlockEntity;
import com.tunisiandelight.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vectorwing.farmersdelight.common.block.SkilletBlock;
import vectorwing.farmersdelight.common.block.entity.SkilletBlockEntity;

/**
 * Hitting (left-clicking) a hot, empty, oil-free skillet with Wheat Dough dabs a thin
 * film of dough on it to make Malsouka. The hit is cancelled so it never breaks the pan.
 */
@Mod.EventBusSubscriber(modid = TunisianDelight.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class MalsoukaDabEvents {

    @SubscribeEvent
    public static void onHitSkillet(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        if (!held.is(vectorwing.farmersdelight.common.registry.ModItems.WHEAT_DOUGH.get())) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        // This event fires before the server's own reach check, so check it here
        if (player.isSpectator() || !player.canReach(pos, 1.5D) || !level.mayInteract(player, pos)) {
            return;
        }

        boolean serverHit = !level.isClientSide
                && event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START;
        BlockEntity blockEntity = level.getBlockEntity(pos);

        if (blockEntity instanceof MalsoukaSkilletBlockEntity skillet) {
            event.setCanceled(true);
            if (serverHit) {
                skillet.hitWithDough(player, held);
            }
        } else if (blockEntity instanceof SkilletBlockEntity plainSkillet && !plainSkillet.hasStoredStack()) {
            if (!plainSkillet.isHeated()) {
                if (serverHit) {
                    player.displayClientMessage(
                            Component.translatable("message.tunisiandelight.malsouka_needs_heat"), true);
                }
                return;
            }
            event.setCanceled(true);
            if (serverHit) {
                startMalsouka(level, pos, plainSkillet, player, held);
            }
        }
    }

    private static void startMalsouka(Level level, BlockPos pos, SkilletBlockEntity plainSkillet,
                                      Player player, ItemStack dough) {
        ItemStack skilletStack = SkilletOilEvents.copySkilletItem(plainSkillet);
        BlockState state = level.getBlockState(pos);
        level.setBlock(pos, ModBlocks.MALSOUKA_SKILLET.get().defaultBlockState()
                .setValue(MalsoukaSkilletBlock.FACING, state.getValue(SkilletBlock.FACING))
                .setValue(MalsoukaSkilletBlock.SUPPORT, state.getValue(SkilletBlock.SUPPORT)), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof MalsoukaSkilletBlockEntity skillet) {
            skillet.setSkilletStack(skilletStack);
            skillet.hitWithDough(player, dough);
        }
    }
}
