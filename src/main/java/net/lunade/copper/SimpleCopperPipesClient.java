package net.lunade.copper;

import net.fabricmc.api.ClientModInitializer;
import net.lunade.copper.client.CopperFilterScreen;
import net.lunade.copper.networking.SimpleCopperPipesClientNetworking;
import net.lunade.copper.registry.RegisterMenus;
import net.minecraft.client.gui.screens.MenuScreens;

public class SimpleCopperPipesClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        SimpleCopperPipesClientNetworking.registerPacketReceivers();
        MenuScreens.register(RegisterMenus.COPPER_FILTER, CopperFilterScreen::new);
    }
}
