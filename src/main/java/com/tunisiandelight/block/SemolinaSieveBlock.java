package com.tunisiandelight.block;

import com.tunisiandelight.blockentity.SemolinaSieveBlockEntity;
import com.tunisiandelight.registry.ModBlockEntities;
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
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Semolina Sieve / Ghorbel (غربال): shallow wooden hoop sieve with woven mesh.
 * <ul>
 *   <li>Right-click with Wheat, Semolina, or Wheat Dough to load it in.</li>
 *   <li>Right-click with a Water Bottle or Water Bucket to wet semolina for rolling couscous.</li>
 *   <li>Hold right-click with an empty hand to swirl/shake and accelerate sifting or rolling.</li>
 *   <li>Right-click with an empty hand when done to collect the result.</li>
 *   <li>Sneak + right-click with an empty hand to take ingredients out, or toggle Fine/Coarse mesh when empty.</li>
 * </ul>
 */
public class SemolinaSieveBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty FINE_MESH = BooleanProperty.create("fine_mesh");

    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 2.0D, 14.0D, 5.0D, 14.0D);

    public SemolinaSieveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FINE_MESH, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FINE_MESH);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // Rendered via SemolinaSieveRenderer so the whole hoop + mesh + grain orbits smoothly
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SemolinaSieveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.SEMOLINA_SIEVE.get(),
                level.isClientSide ? SemolinaSieveBlockEntity::clientTick : SemolinaSieveBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof SemolinaSieveBlockEntity sieve)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Add water via Water Bucket or Water Bottle
        if (held.is(Items.WATER_BUCKET)) {
            if (!level.isClientSide) {
                if (sieve.addWater(1000)) {
                    if (!player.getAbilities().instabuild) {
                        player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                    }
                    level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7F, 1.15F);
                } else {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_water_full"), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (held.is(Items.POTION) && PotionUtils.getPotion(held) == Potions.WATER) {
            if (!level.isClientSide) {
                if (sieve.addWater(250)) {
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                        ItemStack emptyBottle = new ItemStack(Items.GLASS_BOTTLE);
                        if (held.isEmpty()) {
                            player.setItemInHand(hand, emptyBottle);
                        } else if (!player.getInventory().add(emptyBottle)) {
                            player.drop(emptyBottle, false);
                        }
                    }
                    level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 1.1F);
                } else {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_water_full"), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Insert a valid ingredient
        if (SemolinaSieveBlockEntity.isIngredient(held)) {
            if (!level.isClientSide) {
                if (sieve.addIngredient(player, held)) {
                    level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.55F, 1.35F);
                } else if (!sieve.getOutput().isEmpty()) {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_take_output"), true);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!held.isEmpty() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        // 3. Empty hand interactions
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                // Take input back out, or toggle Fine/Coarse mesh when empty
                if (sieve.takeInput(player)) {
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.2F);
                } else if (sieve.getOutput().isEmpty()) {
                    boolean nextFine = !state.getValue(FINE_MESH);
                    level.setBlock(pos, state.setValue(FINE_MESH, nextFine), Block.UPDATE_ALL);
                    level.playSound(null, pos,
                            nextFine ? SoundEvents.WOODEN_BUTTON_CLICK_ON : SoundEvents.WOODEN_BUTTON_CLICK_OFF,
                            SoundSource.BLOCKS, 0.65F, nextFine ? 1.35F : 0.95F);
                    player.displayClientMessage(Component.translatable(
                            nextFine ? "message.tunisiandelight.sieve_mesh_fine"
                                     : "message.tunisiandelight.sieve_mesh_coarse"), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_take_output"), true);
                }
            } else if (sieve.takeOutput(player)) {
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.45F, 1.05F);
            } else if (sieve.hasActiveRecipe()) {
                // Hold or tap right-click to swirl/rub!
                sieve.pulseManualShake();
            } else if (sieve.needsWaterHint()) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_needs_water"), true);
            } else if (sieve.needsMoreInputHint()) {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_needs_two_semolina"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.tunisiandelight.sieve_empty"), true);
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
        if (level.getBlockEntity(pos) instanceof SemolinaSieveBlockEntity sieve) {
            return sieve.getComparatorSignal();
        }
        return 0;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof SemolinaSieveBlockEntity sieve) {
            sieve.dropContents(level, pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
