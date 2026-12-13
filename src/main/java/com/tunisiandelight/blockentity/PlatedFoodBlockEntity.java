package com.tunisiandelight.blockentity;

import com.tunisiandelight.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class PlatedFoodBlockEntity extends BlockEntity {
    private ItemStack foodItem = ItemStack.EMPTY;

    public PlatedFoodBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLATED_FOOD.get(), pos, state);
    }

    public ItemStack getFoodItem() {
        return foodItem;
    }

    public void setFoodItem(ItemStack stack) {
        this.foodItem = stack.copy();
        this.foodItem.setCount(1);
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null || foodItem.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS;
        }

        // Shift + Right-click: pick the plated food item back up
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                ItemStack picked = foodItem.copy();
                foodItem = ItemStack.EMPTY;
                if (!player.getInventory().add(picked)) {
                    player.drop(picked, false);
                }
                level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.1F);
                level.removeBlock(worldPosition, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // Regular Right-click: eat directly off the plate!
        FoodProperties food = foodItem.getFoodProperties(player);
        if (food != null && player.canEat(food.canAlwaysEat())) {
            if (!level.isClientSide) {
                ItemStack eaten = foodItem.copy();
                foodItem = ItemStack.EMPTY;
                player.getFoodData().eat(food.getNutrition(), food.getSaturationModifier());

                // Return bowl if this plated dish uses a bowl remainder
                if (!player.getAbilities().instabuild && eaten.getCraftingRemainingItem().is(Items.BOWL)) {
                    ItemStack bowl = new ItemStack(Items.BOWL);
                    if (!player.getInventory().add(bowl)) {
                        player.drop(bowl, false);
                    }
                }

                level.playSound(null, worldPosition, SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.8F, 1.0F);
                level.playSound(null, worldPosition, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.4F, 1.0F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            new ItemParticleOption(ParticleTypes.ITEM, eaten),
                            worldPosition.getX() + 0.5D, worldPosition.getY() + 0.3D, worldPosition.getZ() + 0.5D,
                            8, 0.16D, 0.08D, 0.16D, 0.04D);
                }
                level.removeBlock(worldPosition, false);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!foodItem.isEmpty()) {
            tag.put("FoodItem", foodItem.save(new CompoundTag()));
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("FoodItem")) {
            foodItem = ItemStack.of(tag.getCompound("FoodItem"));
        } else {
            foodItem = ItemStack.EMPTY;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
