package com.tunisiandelight;

import com.mojang.logging.LogUtils;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModBlocks;
import com.tunisiandelight.registry.ModCreativeTabs;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModFeatures;
import com.tunisiandelight.registry.ModLootModifiers;
import com.tunisiandelight.registry.ModMenuTypes;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(TunisianDelight.MOD_ID)
public class TunisianDelight {
    public static final String MOD_ID = "tunisiandelight";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TunisianDelight() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModItems.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModMenuTypes.register(modEventBus);
        ModLootModifiers.register(modEventBus);
        ModFeatures.register(modEventBus);

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ComposterBlock.COMPOSTABLES.put(ModItems.MLOUKHIA_SEEDS.get(), 0.3F);
            ComposterBlock.COMPOSTABLES.put(ModItems.MLOUKHIA_LEAVES.get(), 0.65F);
            ComposterBlock.COMPOSTABLES.put(ModItems.PEPPER_SEEDS.get(), 0.3F);
            ComposterBlock.COMPOSTABLES.put(ModItems.GREEN_PEPPER.get(), 0.65F);
            ComposterBlock.COMPOSTABLES.put(ModItems.RED_PEPPER.get(), 0.65F);
            ComposterBlock.COMPOSTABLES.put(ModItems.SORGHUM_SEEDS.get(), 0.3F);
            ComposterBlock.COMPOSTABLES.put(ModItems.SORGHUM.get(), 0.65F);
            ComposterBlock.COMPOSTABLES.put(ModItems.CHICKPEA.get(), 0.5F);
            ComposterBlock.COMPOSTABLES.put(ModItems.OLIVE.get(), 0.65F);
            ComposterBlock.COMPOSTABLES.put(ModItems.OLIVE_POMACE.get(), 0.65F);
            ComposterBlock.COMPOSTABLES.put(ModItems.OLIVE_LEAVES.get(), 0.3F);
            ComposterBlock.COMPOSTABLES.put(ModItems.FRUITING_OLIVE_LEAVES.get(), 0.3F);
            ComposterBlock.COMPOSTABLES.put(ModItems.OLIVE_SAPLING.get(), 0.3F);
            ComposterBlock.COMPOSTABLES.put(ModItems.ZGOUGOU_CONE.get(), 0.5F);
            ComposterBlock.COMPOSTABLES.put(ModItems.ZGOUGOU_SEEDS.get(), 0.3F);
        });
        LOGGER.info("Tunisian Delight initialized!");
    }
}
