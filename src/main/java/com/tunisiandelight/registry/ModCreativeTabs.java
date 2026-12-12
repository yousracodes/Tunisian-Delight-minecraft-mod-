package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TunisianDelight.MOD_ID);

    public static final RegistryObject<CreativeModeTab> TUNISIAN_DELIGHT_TAB =
            CREATIVE_MODE_TABS.register("tunisiandelight_tab", () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(Items.BOWL))
                    .title(Component.translatable("creativetab.tunisiandelight"))
                    .displayItems((parameters, output) -> ModItems.ITEMS.getEntries().forEach(item -> output.accept(item.get())))
                    .build());

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
