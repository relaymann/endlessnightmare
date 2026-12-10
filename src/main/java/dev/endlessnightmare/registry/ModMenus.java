package dev.endlessnightmare.registry;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.client.ResearchScreen;
import dev.endlessnightmare.game.ResearchMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, EndlessNightmare.MOD_ID);
    public static final Supplier<MenuType<ResearchMenu>> RESEARCH_MENU = MENUS.register("research",
            () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(ResearchMenu::new));

    private ModMenus() {}
}
