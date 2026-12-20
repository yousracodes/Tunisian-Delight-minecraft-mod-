package com.tunisiandelight.block;

import com.tunisiandelight.blockentity.OiledSkilletBlockEntity;
import com.tunisiandelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.registry.ModItems;
import vectorwing.farmersdelight.common.tag.ModTags;

public class OiledSkilletBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty SUPPORT = BooleanProperty.create("support");

    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 4.0D, 15.0D);
    private static final VoxelShape SHAPE_WITH_TRAY = Shapes.or(
            SHAPE, Block.box(0.0D, -1.0D, 0.0D, 16.0D, 0.0D, 16.0D));

    public OiledSkilletBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(SUPPORT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SUPPORT);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SUPPORT) ? SHAPE_WITH_TRAY : SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN) {
            return state.setValue(SUPPORT, neighborState.is(ModTags.TRAY_HEAT_SOURCES));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.SKILLET.get());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof OiledSkilletBlockEntity skillet) {
            return skillet.handleInteraction(player, hand);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof OiledSkilletBlockEntity skillet) {
                skillet.dropContentsOnBreak(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof OiledSkilletBlockEntity skillet)) {
            return;
        }
        if (!skillet.isHeated() || skillet.getOilLevel() <= 0) {
            return;
        }

        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + skillet.getOilSurfaceY();
        double cz = pos.getZ() + 0.5D;

        if (skillet.isActivelyFrying()) {
            // Sizzling hot oil sound & bubbles!
            if (random.nextDouble() < 0.25D) {
                level.playLocalSound(cx, cy, cz, SoundEvents.CAMPFIRE_CRACKLE,
                        SoundSource.BLOCKS, 0.45F, 1.5F + random.nextFloat() * 0.35F, false);
            }
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.BUBBLE_POP,
                        cx + (random.nextDouble() - 0.5D) * 0.5D,
                        cy + 0.01D,
                        cz + (random.nextDouble() - 0.5D) * 0.5D,
                        0.0D, 0.015D, 0.0D);
            }
            if (random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.SMOKE,
                        cx + (random.nextDouble() - 0.5D) * 0.45D,
                        cy + 0.05D,
                        cz + (random.nextDouble() - 0.5D) * 0.45D,
                        0.0D, 0.025D, 0.0D);
            }
        } else if (random.nextInt(5) == 0) {
            // Subtle shimmer bubble when oil is hot and ready for frying
            level.addParticle(ParticleTypes.BUBBLE_POP,
                    cx + (random.nextDouble() - 0.5D) * 0.45D,
                    cy + 0.01D,
                    cz + (random.nextDouble() - 0.5D) * 0.45D,
                    0.0D, 0.01D, 0.0D);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OiledSkilletBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.OILED_SKILLET.get(),
                OiledSkilletBlockEntity::serverTick);
    }
}
