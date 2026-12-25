package com.tunisiandelight.item;

import com.tunisiandelight.block.HarissaJarBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** A Harissa Jar carried full: places the jar block with 4 Harissa, or 4 Harissa Arbi, inside. */
public class FullHarissaJarItem extends ItemNameBlockItem {
    private final boolean arbi;

    public FullHarissaJarItem(Block block, boolean arbi, Properties properties) {
        super(block, properties);
        this.arbi = arbi;
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        return state == null ? null : state
                .setValue(HarissaJarBlock.AMOUNT, HarissaJarBlock.MAX_AMOUNT)
                .setValue(HarissaJarBlock.ARBI, arbi);
    }

    /** The block's own item stays the empty jar. */
    @Override
    public void registerBlocks(Map<Block, Item> blockToItem, Item item) {
    }

    @Override
    public void removeFromBlockToItemMap(Map<Block, Item> blockToItem, Item item) {
    }
}
