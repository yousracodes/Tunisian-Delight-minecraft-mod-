package com.tunisiandelight.block;

import com.tunisiandelight.registry.ModBlocks;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Wheat dough placed on top of a block, ready to become Yoyo.
 * <p>
 * PROGRESS 0 = dough ball, 1-2 = being flattened, 3 = flat sheet covering the block,
 * 4-6 = sheet with 1-3 rings already cut out. Cutting the 4th ring uses up the sheet.
 * <ul>
 *   <li>Right-click (anything but the cutter) three times to flatten.</li>
 *   <li>Right-click the flat sheet with a Yoyo Cutter to cut one Raw Yoyo (4 per dough).</li>
 *   <li>Or right-click the uncut flat sheet with Dried Dates to fill it: it becomes {@link MakroudhDoughBlock}.</li>
 * </ul>
 */
public class YoyoDoughBlock extends Block {
    public static final int FLAT = 3;
    public static final int MAX_PROGRESS = 6;
    public static final IntegerProperty PROGRESS = IntegerProperty.create("progress", 0, MAX_PROGRESS);

    private static final VoxelShape[] SHAPES = {
            Shapes.or(Block.box(5, 0, 5, 11, 4, 11), Block.box(6, 4, 6, 10, 5, 10)),
            Block.box(3, 0, 3, 13, 3, 13),
            Block.box(1, 0, 1, 15, 2, 15),
            Block.box(0, 0, 0, 16, 1, 16)
    };

    public YoyoDoughBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PROGRESS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PROGRESS);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[Math.min(state.getValue(PROGRESS), FLAT)];
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        int progress = state.getValue(PROGRESS);
        ItemStack held = player.getItemInHand(hand);
        boolean holdingCutter = held.is(ModItems.YOYO_CUTTER.get());

        // Dried dates on the untouched flat sheet turn it into Makroudh dough instead of Yoyo
        if (held.is(ModTags.DRIED_DATES)) {
            if (!level.isClientSide) {
                if (progress < FLAT) {
                    player.displayClientMessage(Component.translatable(
                            "message.tunisiandelight.yoyo_dough_not_flat", progress, FLAT), true);
                } else if (progress > FLAT) {
                    player.displayClientMessage(Component.translatable(
                            "message.tunisiandelight.yoyo_dough_already_cut"), true);
                } else {
                    level.setBlock(pos, ModBlocks.MAKROUDH_DOUGH.get().defaultBlockState()
                            .setValue(MakroudhDoughBlock.FACING, player.getDirection()), Block.UPDATE_ALL);
                    level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.1F);
                    spawnDoughParticles(level, pos, 4);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (progress < FLAT) {
            if (holdingCutter) {
                if (!level.isClientSide) {
                    player.displayClientMessage(Component.translatable(
                            "message.tunisiandelight.yoyo_dough_not_flat", progress, FLAT), true);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // Flatten the dough one step
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(PROGRESS, progress + 1), Block.UPDATE_ALL);
                level.playSound(null, pos, SoundEvents.HONEY_BLOCK_STEP, SoundSource.BLOCKS, 1.0F, 0.8F + progress * 0.1F);
                spawnDoughParticles(level, pos, 6);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!holdingCutter) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.yoyo_dough_needs_cutter"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Cut one ring out of the flat sheet
        if (!level.isClientSide) {
            ItemStack rawYoyo = new ItemStack(ModItems.RAW_YOYO.get());
            if (!player.getInventory().add(rawYoyo)) {
                player.drop(rawYoyo, false);
            }
            if (progress >= MAX_PROGRESS) {
                level.removeBlock(pos, false);
            } else {
                level.setBlock(pos, state.setValue(PROGRESS, progress + 1), Block.UPDATE_ALL);
            }
            level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 1.3F);
            spawnDoughParticles(level, pos, 4);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void spawnDoughParticles(Level level, BlockPos pos, int count) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
                    new ItemParticleOption(ParticleTypes.ITEM,
                            new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.WHEAT_DOUGH.get())),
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
        return new ItemStack(vectorwing.farmersdelight.common.registry.ModItems.WHEAT_DOUGH.get());
    }
}
