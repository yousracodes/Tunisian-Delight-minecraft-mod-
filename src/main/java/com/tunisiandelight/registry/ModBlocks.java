package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.ChickpeaCropBlock;
import com.tunisiandelight.block.HarissaJarBlock;
import com.tunisiandelight.block.DryingRackBlock;
import com.tunisiandelight.block.FoodTrayBlock;
import com.tunisiandelight.block.DateClusterBlock;
import com.tunisiandelight.block.DatePalmSaplingBlock;
import com.tunisiandelight.block.FruitingOliveLeavesBlock;
import com.tunisiandelight.block.KanounBlock;
import com.tunisiandelight.block.KeskesBlock;
import com.tunisiandelight.block.MloukhiaCropBlock;
import com.tunisiandelight.block.MortarBlock;
import com.tunisiandelight.block.MalsoukaSkilletBlock;
import com.tunisiandelight.block.OiledSkilletBlock;
import com.tunisiandelight.block.OliveOilBottleBlock;
import com.tunisiandelight.block.PepperCropBlock;
import com.tunisiandelight.block.OlivePressBlock;
import com.tunisiandelight.block.PlatedFoodBlock;
import com.tunisiandelight.block.SemolinaSieveBlock;
import com.tunisiandelight.block.SorghumCropBlock;
import com.tunisiandelight.block.TabounaOvenBlock;
import com.tunisiandelight.block.TunisianPlateBlock;
import com.tunisiandelight.block.TunisianTajineBlock;
import com.tunisiandelight.block.MakroudhDoughBlock;
import com.tunisiandelight.block.YoyoDoughBlock;
import com.tunisiandelight.worldgen.DatePalmTreeGrower;
import com.tunisiandelight.worldgen.OliveTreeGrower;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, TunisianDelight.MOD_ID);

    public static final RegistryObject<Block> TABOUNA_OVEN = BLOCKS.register("tabouna_oven",
            () -> new TabounaOvenBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(2.5F, 6.0F)
                    .sound(SoundType.STONE)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(TabounaOvenBlock.LIT) ? 13 : 0)));

    public static final RegistryObject<Block> KESKES = BLOCKS.register("keskes",
            () -> new KeskesBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()));

    public static final RegistryObject<Block> TUNISIAN_TAJINE = BLOCKS.register("tunisian_tajine",
            () -> new TunisianTajineBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(0.5F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()));

    // Shared platter of salads, eaten straight from the block
    public static final RegistryObject<Block> TUNISIAN_PLATE = BLOCKS.register("tunisian_plate",
            () -> new TunisianPlateBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(0.5F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()));

    // Packed food trays: 4 servings on a plate (crafted from 4 servings + a bowl)
    public static final RegistryObject<Block> FRICASSE_TRAY = BLOCKS.register("fricasse_tray",
            () -> foodTray(ModItems.FRICASSE, ModItems.FRICASSE_TRAY));

    public static final RegistryObject<Block> MAKROUDH_TRAY = BLOCKS.register("makroudh_tray",
            () -> foodTray(ModItems.MAKROUDH, ModItems.MAKROUDH_TRAY));

    public static final RegistryObject<Block> YOYO_TRAY = BLOCKS.register("yoyo_tray",
            () -> foodTray(ModItems.YOYO, ModItems.YOYO_TRAY));

    public static final RegistryObject<Block> KEFTA_TRAY = BLOCKS.register("kefta_tray",
            () -> foodTray(ModItems.KEFTA, ModItems.KEFTA_TRAY));

    // Crafted from 4 pieces alone, so it gives no bowl back
    public static final RegistryObject<Block> BLANKIT_SALAD = BLOCKS.register("blankit_salad",
            () -> foodTray(ModItems.BLANKIT_SALAD_PIECE, ModItems.BLANKIT_SALAD, false));

    private static FoodTrayBlock foodTray(RegistryObject<Item> serving, RegistryObject<Item> trayItem) {
        return foodTray(serving, trayItem, true);
    }

    private static FoodTrayBlock foodTray(RegistryObject<Item> serving, RegistryObject<Item> trayItem, boolean returnsBowl) {
        return new FoodTrayBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_WHITE)
                .strength(0.5F)
                .sound(SoundType.DECORATED_POT)
                .noOcclusion(), serving, trayItem, returnsBowl);
    }

    public static final RegistryObject<Block> PLATED_FOOD = BLOCKS.register("plated_food",
            () -> new PlatedFoodBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ)
                    .strength(0.3F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()));

    public static final RegistryObject<Block> OILED_SKILLET = BLOCKS.register("oiled_skillet",
            () -> new OiledSkilletBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(0.5F, 6.0F)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()));

    // A plain skillet with Malsouka dough being dabbed on it (made by MalsoukaDabEvents, no item)
    public static final RegistryObject<Block> MALSOUKA_SKILLET = BLOCKS.register("malsouka_skillet",
            () -> new MalsoukaSkilletBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(0.5F, 6.0F)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()));

    public static final RegistryObject<Block> HARISSA_JAR = BLOCKS.register("harissa_jar",
            () -> new HarissaJarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.3F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()));

    public static final RegistryObject<Block> OLIVE_OIL = BLOCKS.register("olive_oil",
            () -> new OliveOilBottleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(0.3F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()));

    public static final RegistryObject<Block> KANOUN = BLOCKS.register("kanoun",
            () -> new KanounBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.DECORATED_POT)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(KanounBlock.LIT) ? 12 : 0)));

    public static final RegistryObject<Block> DRYING_RACK = BLOCKS.register("drying_rack",
            () -> new DryingRackBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final RegistryObject<Block> HARISSA_MORTAR = BLOCKS.register("harissa_mortar",
            () -> new MortarBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GOLD)
                    .strength(1.5F, 6.0F)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()));

    public static final RegistryObject<Block> OLIVE_PRESS = BLOCKS.register("olive_press",
            () -> new OlivePressBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final RegistryObject<Block> SEMOLINA_SIEVE = BLOCKS.register("semolina_sieve",
            () -> new SemolinaSieveBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(0.8F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    // Dough placed on a block: flatten 3x, then cut 4 Raw Yoyo with the Yoyo Cutter
    public static final RegistryObject<Block> YOYO_DOUGH = BLOCKS.register("yoyo_dough",
            () -> new YoyoDoughBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(0.2F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    // The flat Yoyo Dough sheet filled with Dried Dates: roll 2x, then cut 4 Raw Makroudh with a knife
    public static final RegistryObject<Block> MAKROUDH_DOUGH = BLOCKS.register("makroudh_dough",
            () -> new MakroudhDoughBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(0.2F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));

    // Farmland Crops (4): Mloukhia, Pepper, Sorghum, Chickpea
    public static final RegistryObject<Block> MLOUKHIA_CROP = BLOCKS.register("mloukhia_crop",
            () -> new MloukhiaCropBlock(BlockBehaviour.Properties.copy(Blocks.WHEAT)));

    public static final RegistryObject<Block> PEPPER_CROP = BLOCKS.register("pepper_crop",
            () -> new PepperCropBlock(BlockBehaviour.Properties.copy(Blocks.WHEAT)));

    public static final RegistryObject<Block> SORGHUM_CROP = BLOCKS.register("sorghum_crop",
            () -> new SorghumCropBlock(BlockBehaviour.Properties.copy(Blocks.WHEAT)));

    public static final RegistryObject<Block> CHICKPEA_CROP = BLOCKS.register("chickpea_crop",
            () -> new ChickpeaCropBlock(BlockBehaviour.Properties.copy(Blocks.WHEAT)));

    // Olive Tree
    public static final RegistryObject<Block> OLIVE_LOG = BLOCKS.register("olive_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LOG)
                    .mapColor(MapColor.STONE)));

    public static final RegistryObject<Block> OLIVE_LEAVES = BLOCKS.register("olive_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES)
                    .mapColor(MapColor.PLANT)));

    public static final RegistryObject<Block> FRUITING_OLIVE_LEAVES = BLOCKS.register("fruiting_olive_leaves",
            () -> new FruitingOliveLeavesBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES)
                    .mapColor(MapColor.PLANT)));

    public static final RegistryObject<Block> OLIVE_SAPLING = BLOCKS.register("olive_sapling",
            () -> new SaplingBlock(new OliveTreeGrower(), BlockBehaviour.Properties.copy(Blocks.OAK_SAPLING)));

    // Date Palm (desert): fronds carry hanging Date Clusters that ripen and can be picked
    public static final RegistryObject<Block> DATE_PALM_LOG = BLOCKS.register("date_palm_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.JUNGLE_LOG)
                    .mapColor(MapColor.TERRACOTTA_BROWN)));

    public static final RegistryObject<Block> DATE_PALM_FRONDS = BLOCKS.register("date_palm_fronds",
            () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.JUNGLE_LEAVES)
                    .mapColor(MapColor.PLANT)));

    public static final RegistryObject<Block> DATE_CLUSTER = BLOCKS.register("date_cluster",
            () -> new DateClusterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(0.2F)
                    .sound(SoundType.CROP)
                    .noCollission()
                    .noOcclusion()
                    .randomTicks()
                    .pushReaction(PushReaction.DESTROY)));

    public static final RegistryObject<Block> DATE_PALM_SAPLING = BLOCKS.register("date_palm_sapling",
            () -> new DatePalmSaplingBlock(new DatePalmTreeGrower(), BlockBehaviour.Properties.copy(Blocks.JUNGLE_SAPLING)));

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
