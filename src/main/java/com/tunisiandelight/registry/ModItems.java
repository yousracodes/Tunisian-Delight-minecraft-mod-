package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.PlatedDish;
import com.tunisiandelight.block.PlatedFoodBlock;
import com.tunisiandelight.blockentity.PlatedFoodBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TunisianDelight.MOD_ID);

    // Block items (Stations)
    public static final RegistryObject<Item> TABOUNA_OVEN = ITEMS.register("tabouna_oven",
            () -> new BlockItem(ModBlocks.TABOUNA_OVEN.get(), new Item.Properties()));

    public static final RegistryObject<Item> KESKES = ITEMS.register("keskes",
            () -> new BlockItem(ModBlocks.KESKES.get(), new Item.Properties()));

    public static final RegistryObject<Item> KANOUN = ITEMS.register("kanoun",
            () -> new BlockItem(ModBlocks.KANOUN.get(), new Item.Properties()));

    public static final RegistryObject<Item> HARISSA_MORTAR = ITEMS.register("harissa_mortar",
            () -> new BlockItem(ModBlocks.HARISSA_MORTAR.get(), new Item.Properties()));

    public static final RegistryObject<Item> DRYING_RACK = ITEMS.register("drying_rack",
            () -> new BlockItem(ModBlocks.DRYING_RACK.get(), new Item.Properties()));

    public static final RegistryObject<Item> OLIVE_PRESS = ITEMS.register("olive_press",
            () -> new BlockItem(ModBlocks.OLIVE_PRESS.get(), new Item.Properties()));

    public static final RegistryObject<Item> SEMOLINA_SIEVE = ITEMS.register("semolina_sieve",
            () -> new BlockItem(ModBlocks.SEMOLINA_SIEVE.get(), new Item.Properties()));

    // Kitchen tools
    public static final RegistryObject<Item> WOODEN_SPOON = ITEMS.register("wooden_spoon",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> BREAD_PADDLE = ITEMS.register("bread_paddle",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> YOYO_CUTTER = ITEMS.register("yoyo_cutter",
            () -> new Item(new Item.Properties().stacksTo(1)) {
                @Override
                public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.tunisiandelight.yoyo_cutter").withStyle(ChatFormatting.GRAY));
                }
            });

    // Ingredients & Raw intermediates
    public static final RegistryObject<Item> OLIVE_OIL = ITEMS.register("olive_oil",
            () -> new BlockItem(ModBlocks.OLIVE_OIL.get(),
                    new Item.Properties().stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));

    // Left over in the Olive Press basin after each pressing; compostable
    public static final RegistryObject<Item> OLIVE_POMACE = ITEMS.register("olive_pomace",
            () -> new Item(new Item.Properties()));

    // Crops, Seeds & Tree Produce
    public static final RegistryObject<Item> MLOUKHIA_SEEDS = ITEMS.register("mloukhia_seeds",
            () -> new ItemNameBlockItem(ModBlocks.MLOUKHIA_CROP.get(), new Item.Properties()));

    public static final RegistryObject<Item> MLOUKHIA_LEAVES = ITEMS.register("mloukhia_leaves",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> DRIED_MLOUKHIA_LEAVES = ITEMS.register("dried_mloukhia_leaves",
            () -> new Item(new Item.Properties()));

    // Ground on the Cutting Board for now (the Mehres will take over later)
    public static final RegistryObject<Item> MLOUKHIA_POWDER = ITEMS.register("mloukhia_powder",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> PEPPER_SEEDS = ITEMS.register("pepper_seeds",
            () -> new ItemNameBlockItem(ModBlocks.PEPPER_CROP.get(), new Item.Properties()));

    public static final RegistryObject<Item> GREEN_PEPPER = ITEMS.register("green_pepper",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(2).saturationMod(0.3F).build())));

    public static final RegistryObject<Item> RED_PEPPER = ITEMS.register("red_pepper",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(2).saturationMod(0.35F).build())));

    // Charred on the kanoun (or a smoker / campfire) for Slata Mechouia
    public static final RegistryObject<Item> GRILLED_PEPPER = ITEMS.register("grilled_pepper",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(1).saturationMod(0.3F).build())));

    public static final RegistryObject<Item> GRILLED_TOMATO = ITEMS.register("grilled_tomato",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(1).saturationMod(0.3F).build())));

    public static final RegistryObject<Item> SORGHUM_SEEDS = ITEMS.register("sorghum_seeds",
            () -> new ItemNameBlockItem(ModBlocks.SORGHUM_CROP.get(), new Item.Properties()));

    public static final RegistryObject<Item> SORGHUM = ITEMS.register("sorghum",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> CHICKPEA = ITEMS.register("chickpea",
            () -> new ItemNameBlockItem(ModBlocks.CHICKPEA_CROP.get(),
                    new Item.Properties().food(new FoodProperties.Builder()
                            .nutrition(1).saturationMod(0.2F).fast().build())));

    public static final RegistryObject<Item> OLIVE = ITEMS.register("olive",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(2).saturationMod(0.3F).fast().build())));

    // Found in desert chests / sold by the Wandering Trader; dried on the Drying Rack for Makroudh
    public static final RegistryObject<Item> DATE = ITEMS.register("date",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(1).saturationMod(0.1F).fast().build())));

    public static final RegistryObject<Item> DRIED_DATE = ITEMS.register("dried_date",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(1).saturationMod(0.2F).fast().build())));

    public static final RegistryObject<Item> OLIVE_LOG = ITEMS.register("olive_log",
            () -> new BlockItem(ModBlocks.OLIVE_LOG.get(), new Item.Properties()));

    public static final RegistryObject<Item> OLIVE_LEAVES = ITEMS.register("olive_leaves",
            () -> new BlockItem(ModBlocks.OLIVE_LEAVES.get(), new Item.Properties()));

    public static final RegistryObject<Item> FRUITING_OLIVE_LEAVES = ITEMS.register("fruiting_olive_leaves",
            () -> new BlockItem(ModBlocks.FRUITING_OLIVE_LEAVES.get(), new Item.Properties()));

    public static final RegistryObject<Item> OLIVE_SAPLING = ITEMS.register("olive_sapling",
            () -> new BlockItem(ModBlocks.OLIVE_SAPLING.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATE_PALM_LOG = ITEMS.register("date_palm_log",
            () -> new BlockItem(ModBlocks.DATE_PALM_LOG.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATE_PALM_FRONDS = ITEMS.register("date_palm_fronds",
            () -> new BlockItem(ModBlocks.DATE_PALM_FRONDS.get(), new Item.Properties()));

    public static final RegistryObject<Item> DATE_PALM_SAPLING = ITEMS.register("date_palm_sapling",
            () -> new BlockItem(ModBlocks.DATE_PALM_SAPLING.get(), new Item.Properties()));

    public static final RegistryObject<Item> ZGOUGOU_CONE = ITEMS.register("zgougou_cone",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> ZGOUGOU_SEEDS = ITEMS.register("zgougou_seeds",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(1).saturationMod(0.2F).fast().build())));

    public static final RegistryObject<Item> SEMOLINA = ITEMS.register("semolina",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> FINE_FLOUR = ITEMS.register("fine_flour",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_COUSCOUS = ITEMS.register("raw_couscous",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_NWASSER = ITEMS.register("raw_nwasser",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_MHAMMES = ITEMS.register("raw_mhammes",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> MALSOUKA = ITEMS.register("malsouka",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_MAKROUDH = ITEMS.register("raw_makroudh",
            () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> RAW_YOYO = ITEMS.register("raw_yoyo",
            () -> new Item(new Item.Properties()));

    // Meat or fish kneaded with greens, wheat or flour and egg (2 per craft); fry it in the Oiled Skillet
    public static final RegistryObject<Item> RAW_KEFTA = ITEMS.register("raw_kefta",
            () -> new Item(new Item.Properties()));

    // Fried Kefta balls (Shift + Right-click to serve them on a plate)
    public static final RegistryObject<Item> KEFTA = ITEMS.register("kefta",
            () -> plateableFood(5, 0.6F, false, false, true));

    // Soft egg-and-oil dough bun; fry it in the Oiled Skillet to get a Fricassé Bun
    public static final RegistryObject<Item> RAW_FRICASSE = ITEMS.register("raw_fricasse",
            () -> new Item(new Item.Properties()));

    // Fried dough bun, tagged #forge:bread so it works in bread recipes too
    public static final RegistryObject<Item> FRICASSE_BUN = ITEMS.register("fricasse_bun",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(4).saturationMod(0.5F).build())));

    // Placeable 4-Serving Feast: Tunisian Tajine (right-click any surface to place!)
    public static final RegistryObject<Item> TUNISIAN_TAJINE = ITEMS.register("tunisian_tajine",
            () -> new BlockItem(ModBlocks.TUNISIAN_TAJINE.get(), new Item.Properties().stacksTo(1)));

    // Bread & Street Food (Shift + Right-click any surface to serve on a 3D Tunisian ceramic plate!)
    public static final RegistryObject<Item> KHOBZ_TABOUNA = ITEMS.register("khobz_tabouna",
            () -> plateableFood(6, 0.65F, false, false));

    public static final RegistryObject<Item> MLAWI = ITEMS.register("mlawi",
            () -> plateableFood(6, 0.6F, false, false));

    public static final RegistryObject<Item> EGG_BRIK = ITEMS.register("egg_brik",
            () -> plateableFood(8, 0.7F, false, false));

    public static final RegistryObject<Item> TUNISIAN_TAJINE_SLICE = ITEMS.register("tunisian_tajine_slice",
            () -> plateableFood(4, 0.6F, false, false));

    // Fricassé Bun split and filled with egg, tuna, potato, olives and harissa
    public static final RegistryObject<Item> FRICASSE = ITEMS.register("fricasse",
            () -> plateableFood(10, 0.75F, false, false));

    // Couscous & Bowl Dishes (Shift + Right-click to place 3D plated dish; eating returns a bowl)
    public static final RegistryObject<Item> LAMB_COUSCOUS = ITEMS.register("lamb_couscous",
            () -> plateableFood(13, 0.8F, true, false));

    public static final RegistryObject<Item> CHICKEN_COUSCOUS = ITEMS.register("chicken_couscous",
            () -> plateableFood(12, 0.75F, true, false));

    public static final RegistryObject<Item> FISH_COUSCOUS = ITEMS.register("fish_couscous",
            () -> plateableFood(12, 0.75F, true, false));

    public static final RegistryObject<Item> VEGETABLE_COUSCOUS = ITEMS.register("vegetable_couscous",
            () -> plateableFood(10, 0.7F, true, false));

    // Djerba-style rice steamed in the Keskes basket with meat and tomato (or a Cooking Pot fallback)
    public static final RegistryObject<Item> ROUZ_JERBI = ITEMS.register("rouz_jerbi",
            () -> plateableFood(12, 0.8F, true, false));

    public static final RegistryObject<Item> ROUZ_JERBI_CHICKEN = ITEMS.register("rouz_jerbi_chicken",
            () -> plateableFood(12, 0.75F, true, false));

    // White couscous over plain water: sweet date Mesfouf
    public static final RegistryObject<Item> MESFOUF = ITEMS.register("mesfouf",
            () -> plateableFood(8, 0.6F, true, false));

    // Semolina pasta steamed over a red sauce
    public static final RegistryObject<Item> CHICKEN_NWASSER = ITEMS.register("chicken_nwasser",
            () -> plateableFood(12, 0.75F, true, false));

    public static final RegistryObject<Item> MHAMMES = ITEMS.register("mhammes",
            () -> plateableFood(10, 0.7F, true, false));

    public static final RegistryObject<Item> MLOUKHIA = ITEMS.register("mloukhia",
            () -> plateableFood(12, 0.8F, true, false));

    public static final RegistryObject<Item> OMMEK_HOURIA = ITEMS.register("ommek_houria",
            () -> plateableFood(6, 0.65F, true, false));

    public static final RegistryObject<Item> SLATA_MECHOUIA = ITEMS.register("slata_mechouia",
            () -> plateableFood(7, 0.65F, true, false));

    // Chickpea soup over torn bread; placed, it sits in its own deep clay bowl (no plate)
    public static final RegistryObject<Item> LABLEBI = ITEMS.register("lablebi",
            () -> plateableFood(10, 0.75F, true, false));

    // Sweets (Shift + Right-click to serve on a plate)
    public static final RegistryObject<Item> MAKROUDH = ITEMS.register("makroudh",
            () -> plateableFood(5, 0.45F, false, true));

    public static final RegistryObject<Item> YOYO = ITEMS.register("yoyo",
            () -> plateableFood(4, 0.4F, false, true));

    // Packed food trays (place to serve 4 on a plate; breaking returns what's left and the bowl)
    public static final RegistryObject<Item> FRICASSE_TRAY = ITEMS.register("fricasse_tray",
            () -> new BlockItem(ModBlocks.FRICASSE_TRAY.get(), new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> MAKROUDH_TRAY = ITEMS.register("makroudh_tray",
            () -> new BlockItem(ModBlocks.MAKROUDH_TRAY.get(), new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> YOYO_TRAY = ITEMS.register("yoyo_tray",
            () -> new BlockItem(ModBlocks.YOYO_TRAY.get(), new Item.Properties().stacksTo(16)));

    public static final RegistryObject<Item> KEFTA_TRAY = ITEMS.register("kefta_tray",
            () -> new BlockItem(ModBlocks.KEFTA_TRAY.get(), new Item.Properties().stacksTo(16)));

    private static Item plateableFood(int nutrition, float saturation, boolean returnsBowl, boolean fast) {
        return plateableFood(nutrition, saturation, returnsBowl, fast, false);
    }

    private static Item plateableFood(int nutrition, float saturation, boolean returnsBowl, boolean fast, boolean meat) {
        FoodProperties.Builder foodBuilder = new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationMod(saturation);
        if (fast) {
            foodBuilder.fast();
        }
        if (meat) {
            foodBuilder.meat();
        }
        Item.Properties props = new Item.Properties().food(foodBuilder.build());
        if (returnsBowl) {
            props.stacksTo(16).craftRemainder(Items.BOWL);
        }

        return new Item(props) {
            @Override
            public InteractionResult useOn(UseOnContext context) {
                Player player = context.getPlayer();
                PlatedDish dish = PlatedDish.fromItem(this).orElse(null);
                if (player != null && player.isShiftKeyDown() && dish != null) {
                    Level level = context.getLevel();
                    BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
                    if (context.getClickedFace() == Direction.UP
                            && level.getBlockState(placePos).canBeReplaced()
                            && level.getBlockState(placePos.below()).isFaceSturdy(level, placePos.below(), Direction.UP)) {
                        if (!level.isClientSide) {
                            BlockState plateState = ModBlocks.PLATED_FOOD.get().defaultBlockState()
                                    .setValue(PlatedFoodBlock.FACING, player.getDirection().getOpposite())
                                    .setValue(PlatedFoodBlock.DISH, dish);
                            level.setBlock(placePos, plateState, Block.UPDATE_ALL);
                            if (level.getBlockEntity(placePos) instanceof PlatedFoodBlockEntity plated) {
                                plated.setFoodItem(context.getItemInHand());
                            }
                            if (!player.getAbilities().instabuild) {
                                context.getItemInHand().shrink(1);
                            }
                            level.playSound(null, placePos, SoundEvents.DECORATED_POT_PLACE, SoundSource.BLOCKS, 0.85F, 1.15F);
                        }
                        return InteractionResult.sidedSuccess(level.isClientSide);
                    }
                }
                return super.useOn(context);
            }

            @Override
            public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
                ItemStack result = super.finishUsingItem(stack, level, entity);
                if (returnsBowl && entity instanceof Player player && !player.getAbilities().instabuild) {
                    if (result.isEmpty()) {
                        return new ItemStack(Items.BOWL);
                    }
                    player.getInventory().add(new ItemStack(Items.BOWL));
                }
                return result;
            }
        };
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
