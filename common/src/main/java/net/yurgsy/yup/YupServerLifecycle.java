package net.yurgsy.yup;

import net.yurgsy.yup.config.ConfigSync;
import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarityAcquisitionDivisors;
import net.yurgsy.yup.item.PlushRarityIgnoredFlags;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.item.PlushDescriptionOverrides;
import net.yurgsy.yup.item.PlushNameOverrides;
import net.yurgsy.yup.item.RarityWeightConfig;
import net.yurgsy.yup.item.loot.LootGroupConfig;
import net.yurgsy.yup.resourcepack.CustomPackManager;
import net.yurgsy.yup.resourcepack.ResourcePackServer;
import net.yurgsy.yup.resourcepack.sync.ServerPackSync;
import net.minecraft.server.MinecraftServer;

import java.nio.file.Files;
import java.nio.file.Path;

public final class YupServerLifecycle {

    /** The running server once started (for server-truth test probes), else null. */
    private static volatile MinecraftServer currentServer;

    /** The running server, or null before the first server has started. */
    public static MinecraftServer currentServer() {
        return currentServer;
    }

    public static void onServerAboutToStart(MinecraftServer server) {
        try {
            Path serverDir = server.getServerDirectory();

            // Clear any loot pool cached from a previous server session so it
            // gets rebuilt fresh below with the correct set of pokemon.
            Yup.invalidateLootMap();

            YupConfig.initialize(serverDir);

            Path customDir = serverDir.resolve("config")
                    .resolve("yup")
                    .resolve("resourcepack")
                    .resolve("custom")
                    .resolve("assets");

            Files.createDirectories(customDir.resolve("models"));
            Files.createDirectories(customDir.resolve("textures"));
            Files.createDirectories(customDir.resolve("animations"));

            // Merge any new/changed bundled defaults into the server's config files before the
            // loaders read them, preserving admin customizations. Honors the [config_sync]
            // settings loaded above (auto_update_configs / frozen_files); force = false here.
            ConfigSync.SyncReport syncReport = ConfigSync.sync(serverDir, false, false);
            if (syncReport.anyChanges()) {
                YupLog.LOGGER.info("[ConfigSync] Applied config updates: +{} new entr{}, ~{} changed. "
                                + "See config/yup/.sync/last_sync_report.txt for details.",
                        syncReport.totalAdded(), syncReport.totalAdded() == 1 ? "y" : "ies", syncReport.totalUpdated());
            }

            PlushRarityOverrides.initialize(serverDir);
            PlushRarityIgnoredFlags.initialize(serverDir);
            PlushRarityAcquisitionDivisors.initialize(serverDir);
            PlushNameOverrides.initialize(serverDir);
            PlushDescriptionOverrides.initialize(serverDir);
            RarityWeightConfig.initialize(serverDir);
            LootGroupConfig.initialize(serverDir);

            // MUST run before resource loading so that custom-pack pokemon
            // (e.g. "alien") are in PlushRegistry when LootTableLoadEvent fires.
            CustomPackManager.buildAndCache(server);
        } catch (Exception e) {
            YupLog.LOGGER.error("Failed during server pre-start", e);
        }
    }

    public static void onServerStarted(MinecraftServer server) {
        currentServer = server;
    }

    /**
     * Releases what the server session opened: the self-hosted pack server (so it doesn't keep
     * listening after leaving a singleplayer world), pending pack handshakes, and the server reference.
     */
    public static void onServerStopping(MinecraftServer server) {
        ResourcePackServer.stop();
        ServerPackSync.reset();
        currentServer = null;
    }
}