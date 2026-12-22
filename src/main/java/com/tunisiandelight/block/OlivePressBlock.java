package com.tunisiandelight.block;

import com.tunisiandelight.blockentity.OlivePressBlockEntity;
import com.tunisiandelight.registry.ModBlockEntities;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Olive Press / Ma'sra (معصرة زيتون): wooden screw press over a stone basin, with a glass jar
 * catching the oil under the spout.
 * <ul>
 *   <li>Right-click with olives to fill the basin (up to 8; one pressing takes 4).</li>
 *   <li>Right-click (or hold) with an empty hand to turn the handle: three turns press a batch.
 *       Olives fed in by a hopper are pressed by themselves (20 seconds a batch).</li>
 *   <li>Right-click with a Glass Bottle to collect a bottle of Olive Oil from the jar.</li>
 *   <li>Sneak + right-click with an empty hand to take out the pomace, then the olives.</li>
 * </ul>
 */
public class OlivePressBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    // Model faces north: jar at the front (z 0-4), basin behind it, posts and beam over the basin
    private static final VoxelShape[] SHAPES = new VoxelShape[4];

    static {
        VoxelShape north = Shapes.or(
                Block.box(2, 0, 4, 14, 7, 16),       // sandstone basin
                Block.box(5, 0, 0, 11, 5, 4),        // glass jar
                Block.box(7, 6, 1, 9, 7, 4),         // spout
                Block.box(0, 0, 8, 2, 16, 12),       // west post
                Block.box(14, 0, 8, 16, 16, 12),     // east post
                Block.box(0, 13, 8, 16, 16, 12),     // crossbeam
                Block.box(3, 7, 7, 13, 13, 13));     // plate, screw and handle
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            SHAPES[dir.get2DDataValue()] = rotate(north, dir);
        }
    }

    private static VoxelShape rotate(VoxelShape shape, Direction to) {
        VoxelShape[] buffer = {shape, Shapes.empty()};
        int times = (to.get2DDataValue() - Direction.NORTH.get2DDataValue() + 4) % 4;
        for (int i = 0; i < times; i++) {
            buffer[0].forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                    buffer[1] = Shapes.or(buffer[1], Shapes.box(1 - z2, y1, x1, 1 - z1, y2, x2)));
            buffer[0] = buffer[1];
            buffer[1] = Shapes.empty();
        }
        return buffer[0];
    }

    public OlivePressBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // Frame, basin and jar are a baked model; plate, screw, olives and oil come from OlivePressRenderer
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OlivePressBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.OLIVE_PRESS.get(),
                level.isClientSide ? OlivePressBlockEntity::clientTick : OlivePressBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof OlivePressBlockEntity press)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Collect oil with a glass bottle
        if (held.is(Items.GLASS_BOTTLE)) {
            if (!level.isClientSide) {
                if (press.fillBottle()) {
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    ItemStack oil = new ItemStack(ModItems.OLIVE_OIL.get());
                    if (held.isEmpty()) {
                        player.setItemInHand(hand, oil);
                    } else if (!player.getInventory().add(oil)) {
                        player.drop(oil, false);
                    }
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 0.9F);
                } else {
                    player.displayClientMessage(Component.translatable(press.isDripping()
                            ? "message.tunisiandelight.press_still_dripping"
                            : "message.tunisiandelight.press_no_oil"), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Fill the basin with olives
        if (OlivePressBlockEntity.isOlive(held)) {
            if (!level.isClientSide) {
                if (press.addOlives(player, held) > 0) {
                    level.playSound(null, pos, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 0.7F, 0.9F);
                } else {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.press_basin_full"), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!held.isEmpty() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        // 3. Empty hand
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                if (press.takePomace(player) || press.takeOlives(player)) {
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.1F);
                }
            } else if (press.takeBottledOil(player)) {
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.45F, 1.0F);
            } else if (press.canPress()) {
                press.turnHandle(); // hold right-click to keep turning
            } else if (press.isDripping()) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.press_still_dripping"), true);
            } else if (press.isOilFull()) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.press_oil_full"), true);
            } else if (press.isPomaceFull()) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.press_pomace_full"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.press_needs_olives",
                        press.getOlives().getCount(), OlivePressBlockEntity.OLIVES_PER_PRESSING), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof OlivePressBlockEntity press) {
            return press.getComparatorSignal();
        }
        return 0;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof OlivePressBlockEntity press) {
            press.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
