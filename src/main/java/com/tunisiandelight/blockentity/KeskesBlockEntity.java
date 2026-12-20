package com.tunisiandelight.blockentity;

import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.tag.ModTags;

public class KeskesBlockEntity extends BlockEntity {
    public static final int MAX_WATER = 4;
    public static final int INGREDIENT_SLOTS = 4;
    public static final int MAX_GRAIN_PORTIONS = 2;
    public static final int STEAM_TIME_TICKS = 500; // 25 seconds (shorter with wooden spoon fluff!)

    // Lower Makfoul chamber state (water & simmering stew flavor)
    private int waterLevel = 0;
    private final NonNullList<ItemStack> ingredients = NonNullList.withSize(INGREDIENT_SLOTS, ItemStack.EMPTY);

    // Upper Keskes steamer state (couscous grain & lid)
    private int rawGrainCount = 0;
    private int steamProgress = 0;
    private boolean lidClosed = false;
    private boolean fluffed = false;

    private int readyServings = 0;
    private Item readyOutputItem = ModItems.VEGETABLE_COUSCOUS.get();

    // Client-side smooth animation state
    private float lidOpenAnim = 1.0F;
    private float fluffBounceAnim = 0.0F;

    public KeskesBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.KESKES.get(), pos, state);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, KeskesBlockEntity keskes) {
        float targetLid = keskes.lidClosed ? 0.0F : 1.0F;
        keskes.lidOpenAnim += (targetLid - keskes.lidOpenAnim) * 0.25F;
        if (keskes.fluffBounceAnim > 0.01F) {
            keskes.fluffBounceAnim *= 0.82F;
        } else {
            keskes.fluffBounceAnim = 0.0F;
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, KeskesBlockEntity keskes) {
        if (keskes.rawGrainCount <= 0 || keskes.readyServings > 0) {
            return;
        }
        if (!keskes.lidClosed || !keskes.isReceivingSteam()) {
            return;
        }

        keskes.steamProgress++;

        if (keskes.steamProgress >= STEAM_TIME_TICKS) {
            keskes.readyOutputItem = keskes.resolveCouscousOutput();
            keskes.consumeSteamBatch();
            keskes.readyServings = keskes.rawGrainCount * 2; // 2 bowls per raw_couscous (up to 4)
            keskes.rawGrainCount = 0;
            keskes.steamProgress = 0;
            keskes.fluffed = false;

            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.35F, 1.6F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.CLOUD,
                        pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                        10, 0.2D, 0.1D, 0.2D, 0.04D);
            }
            keskes.sync();
        } else if (keskes.steamProgress % 20 == 0) {
            keskes.sync();
        }
    }

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Collect finished couscous using a Bowl
        if (readyServings > 0 && held.is(Items.BOWL)) {
            if (!level.isClientSide) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                ItemStack bowl = new ItemStack(readyOutputItem);
                if (!player.getInventory().add(bowl)) {
                    player.drop(bowl, false);
                }
                readyServings--;
                lidClosed = false;
                level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_GENERIC, SoundSource.BLOCKS, 0.7F, 1.3F);
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 2. Pour a Water Bucket into the lower pot -> fills to full (4 steam portions)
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

        // 3. Pour a Water Bottle (+1 portion)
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

        // 4. Fluff steaming couscous with Wooden Spoon for a satisfying speed boost!
        if (held.is(ModItems.WOODEN_SPOON.get()) && rawGrainCount > 0 && !fluffed) {
            if (lidClosed) {
                if (!level.isClientSide) {
                    lidClosed = false;
                    level.playSound(null, worldPosition, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS, 0.7F, 1.4F);
                    sync();
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            fluffBounceAnim = 1.0F;
            if (!level.isClientSide) {
                fluffed = true;
                steamProgress = Math.min(STEAM_TIME_TICKS - 20, steamProgress + (int) (STEAM_TIME_TICKS * 0.30F));
                level.playSound(null, worldPosition, SoundEvents.SAND_STEP, SoundSource.BLOCKS, 0.85F, 1.35F);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.RAW_COUSCOUS.get())),
                            worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D, worldPosition.getZ() + 0.5D,
                            12, 0.2D, 0.15D, 0.2D, 0.06D);
                }
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 5. Add Raw Couscous into the upper steamer basket
        if (held.is(ModItems.RAW_COUSCOUS.get()) && readyServings == 0 && rawGrainCount < MAX_GRAIN_PORTIONS) {
            if (!level.isClientSide) {
                rawGrainCount++;
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                level.playSound(null, worldPosition, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 6. Add optional stew ingredient (mutton, chicken, fish, veggies) to flavor the couscous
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

        // 7. Empty hand + crouch: retrieve last stew ingredient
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

        // 8. Empty hand: toggle lid open/closed (and hint if water/heat is missing)
        if (held.isEmpty()) {
            if (!level.isClientSide) {
                lidClosed = !lidClosed;
                level.playSound(null, worldPosition, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS,
                        0.65F, lidClosed ? 1.1F : 1.45F);
                if (lidClosed && rawGrainCount > 0 && !isReceivingSteam()) {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.keskes_needs_steam"), true);
                } else if (!lidClosed && isReceivingSteam()) {
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.CLOUD,
                                worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D, worldPosition.getZ() + 0.5D,
                                8, 0.18D, 0.08D, 0.18D, 0.04D);
                    }
                }
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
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

    public boolean isReceivingSteam() {
        return isBoiling();
    }

    public boolean isSteaming() {
        return rawGrainCount > 0 && readyServings == 0 && lidClosed && isReceivingSteam();
    }

    public boolean hasServingsReady() {
        return readyServings > 0;
    }

    public int getWaterLevel() {
        return waterLevel;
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

    public int getRawGrainCount() {
        return rawGrainCount;
    }

    public int getReadyServings() {
        return readyServings;
    }

    public float getProgressRatio() {
        return Math.min(1.0F, (float) steamProgress / (float) STEAM_TIME_TICKS);
    }

    public boolean isLidClosed() {
        return lidClosed;
    }

    public float getLidOpenAnim() {
        return lidOpenAnim;
    }

    public float getFluffBounceAnim() {
        return fluffBounceAnim;
    }

    /**
     * Determines which couscous variant the simmering stew in the lower chamber produces.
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

    private void consumeSteamBatch() {
        if (waterLevel > 0) {
            waterLevel--;
        }
        ingredients.clear();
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

    public int getComparatorSignal() {
        if (readyServings > 0) {
            return (int) Math.ceil((readyServings / 4.0F) * 15.0F);
        }
        if (rawGrainCount > 0) {
            return 4;
        }
        return waterLevel > 0 ? Math.min(3, waterLevel) : 0;
    }

    public void dropContents(Level level, BlockPos pos) {
        if (rawGrainCount > 0) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                    new ItemStack(ModItems.RAW_COUSCOUS.get(), rawGrainCount));
        }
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
        tag.putInt("RawGrain", rawGrainCount);
        tag.putInt("SteamProgress", steamProgress);
        tag.putBoolean("LidClosed", lidClosed);
        tag.putBoolean("Fluffed", fluffed);
        tag.putInt("ReadyServings", readyServings);
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(readyOutputItem);
        if (key != null) {
            tag.putString("ReadyOutput", key.toString());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        waterLevel = tag.getInt("WaterLevel");
        ingredients.clear();
        ContainerHelper.loadAllItems(tag, ingredients);
        rawGrainCount = tag.getInt("RawGrain");
        steamProgress = tag.getInt("SteamProgress");
        lidClosed = tag.getBoolean("LidClosed");
        fluffed = tag.getBoolean("Fluffed");
        readyServings = tag.getInt("ReadyServings");
        if (tag.contains("ReadyOutput")) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(tag.getString("ReadyOutput")));
            if (item != null) {
                readyOutputItem = item;
            }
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
