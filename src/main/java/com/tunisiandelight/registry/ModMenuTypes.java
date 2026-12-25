package com.tunisiandelight.registry;

import com.tunisiandelight.TunisianDelight;
import com.tunisiandelight.menu.KanounMenu;
import com.tunisiandelight.menu.KeskesMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, TunisianDelight.MOD_ID);

    public static final RegistryObject<MenuType<KanounMenu>> KANOUN =
            MENUS.register("kanoun", () -> IForgeMenuType.create(KanounMenu::new));

    public static final RegistryObject<MenuType<KeskesMenu>> KESKES =
            MENUS.register("keskes", () -> IForgeMenuType.create(KeskesMenu::new));

    public static void register(IEventBus eventBus) {
        MENUS.register(eventBus);
    }
}
