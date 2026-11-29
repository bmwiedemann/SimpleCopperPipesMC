package net.lunade.copper.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.lunade.copper.SimpleCopperPipesSharedConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Minimal config storage used when FrozenLib is not installed: {@code config/simple_copper_pipes.json}.
 */
public final class StandaloneConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("COPPER_PIPES");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().setLenient().create();
    private static SimpleCopperPipesConfig instance;

    private StandaloneConfig() {
    }

    public static SimpleCopperPipesConfig get() {
        SimpleCopperPipesConfig config = instance;
        if (config == null) {
            config = instance = load();
        }
        return config;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(SimpleCopperPipesSharedConstants.MOD_ID + ".json");
    }

    private static SimpleCopperPipesConfig load() {
        Path path = path();
        SimpleCopperPipesConfig config = null;
        if (Files.isRegularFile(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                config = GSON.fromJson(reader, SimpleCopperPipesConfig.class);
            } catch (Exception e) {
                LOGGER.error("Could not read {}, using defaults", path, e);
                return new SimpleCopperPipesConfig();
            }
        }
        if (config == null) {
            config = new SimpleCopperPipesConfig();
            save(config);
        }
        return config;
    }

    private static void save(SimpleCopperPipesConfig config) {
        Path path = path();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(config, writer);
            }
        } catch (Exception e) {
            LOGGER.error("Could not write {}", path, e);
        }
    }
}
