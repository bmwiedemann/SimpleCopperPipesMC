package net.lunade.copper.config;

import net.frozenblock.lib.config.api.instance.Config;
import net.frozenblock.lib.config.api.instance.json.JsonConfig;
import net.frozenblock.lib.config.api.instance.json.JsonType;
import net.frozenblock.lib.config.api.registry.ConfigRegistry;
import net.lunade.copper.SimpleCopperPipesSharedConstants;

/**
 * The FrozenLib backed config. Only touch this class when {@link SimpleCopperPipesConfig#HAS_FROZENLIB} is true.
 */
public final class FrozenLibConfig {

    public static final Config<SimpleCopperPipesConfig> INSTANCE = ConfigRegistry.register(
            new JsonConfig<>(
                    SimpleCopperPipesSharedConstants.MOD_ID,
                    SimpleCopperPipesConfig.class,
                    JsonType.JSON5,
                    null,
                    null
            )
    );

    private FrozenLibConfig() {
    }
}
