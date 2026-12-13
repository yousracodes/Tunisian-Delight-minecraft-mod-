package com.tunisiandelight.client;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.client.renderer.KeskesPotRenderer;
import com.tunisiandelight.client.renderer.KeskesRenderer;
import com.tunisiandelight.client.renderer.PlatedFoodRenderer;
import com.tunisiandelight.client.renderer.TabounaOvenRenderer;
import com.tunisiandelight.registry.ModBlockEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TunisianDelight.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.TABOUNA_OVEN.get(), TabounaOvenRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.KESKES_POT.get(), KeskesPotRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.KESKES.get(), KeskesRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PLATED_FOOD.get(), PlatedFoodRenderer::new);
    }
}
