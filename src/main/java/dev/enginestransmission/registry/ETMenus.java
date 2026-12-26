package dev.enginestransmission.registry;

import dev.enginestransmission.panel.BreakerPanelMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ETMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "create_engines_transmission");
    public static final DeferredHolder<MenuType<?>, MenuType<BreakerPanelMenu>> BREAKER_PANEL = MENUS.register(
        "breaker_panel", () -> IMenuTypeExtension.create(BreakerPanelMenu::new)
    );

    private ETMenus() {
    }

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}
