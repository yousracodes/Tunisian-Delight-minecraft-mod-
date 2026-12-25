package com.tunisiandelight.blockentity;

import com.tunisiandelight.menu.KeskesMenu;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModTags;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.tag.ForgeTags;

/**
 * Keskes (couscoussier). The lower pot (Makfoul) holds six stew ingredients and a broth
 * of water, or tomato sauce once a bowl of sauce is stirred into the water. The upper
 * basket steams one portion of raw couscous, rice, raw Nwasser or raw Mhammes. The broth
 * and the ingredients decide the dish,
 * like the Farmer's Delight Cooking Pot. Everything can be done in the world or through
 * the screen (sneak + empty hand).
 */
public class KeskesBlockEntity extends BlockEntity implements MenuProvider {
    public static final int MAX_WATER = 4;
    public static final int INGREDIENT_SLOTS = 6;
    public static final int MAX_GRAIN_PORTIONS = 1;
    public static final int SERVINGS_PER_GRAIN = 1;
    /** Bowls in a full batch. */
    public static final int MAX_SERVINGS = MAX_GRAIN_PORTIONS * SERVINGS_PER_GRAIN;
    public static final int STEAM_TIME_TICKS = 500; // 25 seconds (shorter with wooden spoon fluff!)

    // Inventory layout
    public static final int BASKET_SLOT = 6;
    public static final int LIQUID_SLOT = 7;
    public static final int BOWL_SLOT = 8;
    public static final int OUTPUT_SLOT = 9;
    /** The finished meal waits here (like the Cooking Pot's meal display) until bowls take it. */
    public static final int MEAL_SLOT = 10;
    public static final int SLOT_COUNT = 11;

