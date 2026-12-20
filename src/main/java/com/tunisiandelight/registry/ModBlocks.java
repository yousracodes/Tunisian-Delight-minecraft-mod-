package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.block.KanounBlock;
import com.tunisiandelight.block.KeskesBlock;
import com.tunisiandelight.block.OiledSkilletBlock;
import com.tunisiandelight.block.OliveOilBottleBlock;
import com.tunisiandelight.block.PlatedFoodBlock;
import com.tunisiandelight.block.TabounaOvenBlock;
import com.tunisiandelight.block.TunisianTajineBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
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

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
