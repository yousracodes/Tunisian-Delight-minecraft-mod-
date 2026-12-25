package com.tunisiandelight.client;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.client.renderer.DryingRackRenderer;
import com.tunisiandelight.client.renderer.KanounRenderer;
import com.tunisiandelight.client.renderer.MalsoukaSkilletRenderer;
import com.tunisiandelight.client.renderer.MortarRenderer;
import com.tunisiandelight.client.renderer.KeskesRenderer;
import com.tunisiandelight.client.screen.KanounScreen;
import com.tunisiandelight.client.screen.KeskesScreen;
import com.tunisiandelight.registry.ModMenuTypes;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import com.tunisiandelight.client.renderer.OiledSkilletRenderer;
import com.tunisiandelight.client.renderer.OlivePressRenderer;
import com.tunisiandelight.client.renderer.SemolinaSieveRenderer;
import com.tunisiandelight.client.renderer.TabounaOvenRenderer;
import com.tunisiandelight.registry.ModBlockEntities;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TunisianDelight.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.TABOUNA_OVEN.get(), TabounaOvenRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.KESKES.get(), KeskesRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.OILED_SKILLET.get(), OiledSkilletRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MALSOUKA_SKILLET.get(), MalsoukaSkilletRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.KANOUN.get(), KanounRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DRYING_RACK.get(), DryingRackRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MORTAR.get(), MortarRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SEMOLINA_SIEVE.get(), SemolinaSieveRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.OLIVE_PRESS.get(), OlivePressRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenuTypes.KANOUN.get(), KanounScreen::new);
            MenuScreens.register(ModMenuTypes.KESKES.get(), KeskesScreen::new);
        });
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(KeskesRenderer.LID_MODEL);
        event.register(MortarRenderer.PESTLE_MODEL);
        event.register(SemolinaSieveRenderer.SIEVE_COARSE_MODEL);
        event.register(SemolinaSieveRenderer.SIEVE_FINE_MODEL);
        event.register(SemolinaSieveRenderer.GRAIN_POWDER_MODEL);
        event.register(SemolinaSieveRenderer.GRAIN_WET_MODEL);
        event.register(SemolinaSieveRenderer.GRAIN_PELLETS_MODEL);
        event.register(SemolinaSieveRenderer.GRAIN_FLOUR_MODEL);
        event.register(OlivePressRenderer.PLATE_MODEL);
        event.register(OlivePressRenderer.SCREW_MODEL);
        event.register(OlivePressRenderer.OLIVES_MODEL);
        event.register(OlivePressRenderer.MASH_MODEL);
        event.register(OlivePressRenderer.OIL_MODEL);
    }
}
