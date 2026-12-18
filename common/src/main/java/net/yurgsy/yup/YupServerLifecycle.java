package net.yurgsy.yup;

import net.yurgsy.yup.config.ConfigSync;
import net.yurgsy.yup.config.JsonConfigFile;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class YupServerLifecycle {

    /** The running server once started, else null. Set on start, cleared when it stops. */
    private static volatile MinecraftServer currentServer;
    /** The game directory, set at mod init. */
    private static volatile Path gameDir;
    /** Whether the config was loaded for the server that is starting; cleared when it stops. */
    private static volatile boolean configsLoaded;

    private YupServerLifecycle() {}

    /** The running server, or null when no server is running in this JVM. */
    public static MinecraftServer currentServer() {
        return currentServer;
    }

    /** Records the game directory at mod init; the server's config lives under it. */
    public static void init(Path gameDir) {
        YupServerLifecycle.gameDir = gameDir;
    }

    /**
     * Called right before the server's data (loot tables included) is loaded: on server start, and
     * when the create-world screen loads the datapacks. Loads the config first, so loot tables are
     * built with the admin's {@code config.toml} and {@code loot_groups.json} instead of the bundled
     * defaults. A {@code /reload} on a running server keeps the loaded config; the reload commands
     * re-read it.
     */
    public static void onDataLoading() {
        Path dir = gameDir;
        if (currentServer != null || dir == null) return;
        loadConfigs(dir);
    }

    /**
     * Loads the config (unless {@link #onDataLoading} already did for this start) and builds the
     * served pack. Each step runs on its own, so a failure in one is logged and the rest still load.
     */
    public static void onServerAboutToStart(MinecraftServer server) {
        Path serverDir = server.getServerDirectory();
        if (!configsLoaded) loadConfigs(serverDir);

        step("build the custom resource pack", () -> CustomPackManager.buildAndCache(server));
        // Loot candidates are rolled from the plush registry; drop anything cached before the build.
        step("reset the loot caches", Yup::invalidateLootCaches);
    }

    /** Reads {@code config.toml} and every JSON config file from {@code <dir>/config/yup/}. */
    private static synchronized void loadConfigs(Path serverDir) {
        step("load config.toml", () -> YupConfig.initialize(serverDir));
        step("create the custom pack folders", () -> {
            Path customDir = serverDir.resolve("config").resolve("yup")
                    .resolve("resourcepack").resolve("custom").resolve("assets");
            Files.createDirectories(customDir.resolve("models"));
            Files.createDirectories(customDir.resolve("textures"));
            Files.createDirectories(customDir.resolve("animations"));
        });

        // Merge any new/changed bundled defaults into the server's config files before the loaders
        // read them, preserving admin customizations. Honors the [config_sync] settings loaded above.
        step("update the config files", () -> {
            ConfigSync.SyncReport syncReport = ConfigSync.sync(serverDir, false, false);
            if (syncReport.anyChanges()) {
                YupLog.LOGGER.info("[ConfigSync] Applied config updates: +{} new entr{}, ~{} changed. "
                                + "See config/yup/.sync/last_sync_report.txt for details.",
                        syncReport.totalAdded(), syncReport.totalAdded() == 1 ? "y" : "ies", syncReport.totalUpdated());
            }
        });

        step("load plush_rarity.json", () -> PlushRarityOverrides.initialize(serverDir));
        step("load ignored_rarity_flags.json", () -> PlushRarityIgnoredFlags.initialize(serverDir));
        step("load rarity_acquisition_divisors.json", () -> PlushRarityAcquisitionDivisors.initialize(serverDir));
        step("load plush_names.json", () -> PlushNameOverrides.initialize(serverDir));
        step("load plush_descriptions.json", () -> PlushDescriptionOverrides.initialize(serverDir));
        step("load rarity_weights.json", () -> RarityWeightConfig.initialize(serverDir));
        step("load loot_groups.json", () -> LootGroupConfig.initialize(serverDir));
        // Drop what a previous server session cached, so it is rebuilt with this config.
        step("reset the loot caches", Yup::invalidateLootCaches);
        configsLoaded = true;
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
        configsLoaded = false;
    }

    /**
     * Re-reads every JSON config file (and pack overrides) and applies the result: the loot cache and
     * tooltip totals are rebuilt, and the served pack (which carries the values clients show) is
     * rebuilt and re-sent to connected players when it changed. Used by every reload command.
     *
     * @return how many files' admin copy couldn't be used (their previous values were kept), and every
     *         problem found, one line each (see {@link JsonConfigFile#problems})
     */
    public static ReloadResult reloadConfigs(MinecraftServer server) {
        int unusable = 0;
        List<String> problems = new ArrayList<>();
        for (JsonConfigFile<?> file : List.<JsonConfigFile<?>>of(PlushRarityOverrides.FILE, PlushRarityIgnoredFlags.FILE,
                PlushRarityAcquisitionDivisors.FILE, PlushNameOverrides.FILE, PlushDescriptionOverrides.FILE,
                RarityWeightConfig.FILE, LootGroupConfig.FILE)) {
            if (!file.reload()) unusable++;
            problems.addAll(file.problems());
        }

        Yup.invalidateLootCaches();

        // The served pack embeds the exported values (server_overrides.json) and its fingerprint hashes
        // them, so this is a no-op when nothing clients see changed.
        String shaBefore = CustomPackManager.getCachedSha();
        CustomPackManager.buildAndCache(server);
        Yup.invalidateLootCaches();
        if (CustomPackManager.hasPack() && !Objects.equals(shaBefore, CustomPackManager.getCachedSha())) {
            ServerPackSync.renegotiateAll(server);
        }
        return new ReloadResult(unusable, List.copyOf(problems));
    }

    /** The outcome of {@link #reloadConfigs}. */
    public record ReloadResult(int unusableFiles, List<String> problems) {}

    /** A startup step that may throw; logs a failure and lets startup continue. */
    @FunctionalInterface
    private interface Step {
        void run() throws Exception;
    }

    private static void step(String what, Step step) {
        try {
            step.run();
        } catch (Exception e) {
            YupLog.LOGGER.error("Server start: failed to {}; continuing without it", what, e);
        }
    }
}
