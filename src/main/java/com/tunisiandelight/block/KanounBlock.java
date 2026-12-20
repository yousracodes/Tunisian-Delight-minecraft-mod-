package com.tunisiandelight.block;

import com.tunisiandelight.blockentity.KanounBlockEntity;
import com.tunisiandelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.item.ShovelItem;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

public class KanounBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4.0D, 0.0D, 4.0D, 12.0D, 4.0D, 12.0D),   // foot + waist
            Block.box(1.0D, 4.0D, 1.0D, 15.0D, 10.5D, 15.0D)   // bowl, rim and grill
    );

    /** x/z (block-relative) of the four food spots on the grill rack. */
    private static final double[][] GRILL_SPOTS = {
            {0.34D, 0.34D}, {0.66D, 0.34D}, {0.34D, 0.66D}, {0.66D, 0.66D}
    };

    public KanounBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(LIT, Boolean.FALSE));
    }

    public static double[] grillSpot(int slot) {
        return GRILL_SPOTS[slot];
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(LIT, Boolean.FALSE);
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
        if (!(level.getBlockEntity(pos) instanceof KanounBlockEntity kanoun)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        boolean lit = state.getValue(LIT);

        // 1. Light it with flint & steel (or a fire charge)
        if (!lit && (held.is(Items.FLINT_AND_STEEL) || held.is(Items.FIRE_CHARGE))) {
            if (!level.isClientSide) {
                if (kanoun.tryLight()) {
                    if (held.is(Items.FLINT_AND_STEEL)) {
                        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                        held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                    } else {
                        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                        if (!player.getAbilities().instabuild) {
                            held.shrink(1);
                        }
                    }
                } else {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.kanoun_needs_coal"), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Smother the coals with a shovel
        if (lit && held.getItem() instanceof ShovelItem) {
            if (!level.isClientSide) {
                kanoun.extinguish();
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8F, 1.0F);
                held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3. Lay food on the grill rack
        if (!held.isEmpty() && !KanounBlockEntity.isFuel(held) && kanoun.canGrill(held)) {
            if (!level.isClientSide && kanoun.addToGrill(player, held)) {
                level.playSound(null, pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6F, 1.6F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4. Empty hand picks up cooked food (sneak to open the screen instead)
        if (held.isEmpty() && !player.isShiftKeyDown()) {
            if (!level.isClientSide && kanoun.takeCooked(player)) {
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
                return InteractionResult.SUCCESS;
            }
        }

        // 5. Otherwise open the coal screen
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, kanoun, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (state.getValue(LIT) && entity instanceof LivingEntity && !entity.fireImmune()) {
            DamageSource source = level.damageSources().hotFloor();
            entity.hurt(source, 1.0F);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof KanounBlockEntity kanoun) {
                kanoun.dropContents(level, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        double cx = pos.getX() + 0.5D;
        double cy = pos.getY();
        double cz = pos.getZ() + 0.5D;

        if (random.nextInt(8) == 0) {
            level.playLocalSound(cx, cy + 0.5D, cz, SoundEvents.CAMPFIRE_CRACKLE,
                    SoundSource.BLOCKS, 0.5F + random.nextFloat() * 0.3F, 0.8F + random.nextFloat() * 0.4F, false);
        }
        // Glowing coal pops
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SMALL_FLAME,
                    cx + (random.nextDouble() - 0.5D) * 0.6D, cy + 0.5D,
                    cz + (random.nextDouble() - 0.5D) * 0.6D, 0.0D, 0.01D, 0.0D);
        }
        if (random.nextInt(10) == 0) {
            level.addParticle(ParticleTypes.LAVA,
                    cx + (random.nextDouble() - 0.5D) * 0.5D, cy + 0.5D,
                    cz + (random.nextDouble() - 0.5D) * 0.5D, 0.0D, 0.0D, 0.0D);
        }
        // Smoke rising through the grill, thicker when food is on it
        boolean cooking = false;
        if (level.getBlockEntity(pos) instanceof KanounBlockEntity kanoun) {
            for (int i = 0; i < KanounBlockEntity.GRILL_SLOTS; i++) {
                if (!kanoun.getGrillItem(i).isEmpty()) {
                    cooking = true;
                    break;
                }
            }
        }
        if (random.nextInt(cooking ? 2 : 5) == 0) {
            level.addParticle(cooking ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SMOKE,
                    cx + (random.nextDouble() - 0.5D) * 0.5D, cy + 0.7D,
                    cz + (random.nextDouble() - 0.5D) * 0.5D, 0.0D, cooking ? 0.04D : 0.02D, 0.0D);
        }
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new KanounBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.KANOUN.get(), KanounBlockEntity::serverTick);
    }
}
