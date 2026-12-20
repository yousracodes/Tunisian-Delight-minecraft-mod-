package com.tunisiandelight.block;

import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import vectorwing.farmersdelight.common.block.PieBlock;

/**
 * Placeable Tunisian Tajine, behaving like a Farmer's Delight pie:
 * placed directly on a surface (no plate), right-click with a knife to cut one
 * Tunisian Tajine Slice, or with an empty hand to eat a slice. 4 slices per tajine.
 */
public class TunisianTajineBlock extends PieBlock {

    public TunisianTajineBlock(Properties properties) {
        super(properties, ModItems.TUNISIAN_TAJINE_SLICE);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && !player.isCreative()) {
            int bites = state.getValue(BITES);
            ItemStack drop = bites == 0
                    ? new ItemStack(ModItems.TUNISIAN_TAJINE.get())
                    : new ItemStack(ModItems.TUNISIAN_TAJINE_SLICE.get(), getMaxBites() - bites);
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), drop);
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}
