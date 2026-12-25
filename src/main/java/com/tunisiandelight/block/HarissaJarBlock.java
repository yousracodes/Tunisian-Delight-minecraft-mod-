package com.tunisiandelight.block;

import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A small glass jar that stores up to 4 Harissa, or 4 Harissa Arbi, but never both at once.
 * <ul>
 *   <li>Right-click with harissa to add one.</li>
 *   <li>Right-click with an empty hand to scoop one out.</li>
 * </ul>
 * Breaking a full jar drops it still full; otherwise it drops the empty jar and the harissa
 * left in it (see its loot table).
 */
public class HarissaJarBlock extends Block {
    public static final int MAX_AMOUNT = 4;
    /** The side with the paper label. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 0, MAX_AMOUNT);
    /** Which harissa is inside; always false while the jar is empty. */
    public static final BooleanProperty ARBI = BooleanProperty.create("arbi");

    private static final VoxelShape SHAPE = Block.box(5.0D, 0.0D, 5.0D, 11.0D, 9.0D, 11.0D);

    public HarissaJarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AMOUNT, 0).setValue(ARBI, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AMOUNT, ARBI);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        int amount = state.getValue(AMOUNT);
        boolean heldArbi = held.is(ModItems.HARISSA_ARBI.get());

        // Add one
        if (heldArbi || held.is(ModItems.HARISSA.get())) {
            if (!level.isClientSide) {
                if (amount > 0 && state.getValue(ARBI) != heldArbi) {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.harissa_jar_other_kind"), true);
                } else if (amount >= MAX_AMOUNT) {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.harissa_jar_full"), true);
                } else {
                    level.setBlock(pos, state.setValue(AMOUNT, amount + 1).setValue(ARBI, heldArbi), Block.UPDATE_ALL);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.7F, 1.1F);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Scoop one out
        if (amount == 0 || !held.isEmpty() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            boolean arbi = state.getValue(ARBI);
            ItemStack scoop = new ItemStack(arbi ? ModItems.HARISSA_ARBI.get() : ModItems.HARISSA.get());
            level.setBlock(pos, state.setValue(AMOUNT, amount - 1).setValue(ARBI, arbi && amount > 1), Block.UPDATE_ALL);
            if (!player.getInventory().add(scoop)) {
                player.drop(scoop, false);
            }
            level.playSound(null, pos, SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, 0.6F, 1.2F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        if (state.getValue(AMOUNT) == MAX_AMOUNT) {
            return new ItemStack(state.getValue(ARBI) ? ModItems.FULL_HARISSA_ARBI_JAR.get() : ModItems.FULL_HARISSA_JAR.get());
        }
        return super.getCloneItemStack(level, pos, state);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN && !state.canSurvive(level, pos)
                ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return state.getValue(AMOUNT) * 15 / MAX_AMOUNT;
    }
}