    // ContainerData layout shared with the menu/screen
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_WATER = 1;
    public static final int DATA_SAUCE = 2;
    public static final int DATA_STEAM = 3;
    public static final int DATA_SERVINGS = 4;
    public static final int DATA_LID = 5;
    public static final int DATA_COUNT = 6;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            if (slot <= BASKET_SLOT) {
                // A changed recipe starts steaming from the beginning, like the Cooking Pot.
                steamProgress = 0;
                fluffed = false;
            }
            sync();
        }

        @Override
        public int getSlotLimit(int slot) {
            if (slot < INGREDIENT_SLOTS || slot == LIQUID_SLOT) {
                return 1;
            }
            if (slot == BASKET_SLOT) {
                return MAX_GRAIN_PORTIONS;
            }
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot < INGREDIENT_SLOTS) {
                return servings() == 0 && isStewIngredient(stack);
            }
            return switch (slot) {
                case BASKET_SLOT -> servings() == 0 && isGrain(stack);
                case LIQUID_SLOT -> isLiquidInput(stack) || isEmptyLiquidContainer(stack);
                case BOWL_SLOT -> stack.is(Items.BOWL);
                default -> false;
            };
        }
    };

    // Lower Makfoul chamber: water portions, optionally turned into tomato sauce
    private int waterLevel = 0;
    private boolean sauce = false;

    // Upper basket state
    private int steamProgress = 0;
    private boolean lidClosed = false;
    private boolean fluffed = false;

    // Finished batch waiting to be served (the servings themselves sit in MEAL_SLOT).
    // What was steamed is kept so the mound and its ingredients stay visible until the last serving.
    private ItemStack readyGrain = ItemStack.EMPTY;
    private final NonNullList<ItemStack> readyIngredients = NonNullList.withSize(INGREDIENT_SLOTS, ItemStack.EMPTY);

    // Client-side smooth animation state
    private float lidOpenAnim = 1.0F;
    private float fluffBounceAnim = 0.0F;

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_PROGRESS -> steamProgress;
                case DATA_WATER -> waterLevel;
                case DATA_SAUCE -> sauce ? 1 : 0;
                case DATA_STEAM -> isReceivingSteam() ? 1 : 0;
                case DATA_SERVINGS -> servings();
                case DATA_LID -> lidClosed ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // Server-authoritative; the client copy is a SimpleContainerData.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public KeskesBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.KESKES.get(), pos, state);
    }

    // ---- Recipes ----

    /**
     * The dish the current contents would make, or a reason why nothing matches.
     * Exactly one of {@code output} and {@code problem} is non-null.
     */
    public record SteamResult(@Nullable Item output, @Nullable Component problem) {
        static SteamResult of(Item item) {
            return new SteamResult(item, null);
        }

        static SteamResult fail(String key, Object... args) {
            return new SteamResult(null, Component.translatable("tooltip.tunisiandelight.keskes." + key, args));
        }

        static SteamResult needsChickpea(Item dish) {
            return fail("needs_chickpea", dish.getDescription());
        }

        static SteamResult needsVegetables(Item dish, int count) {
            return fail("needs_vegetables", dish.getDescription(), count);
        }
    }

    /**
     * Which recipe the basket and the lower pot make. The broth decides the family:
     * tomato sauce (red) for the everyday couscous, Nwasser and Mhammes; plain water (white)
     * for the sweet Mesfouf and plain rice.
     */
    public SteamResult resolveOutput() {
        ItemStack grain = inventory.getStackInSlot(BASKET_SLOT);
        if (grain.isEmpty()) {
            return SteamResult.fail("no_grain");
        }
        if (grain.is(ModItems.RAW_COUSCOUS.get())) {
            return sauce ? resolveRedCouscous() : resolveWhiteCouscous();
        }
        if (grain.is(ModItems.RAW_NWASSER.get())) {
            return resolveNwasser();
        }
        if (grain.is(ModItems.RAW_MHAMMES.get())) {
            return resolveMhammes();
        }
        if (grain.is(ForgeTags.GRAIN_RICE)) {
            return resolveRiceOutput();
        }
        return SteamResult.fail("no_grain");
    }

    /** Red couscous over tomato sauce: protein + chickpea + different vegetables. */
    private SteamResult resolveRedCouscous() {
        if (anyIngredient(KeskesBlockEntity::isSweetTopping)) {
            return SteamResult.fail("dates_need_water");
        }
        int vegetables = countDistinctVegetables();
        boolean chickpea = anyIngredient(stack -> stack.is(ModTags.CHICKPEA));

        Item dish;
        int vegetablesNeeded = 2;
        boolean chickpeaNeeded = true;
        if (anyIngredient(KeskesBlockEntity::isRedMeat)) {
            dish = ModItems.LAMB_COUSCOUS.get();
        } else if (anyIngredient(KeskesBlockEntity::isChicken)) {
            dish = ModItems.CHICKEN_COUSCOUS.get();
        } else if (anyIngredient(KeskesBlockEntity::isFish)) {
            dish = ModItems.FISH_COUSCOUS.get();
            chickpeaNeeded = false;
        } else {
            dish = ModItems.VEGETABLE_COUSCOUS.get();
            vegetablesNeeded = 3;
        }
        if (chickpeaNeeded && !chickpea) {
            return SteamResult.needsChickpea(dish);
        }
        if (vegetables < vegetablesNeeded) {
            return SteamResult.needsVegetables(dish, vegetablesNeeded);
        }
        return SteamResult.of(dish);
    }

    /** White couscous over plain water: sweet Mesfouf. */
    private SteamResult resolveWhiteCouscous() {
        if (!hasIngredients()) {
            return SteamResult.fail("couscous_plain");
        }
        if (!anyIngredient(KeskesBlockEntity::isDriedDate)) {
            return SteamResult.fail("red_couscous_needs_sauce");
        }
        if (anyIngredient(stack -> !isSweetTopping(stack))) {
            return SteamResult.fail("mesfouf_only_sweet");
        }
        return SteamResult.of(ModItems.MESFOUF.get());
    }

    /** Square semolina pasta steamed over a red chicken sauce. */
    private SteamResult resolveNwasser() {
        Item dish = ModItems.CHICKEN_NWASSER.get();
        if (!sauce) {
            return SteamResult.fail("pasta_needs_sauce", dish.getDescription());
        }
        if (!anyIngredient(KeskesBlockEntity::isChicken)) {
            return SteamResult.fail("nwasser_needs_chicken");
        }
        if (!anyIngredient(stack -> stack.is(ModTags.CHICKPEA))) {
            return SteamResult.needsChickpea(dish);
        }
        return SteamResult.of(dish);
    }

    /** Big semolina pearls over a red sauce with chickpeas and a vegetable; meat optional. */
    private SteamResult resolveMhammes() {
        Item dish = ModItems.MHAMMES.get();
        if (!sauce) {
            return SteamResult.fail("pasta_needs_sauce", dish.getDescription());
        }
        if (!anyIngredient(stack -> stack.is(ModTags.CHICKPEA))) {
            return SteamResult.needsChickpea(dish);
        }
        if (countDistinctVegetables() < 1) {
            return SteamResult.needsVegetables(dish, 1);
        }
        return SteamResult.of(dish);
    }

    /**
     * Rice over plain water with an empty pot steams into plain Cooked Rice. Jerbi Rice takes
     * red meat or chicken with tomato (fresh, grilled, or the sauce broth).
     */
    private SteamResult resolveRiceOutput() {
        if (!hasIngredients()) {
            if (sauce) {
                return SteamResult.fail("plain_rice_needs_water");
            }
            return SteamResult.of(vectorwing.farmersdelight.common.registry.ModItems.COOKED_RICE.get());
        }
        boolean tomato = sauce || anyIngredient(KeskesBlockEntity::isTomato);
        if (anyIngredient(KeskesBlockEntity::isRedMeat)) {
            Item dish = ModItems.ROUZ_JERBI.get();
            return tomato ? SteamResult.of(dish) : SteamResult.fail("jerbi_rice_needs_tomato", dish.getDescription());
        }
        if (anyIngredient(KeskesBlockEntity::isChicken)) {
            Item dish = ModItems.ROUZ_JERBI_CHICKEN.get();
            return tomato ? SteamResult.of(dish) : SteamResult.fail("jerbi_rice_needs_tomato", dish.getDescription());
        }
        return SteamResult.fail("jerbi_rice_needs_meat");
    }

    private boolean anyIngredient(java.util.function.Predicate<ItemStack> test) {
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty() && test.test(stack)) {
                return true;
            }
        }
        return false;
    }

    /** Carrot + potato counts as 2; carrot + carrot as 1. Green, red and grilled peppers are one kind. */
    private int countDistinctVegetables() {
        java.util.Set<String> kinds = new java.util.HashSet<>();
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            String kind = vegetableKind(inventory.getStackInSlot(i));
            if (kind != null) {
                kinds.add(kind);
            }
        }
        return kinds.size();
    }

    @Nullable
    public static String vegetableKind(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.is(Items.CARROT)) return "carrot";
        if (stack.is(Items.POTATO)) return "potato";
        if (stack.is(Items.BEETROOT)) return "beetroot";
        if (stack.is(ForgeTags.VEGETABLES_ONION)) return "onion";
        if (isTomato(stack)) return "tomato";
        if (isGreens(stack)) return "cabbage";
        if (stack.is(vectorwing.farmersdelight.common.registry.ModItems.PUMPKIN_SLICE.get())) return "pumpkin";
        if (stack.is(ModTags.PEPPER) || stack.is(ModTags.GREEN_PEPPER) || stack.is(ModTags.RED_PEPPER)
                || stack.is(ModItems.GRILLED_PEPPER.get())) return "pepper";
        return null;
    }

    public static boolean isGrain(ItemStack stack) {
        return stack.is(ModItems.RAW_COUSCOUS.get()) || stack.is(ForgeTags.GRAIN_RICE)
                || stack.is(ModItems.RAW_NWASSER.get()) || stack.is(ModItems.RAW_MHAMMES.get());
    }

    public static boolean isRedMeat(ItemStack stack) {
        return stack.is(ForgeTags.RAW_MUTTON) || stack.is(ForgeTags.RAW_BEEF)
                || stack.is(Items.COOKED_MUTTON) || stack.is(Items.COOKED_BEEF)
                || stack.is(ForgeTags.COOKED_MUTTON) || stack.is(ForgeTags.COOKED_BEEF);
    }

    public static boolean isChicken(ItemStack stack) {
        return stack.is(ForgeTags.RAW_CHICKEN) || stack.is(Items.COOKED_CHICKEN)
                || stack.is(ForgeTags.COOKED_CHICKEN);
    }

    public static boolean isFish(ItemStack stack) {
        return stack.is(ItemTags.FISHES);
    }

    public static boolean isMeat(ItemStack stack) {
        return isRedMeat(stack) || isChicken(stack);
    }

    public static boolean isTomato(ItemStack stack) {
        return stack.is(ForgeTags.VEGETABLES_TOMATO) || stack.is(ModItems.GRILLED_TOMATO.get());
    }

    public static boolean isGreens(ItemStack stack) {
        return stack.is(ForgeTags.CROPS_CABBAGE) || stack.is(ForgeTags.SALAD_INGREDIENTS);
    }

    public static boolean isDriedDate(ItemStack stack) {
        return stack.is(ModTags.DRIED_DATES);
    }

    /** What may go into Mesfouf: dried dates and zgougou. */
    public static boolean isSweetTopping(ItemStack stack) {
        return isDriedDate(stack) || stack.is(ModTags.ZGOUGOU);
    }

    public static boolean isStewIngredient(ItemStack stack) {
        return isMeat(stack) || isFish(stack) || vegetableKind(stack) != null
                || isSweetTopping(stack)
                || stack.is(ModTags.CHICKPEA)
                || stack.is(ModTags.MLOUKHIA);
    }

    public static boolean isTomatoSauce(ItemStack stack) {
        return stack.is(vectorwing.farmersdelight.common.registry.ModItems.TOMATO_SAUCE.get());
    }

    public static boolean isWaterBottle(ItemStack stack) {
        return stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER;
    }

    public static boolean isLiquidInput(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || isWaterBottle(stack) || isTomatoSauce(stack);
    }

    private static boolean isEmptyLiquidContainer(ItemStack stack) {
        return stack.is(Items.BUCKET) || stack.is(Items.GLASS_BOTTLE) || stack.is(Items.BOWL);
    }

    // ---- Ticking ----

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
        keskes.pourLiquidSlot();
        keskes.serveIntoBowlSlot();

        ItemStack grain = keskes.inventory.getStackInSlot(BASKET_SLOT);
        if (grain.isEmpty() || keskes.servings() > 0) {
            return;
        }
        if (!keskes.lidClosed || !keskes.isReceivingSteam()) {
            return;
        }
        SteamResult result = keskes.resolveOutput();
        if (result.output() == null) {
            return; // paused: the screen explains what is missing
        }

        keskes.steamProgress++;

        if (keskes.steamProgress >= STEAM_TIME_TICKS) {
            keskes.finishBatch(result.output(), grain);
            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.35F, 1.6F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.CLOUD,
                        pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                        10, 0.2D, 0.1D, 0.2D, 0.04D);
            }
        } else if (keskes.steamProgress % 20 == 0) {
            keskes.sync();
        }
    }

    private void finishBatch(Item output, ItemStack grain) {
        int servings = grain.getCount() * SERVINGS_PER_GRAIN;
        readyGrain = grain.copyWithCount(1);
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            readyIngredients.set(i, inventory.getStackInSlot(i).copy());
        }
        for (int i = 0; i <= BASKET_SLOT; i++) {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        if (waterLevel > 0) {
            waterLevel--;
        }
        sauce = false; // the rice/couscous soaks up the sauce
        inventory.setStackInSlot(MEAL_SLOT, new ItemStack(output, servings));
        steamProgress = 0;
        fluffed = false;
        sync();
    }

    /** Empties whatever sits in the screen's liquid slot into the lower pot, leaving the container. */
    private void pourLiquidSlot() {
        ItemStack stack = inventory.getStackInSlot(LIQUID_SLOT);
        if (stack.isEmpty() || level == null) {
            return;
        }
        if (stack.is(Items.WATER_BUCKET) && waterLevel < MAX_WATER) {
            waterLevel = MAX_WATER;
            inventory.setStackInSlot(LIQUID_SLOT, new ItemStack(Items.BUCKET));
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        } else if (isWaterBottle(stack) && waterLevel < MAX_WATER) {
            waterLevel++;
            inventory.setStackInSlot(LIQUID_SLOT, new ItemStack(Items.GLASS_BOTTLE));
            level.playSound(null, worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.9F, 1.0F);
        } else if (isTomatoSauce(stack) && waterLevel > 0 && !sauce && servings() == 0) {
            sauce = true;
            inventory.setStackInSlot(LIQUID_SLOT, new ItemStack(Items.BOWL));
            level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6F, 0.9F);
        }
    }

    /** Fills bowls placed in the screen's bowl slot, one serving every few ticks. */
    private void serveIntoBowlSlot() {
        if (servings() <= 0 || level == null || level.getGameTime() % 4 != 0) {
            return;
        }
        ItemStack bowls = inventory.getStackInSlot(BOWL_SLOT);
        ItemStack out = inventory.getStackInSlot(OUTPUT_SLOT);
        if (bowls.isEmpty()) {
            return;
        }
        boolean fits = out.isEmpty()
                || (out.is(getReadyOutputItem()) && out.getCount() < out.getMaxStackSize());
        if (!fits) {
            return;
        }
        bowls.shrink(1);
        inventory.setStackInSlot(BOWL_SLOT, bowls);
        if (out.isEmpty()) {
            inventory.setStackInSlot(OUTPUT_SLOT, new ItemStack(getReadyOutputItem()));
        } else {
            out.grow(1);
            inventory.setStackInSlot(OUTPUT_SLOT, out);
        }
        takeServing();
    }

    private void takeServing() {
        ItemStack meal = inventory.getStackInSlot(MEAL_SLOT).copy();
        meal.shrink(1);
        inventory.setStackInSlot(MEAL_SLOT, meal.isEmpty() ? ItemStack.EMPTY : meal);
        if (meal.isEmpty()) {
            readyGrain = ItemStack.EMPTY;
            readyIngredients.clear();
        }
        lidClosed = false;
        sync();
    }

    // ---- Interaction in the world ----

    public InteractionResult handleInteraction(Player player, InteractionHand hand) {
        if (level == null) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);

        // 1. Collect a finished serving using a Bowl
        if (servings() > 0 && held.is(Items.BOWL)) {
            if (!level.isClientSide) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                giveOrDrop(player, new ItemStack(getReadyOutputItem()));
                level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_GENERIC, SoundSource.BLOCKS, 0.7F, 1.3F);
                takeServing();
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
        if (isWaterBottle(held) && waterLevel < MAX_WATER) {
            if (!level.isClientSide) {
                waterLevel = Math.min(MAX_WATER, waterLevel + 1);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                    giveOrDrop(player, new ItemStack(Items.GLASS_BOTTLE));
                }
                level.playSound(null, worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.9F, 1.0F);
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 4. Stir Tomato Sauce into the water -> the broth becomes a red sauce
        if (isTomatoSauce(held) && !sauce && servings() == 0) {
            if (!level.isClientSide) {
                if (waterLevel <= 0) {
                    player.displayClientMessage(Component.translatable("message.tunisiandelight.keskes_sauce_needs_water"), true);
                } else {
                    sauce = true;
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                        giveOrDrop(player, new ItemStack(Items.BOWL));
                    }
                    level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.6F, 0.9F);
                    sync();
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 5. Fluff steaming grain with Wooden Spoon for a satisfying speed boost!
        ItemStack basket = inventory.getStackInSlot(BASKET_SLOT);
        if (held.is(ModItems.WOODEN_SPOON.get()) && !basket.isEmpty() && !fluffed) {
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
                            new ItemParticleOption(ParticleTypes.ITEM, basket.copyWithCount(1)),
                            worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D, worldPosition.getZ() + 0.5D,
                            12, 0.2D, 0.15D, 0.2D, 0.06D);
                }
                sync();
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 6. Add Raw Couscous or Rice into the upper steamer basket
        if (isGrain(held) && servings() == 0) {
            boolean fits = basket.isEmpty()
                    || (ItemStack.isSameItemSameTags(basket, held) && basket.getCount() < MAX_GRAIN_PORTIONS);
            if (fits) {
                if (!level.isClientSide) {
                    if (basket.isEmpty()) {
                        inventory.setStackInSlot(BASKET_SLOT, held.copyWithCount(1));
                    } else {
                        inventory.setStackInSlot(BASKET_SLOT, basket.copyWithCount(basket.getCount() + 1));
                    }
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, worldPosition, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // 7. Add a stew ingredient (meat, fish, vegetables) to the lower pot
        if (!held.isEmpty() && servings() == 0 && isStewIngredient(held)) {
            int empty = findEmptyIngredientSlot();
            if (empty != -1) {
                if (!level.isClientSide) {
                    inventory.setStackInSlot(empty, held.copyWithCount(1));
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    level.playSound(null, worldPosition, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.45F, 1.2F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }

        // 8. Empty hand + crouch: open the Keskes screen
        if (held.isEmpty() && player.isShiftKeyDown()) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer, this, worldPosition);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        // 9. Empty hand: toggle lid open/closed (and hint if water/heat is missing)
        if (held.isEmpty()) {
            if (!level.isClientSide) {
                toggleLid(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        return InteractionResult.PASS;
    }

    /** Opens or closes the lid; used by the empty-hand click and the screen's lid button. */
    public void toggleLid(@Nullable Player player) {
        if (level == null) {
            return;
        }
        lidClosed = !lidClosed;
        level.playSound(null, worldPosition, SoundEvents.LANTERN_PLACE, SoundSource.BLOCKS,
                0.65F, lidClosed ? 1.1F : 1.45F);
        if (player != null && lidClosed && !inventory.getStackInSlot(BASKET_SLOT).isEmpty() && !isReceivingSteam()) {
            player.displayClientMessage(Component.translatable("message.tunisiandelight.keskes_needs_steam"), true);
        } else if (!lidClosed && isReceivingSteam() && level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    worldPosition.getX() + 0.5D, worldPosition.getY() + 0.95D, worldPosition.getZ() + 0.5D,
                    8, 0.18D, 0.08D, 0.18D, 0.04D);
        }
        sync();
    }

    private static void giveOrDrop(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    // ---- State ----

    public boolean isHeated() {
        if (level == null) {
            return false;
        }
        BlockState below = level.getBlockState(worldPosition.below());
        return below.is(vectorwing.farmersdelight.common.tag.ModTags.HEAT_SOURCES);
    }

    public boolean isBoiling() {
        return waterLevel > 0 && isHeated();
    }

    public boolean isReceivingSteam() {
        return isBoiling();
    }

    public boolean isSteaming() {
        return !inventory.getStackInSlot(BASKET_SLOT).isEmpty() && servings() == 0 && lidClosed && isReceivingSteam();
    }

    public boolean hasServingsReady() {
        return servings() > 0;
    }

    public int getWaterLevel() {
        return waterLevel;
    }

    public boolean hasSauce() {
        return sauce;
    }

    public boolean hasIngredients() {
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public ItemStack getIngredient(int slot) {
        return inventory.getStackInSlot(slot);
    }

    public boolean hasShownIngredients() {
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            if (!getShownIngredient(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Ingredient drawn in the basket: the one in the pot, or the one cooked into the waiting meal. */
    public ItemStack getShownIngredient(int slot) {
        return servings() > 0 ? readyIngredients.get(slot) : inventory.getStackInSlot(slot);
    }

    /** The grain shown in the basket: what is steaming now, or what was steamed while servings remain. */
    public ItemStack getShownGrain() {
        ItemStack basket = inventory.getStackInSlot(BASKET_SLOT);
        return basket.isEmpty() ? readyGrain : basket;
    }

    public int getRawGrainCount() {
        return inventory.getStackInSlot(BASKET_SLOT).getCount();
    }

    private int servings() {
        return inventory.getStackInSlot(MEAL_SLOT).getCount();
    }

    public int getReadyServings() {
        return servings();
    }

    public Item getReadyOutputItem() {
        return inventory.getStackInSlot(MEAL_SLOT).getItem();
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

    public ItemStackHandler getInventory() {
        return inventory;
    }

    private int findEmptyIngredientSlot() {
        for (int i = 0; i < INGREDIENT_SLOTS; i++) {
            if (inventory.getStackInSlot(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public int getComparatorSignal() {
        if (servings() > 0) {
            return Math.min(15, servings() * 15 / MAX_SERVINGS);
        }
        if (!inventory.getStackInSlot(BASKET_SLOT).isEmpty()) {
            return 4;
        }
        return waterLevel > 0 ? Math.min(3, waterLevel) : 0;
    }

    public void dropContents(Level level, BlockPos pos) {
        NonNullList<ItemStack> drops = NonNullList.create();
        for (int i = 0; i < SLOT_COUNT; i++) {
            drops.add(inventory.getStackInSlot(i));
        }
        Containers.dropContents(level, pos, drops);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    // ---- Menu ----

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.tunisiandelight.keskes");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new KeskesMenu(id, playerInventory, this, data);
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", inventory.serializeNBT());
        tag.putInt("WaterLevel", waterLevel);
        tag.putBoolean("Sauce", sauce);
        tag.putInt("SteamProgress", steamProgress);
        tag.putBoolean("LidClosed", lidClosed);
        tag.putBoolean("Fluffed", fluffed);
        if (!readyGrain.isEmpty()) {
            tag.put("ReadyGrain", readyGrain.save(new CompoundTag()));
        }
        CompoundTag cooked = new CompoundTag();
        ContainerHelper.saveAllItems(cooked, readyIngredients);
        tag.put("ReadyIngredients", cooked);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            // Read into a scratch handler: older saves have fewer slots, and deserializing
            // straight into ours would shrink it.
            ItemStackHandler saved = new ItemStackHandler();
            saved.deserializeNBT(tag.getCompound("Inventory"));
            for (int i = 0; i < SLOT_COUNT; i++) {
                inventory.setStackInSlot(i, i < saved.getSlots() ? saved.getStackInSlot(i) : ItemStack.EMPTY);
            }
        } else {
            loadLegacy(tag);
        }
        waterLevel = tag.getInt("WaterLevel");
        sauce = tag.getBoolean("Sauce");
        steamProgress = tag.getInt("SteamProgress");
        lidClosed = tag.getBoolean("LidClosed");
        fluffed = tag.getBoolean("Fluffed");
        readyGrain = tag.contains("ReadyGrain") ? ItemStack.of(tag.getCompound("ReadyGrain")) : ItemStack.EMPTY;
        readyIngredients.clear();
        ContainerHelper.loadAllItems(tag.getCompound("ReadyIngredients"), readyIngredients);

        // Saves from before the meal slot kept the finished servings as a counter + item id
        int legacyServings = tag.getInt("ReadyServings");
        if (legacyServings > 0 && servings() == 0 && tag.contains("ReadyOutput")) {
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(tag.getString("ReadyOutput")));
            if (item != null && item != Items.AIR) {
                inventory.setStackInSlot(MEAL_SLOT, new ItemStack(item, legacyServings));
            }
        }
        if (servings() > 0 && readyGrain.isEmpty()) {
            readyGrain = new ItemStack(ModItems.RAW_COUSCOUS.get());
        }
    }

    /** Keskes saved before the screen existed: 4 ingredient stacks and a raw couscous counter. */
    private void loadLegacy(CompoundTag tag) {
        NonNullList<ItemStack> old = NonNullList.withSize(4, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, old);
        for (int i = 0; i < old.size(); i++) {
            inventory.setStackInSlot(i, old.get(i));
        }
        int rawGrain = tag.getInt("RawGrain");
        if (rawGrain > 0) {
            inventory.setStackInSlot(BASKET_SLOT, new ItemStack(ModItems.RAW_COUSCOUS.get(), rawGrain));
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
