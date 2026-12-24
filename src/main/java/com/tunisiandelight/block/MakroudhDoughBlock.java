package com.tunisiandelight.block;

import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The flat Yoyo Dough sheet after Dried Dates are spread on it, on its way to Makroudh.
 * <p>
 * STAGE 0 = sheet with the date filling, 1 = half rolled, 2 = rolled log (4 pieces),
 * 3-5 = log with 1-3 pieces already cut off. Cutting the 4th piece uses up the log.
 * <ul>
 *   <li>Right-click (anything but a knife) twice to roll the sheet up around the filling.</li>
 *   <li>Right-click the log with a knife to cut one Raw Makroudh (4 per dough).</li>
 * </ul>
 * FACING follows the sheet's orientation to the player so the log lies across their view.
 */
public class MakroudhDoughBlock extends HorizontalDirectionalBlock {
    public static final int ROLLED = 2;
    public static final int MAX_STAGE = 5;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, MAX_STAGE);

    // Shapes for FACING = north/south (log runs along X); east/west use the rotated copies
    private static final VoxelShape SHEET = Block.box(0, 0, 0, 16, 2, 16);
    private static final VoxelShape[] SHAPES_X = {
            SHEET,
            Shapes.or(Block.box(0, 0, 0, 16, 1, 10), Block.box(1, 0, 9, 15, 3, 13)),
            Block.box(1, 0, 5, 15, 3, 11),
            Block.box(1, 0, 5, 11.5D, 3, 11),
            Block.box(1, 0, 5, 8, 3, 11),
            Block.box(1, 0, 5, 4.5D, 3, 11)
    };
    private static final VoxelShape[] SHAPES_Z = {
            SHEET,
            Shapes.or(Block.box(6, 0, 0, 16, 1, 16), Block.box(3, 0, 1, 7, 3, 15)),
            Block.box(5, 0, 1, 11, 3, 15),
            Block.box(5, 0, 1, 11, 3, 11.5D),
            Block.box(5, 0, 1, 11, 3, 8),
            Block.box(5, 0, 1, 11, 3, 4.5D)
    };

    public MakroudhDoughBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction.Axis axis = state.getValue(FACING).getAxis();
        return (axis == Direction.Axis.Z ? SHAPES_X : SHAPES_Z)[state.getValue(STAGE)];
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        int stage = state.getValue(STAGE);
        ItemStack held = player.getItemInHand(hand);
        boolean holdingKnife = held.is(ModTags.KNIVES);

        if (stage < ROLLED) {
            if (holdingKnife) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable(
                            "message.tunisiandelight.makroudh_dough_not_rolled", stage, ROLLED), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // Roll the sheet up one step around the date filling
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(STAGE, stage + 1), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F + stage * 0.15F);
                spawnDoughParticles(level, pos, 6);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!holdingKnife) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.makroudh_dough_needs_knife"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Cut one diamond-shaped piece off the end of the log
        if (!level.isClientSide) {
            ItemStack raw = new ItemStack(ModItems.RAW_MAKROUDH.get());
            if (!player.getInventory().add(raw)) {
                player.drop(raw, false);
            }
            if (stage >= MAX_STAGE) {
                level.removeBlock(pos, false);
            } else {
                level.setBlock(pos, state.setValue(STAGE, stage + 1), Block.UPDATE_ALL);
            }
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 1.1F);
            spawnDoughParticles(level, pos, 4);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void spawnDoughParticles(Level level, BlockPos pos, int count) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.DRIED_DATE.get())),
                    pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D,
                    count, 0.25D, 0.02D, 0.25D, 0.05D);
        }
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.RAW_MAKROUDH.get());
    }
}
