package net.lunade.copper.config.gui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;
import net.lunade.copper.config.SimpleCopperPipesConfig;
import net.minecraft.client.gui.screens.Screen;

public class ModMenuIntegration implements ModMenuApi {

    @Override
    public ConfigScreenFactory<Screen> getModConfigScreenFactory() {
        if (SimpleCopperPipesConfig.HAS_FROZENLIB && FabricLoader.getInstance().isModLoaded("cloth-config")) {
            return SimpleCopperPipesConfigGui::buildScreen;
        }
        return null;
    }
}
