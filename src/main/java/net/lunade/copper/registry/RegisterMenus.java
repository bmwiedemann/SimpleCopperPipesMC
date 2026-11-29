package net.lunade.copper.registry;

import net.lunade.copper.SimpleCopperPipesSharedConstants;
import net.lunade.copper.menu.CopperFilterMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class RegisterMenus {
    public static final MenuType<CopperFilterMenu> COPPER_FILTER = Registry.register(
            BuiltInRegistries.MENU,
            SimpleCopperPipesSharedConstants.id("copper_filter"),
            new MenuType<>(CopperFilterMenu::new, FeatureFlags.VANILLA_SET)
    );

    private RegisterMenus() {
    }

    public static void init() {
    }
}
