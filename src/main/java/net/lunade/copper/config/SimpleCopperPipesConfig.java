package net.lunade.copper.config;

import net.fabricmc.loader.api.FabricLoader;
import net.frozenblock.lib.config.api.sync.annotation.EntrySyncData;

public final class SimpleCopperPipesConfig {

    /**
     * FrozenLib is optional: it does not load on Forge through Sinytra Connector.
     * Without it the config is read from a plain JSON file and is not synced to clients.
     */
    public static final boolean HAS_FROZENLIB = FabricLoader.getInstance().isModLoaded("frozenlib");

    @EntrySyncData("openableFittings")
    public boolean openableFittings = false;

    @EntrySyncData("dispensing")
    public boolean dispensing = true;

    @EntrySyncData("dispenseSounds")
    public boolean dispenseSounds = true;

    @EntrySyncData("suctionSounds")
    public boolean suctionSounds = true;

    @EntrySyncData("senseGameEvents")
    public boolean senseGameEvents = true;

    @EntrySyncData("carryWater")
    public boolean carryWater = true;

    @EntrySyncData("carryLava")
    public boolean carryLava = true;

    @EntrySyncData("carrySmoke")
    public boolean carrySmoke = true;

    public static SimpleCopperPipesConfig get() {
        return HAS_FROZENLIB ? FrozenLibConfig.INSTANCE.config() : StandaloneConfig.get();
    }

    public static SimpleCopperPipesConfig get(boolean real) {
        if (!HAS_FROZENLIB) return StandaloneConfig.get();
        if (real)
            return FrozenLibConfig.INSTANCE.instance();
        return FrozenLibConfig.INSTANCE.config();
    }

    public static SimpleCopperPipesConfig getWithSync() {
        return HAS_FROZENLIB ? FrozenLibConfig.INSTANCE.configWithSync() : StandaloneConfig.get();
    }
}
