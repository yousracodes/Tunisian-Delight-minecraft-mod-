package com.tunisiandelight;

import com.mojang.logging.LogUtils;
import com.tunisiandelight.registry.ModBlockEntities;
import com.tunisiandelight.registry.ModBlocks;
import com.tunisiandelight.registry.ModCreativeTabs;
import com.tunisiandelight.registry.ModItems;
import com.tunisiandelight.registry.ModMenuTypes;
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

        modEventBus.addListener(this::commonSetup);

        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Tunisian Delight initialized!");
    }
}
