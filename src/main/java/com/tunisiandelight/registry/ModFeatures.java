package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.worldgen.DatePalmFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(ForgeRegistries.FEATURES, TunisianDelight.MOD_ID);

    // Used by worldgen/configured_feature/date_palm.json (desert generation and the sapling)
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> DATE_PALM =
            FEATURES.register("date_palm", () -> new DatePalmFeature(NoneFeatureConfiguration.CODEC));

    public static void register(IEventBus eventBus) {
        FEATURES.register(eventBus);
    }
}
