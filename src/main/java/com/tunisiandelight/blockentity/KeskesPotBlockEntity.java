package com.tunisiandelight.blockentity;

import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.tag.ModTags;

public class KeskesPotBlockEntity extends BlockEntity {
    public static final int MAX_WATER = 4;
    public static final int INGREDIENT_SLOTS = 4;

    private int waterLevel = 0;
    private final NonNullList<ItemStack> ingredients = NonNullList.withSize(INGREDIENT_SLOTS, ItemStack.EMPTY);

    public KeskesPotBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.KESKES_POT.get(), pos, state);
    }

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Pour a Water Bucket into the pot -> fills to full (4 steam portions)
        if (held.is(Items.WATER_BUCKET) && waterLevel < MAX_WATER) {
            if (!level.isClientSide) {
                waterLevel = MAX_WATER;
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }
                level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.SPLASH,
                            worldPosition.getX() + 0.5D, worldPosition.getY() + 0.85D, worldPosition.getZ() + 0.5D,
                            8, 0.2D, 0.05D, 0.2D, 0.05D);
                }
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Pour a Water Bottle (+1 portion)
        if (held.is(Items.POTION) && PotionUtils.getPotion(held) == Potions.WATER && waterLevel < MAX_WATER) {
            if (!level.isClientSide) {
                waterLevel = Math.min(MAX_WATER, waterLevel + 1);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                    ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                    if (!player.getInventory().add(bottle)) {
                        player.drop(bottle, false);
                    }
                }
                level.playSound(null, worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.9F, 1.0F);
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 3. Add optional stew ingredient (mutton, chicken, fish, veggies) to flavor the couscous
        if (!held.isEmpty() && isStewIngredient(held)) {
            int empty = findEmptyIngredientSlot();
            if (empty != -1) {
                if (!level.isClientSide) {
                    ItemStack single = held.copy();
                    single.setCount(1);
                    ingredients.set(empty, single);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.45F, 1.2F);
                    sync();
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // 4. Empty hand + crouch: retrieve last ingredient
        if (held.isEmpty() && player.isShiftKeyDown()) {
            for (int i = INGREDIENT_SLOTS - 1; i >= 0; i--) {
                if (!ingredients.get(i).isEmpty()) {
                    if (!level.isClientSide) {
                        ItemStack stack = ingredients.get(i).copy();
                        if (!player.getInventory().add(stack)) {
                            player.drop(stack, false);
                        }
                        ingredients.set(i, ItemStack.EMPTY);
                        level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
                        sync();
                    }
                    return InteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }

        return InteractionResult.PASS;
    }

    public boolean isHeated() {
        if (level == null) {
            return false;
        }
        BlockState below = level.getBlockState(worldPosition.below());
        return below.is(ModTags.HEAT_SOURCES);
    }

    public boolean isBoiling() {
        return waterLevel > 0 && isHeated();
    }

    public int getWaterLevel() {
        return waterLevel;
    }

    public float getLiquidHeight() {
        return 0.16F + (waterLevel / (float) MAX_WATER) * 0.58F;
    }

    public boolean hasIngredients() {
        for (ItemStack stack : ingredients) {
            if (!stack.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public NonNullList<ItemStack> getIngredients() {
        return ingredients;
    }

    /**
     * Determines which couscous variant the simmering stew below produces.
     */
    public Item resolveCouscousOutput() {
        for (ItemStack stack : ingredients) {
            if (stack.is(Items.MUTTON) || stack.is(Items.COOKED_MUTTON)) {
                return ModItems.LAMB_COUSCOUS.get();
            }
        }
        for (ItemStack stack : ingredients) {
            if (stack.is(Items.CHICKEN) || stack.is(Items.COOKED_CHICKEN)) {
                return ModItems.CHICKEN_COUSCOUS.get();
            }
        }
        for (ItemStack stack : ingredients) {
            if (stack.is(ItemTags.FISHES)) {
                return ModItems.FISH_COUSCOUS.get();
            }
        }
        return ModItems.VEGETABLE_COUSCOUS.get();
    }

    /**
     * Consumes 1 water portion (and stew ingredients if present) when a Keskes batch finishes.
     */
    public void consumeSteamBatch() {
        if (waterLevel > 0) {
            waterLevel--;
        }
        ingredients.clear();
        sync();
    }

    private int findEmptyIngredientSlot() {
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            if (ingredients.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public static boolean isStewIngredient(ItemStack stack) {
        return stack.is(Items.MUTTON) || stack.is(Items.COOKED_MUTTON)
                || stack.is(Items.CHICKEN) || stack.is(Items.COOKED_CHICKEN)
                || stack.is(ItemTags.FISHES)
                || stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BEETROOT)
                || stack.is(vectorwing.farmersdelight.common.registry.ModItems.TOMATO.get())
                || stack.is(vectorwing.farmersdelight.common.registry.ModItems.ONION.get())
                || stack.is(vectorwing.farmersdelight.common.registry.ModItems.CABBAGE.get());
    }

    public void dropContents(Level level, BlockPos pos) {
        Containers.dropContents(level, pos, ingredients);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("WaterLevel", waterLevel);
        ContainerHelper.saveAllItems(tag, ingredients);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        waterLevel = tag.getInt("WaterLevel");
        ingredients.clear();
        ContainerHelper.loadAllItems(tag, ingredients);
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
