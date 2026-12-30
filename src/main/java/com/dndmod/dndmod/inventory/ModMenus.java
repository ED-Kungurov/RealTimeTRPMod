package com.dndmod.dndmod.inventory;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Реестр пользовательских контейнерных меню мода (MenuType).
 */
public final class ModMenus {

    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, DnDMod.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<MageHandContainerMenu>> MAGE_HAND_CONTAINER =
            MENUS.register("mage_hand_container",
                    () -> IMenuTypeExtension.create(MageHandContainerMenu::new));

    private ModMenus() {
    }

    public static void register(IEventBus eventBus) {
        MENUS.register(eventBus);
    }
}
