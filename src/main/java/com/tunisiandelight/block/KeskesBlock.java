package com.tunisiandelight.block;

import com.tunisiandelight.blockentity.KeskesBlockEntity;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class KeskesBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 14.0D, 14.0D);

    public KeskesBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof KeskesBlockEntity keskes) {
            return keskes.handleInteraction(player, hand);
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof KeskesBlockEntity keskes) {
                keskes.dropContents(level, pos);
                level.updateNeighbourForOutputSignal(pos, this);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof KeskesBlockEntity keskes) {
            return keskes.getComparatorSignal();
        }
        return 0;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof KeskesBlockEntity keskes)) {
            return;
        }
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY() + 0.90D;
        double cz = pos.getZ() + 0.5D;

        if (keskes.isReceivingSteam()) {
            // Simmering water ambience from the lower chamber
            if (random.nextDouble() < 0.12D) {
                level.playLocalSound(cx, cy, cz, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT,
                        SoundSource.BLOCKS, 0.30F, 1.1F + random.nextFloat() * 0.2F, false);
            }

            // Steam rising through perforated grate
            if (random.nextInt(2) == 0) {
                level.addParticle(ParticleTypes.CLOUD,
                        cx + (random.nextDouble() - 0.5D) * 0.35D,
                        cy,
                        cz + (random.nextDouble() - 0.5D) * 0.35D,
                        0.0D, 0.04D, 0.0D);
            }

            // Gentle lid rattle sound while actively steaming with lid closed
            if (keskes.isSteaming() && random.nextDouble() < 0.08D) {
                level.playLocalSound(cx, cy, cz, SoundEvents.LANTERN_STEP,
                        SoundSource.BLOCKS, 0.25F, 1.6F + random.nextFloat() * 0.2F, false);
            }
        }

        // Tall vertical ready plume when finished!
        if (keskes.hasServingsReady() && random.nextInt(2) == 0) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    cx + (random.nextDouble() - 0.5D) * 0.12D,
                    cy + 0.15D,
                    cz + (random.nextDouble() - 0.5D) * 0.12D,
                    0.0D, 0.045D, 0.0D);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KeskesBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.KESKES.get(),
                level.isClientSide ? KeskesBlockEntity::clientTick : KeskesBlockEntity::serverTick);
    }
}
