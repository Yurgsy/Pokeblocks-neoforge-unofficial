package net.yurgsy.yup.item;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import net.yurgsy.yup.YupLog;
import net.yurgsy.yup.config.YupConfigFiles;
import net.yurgsy.yup.plush.ModelFlag;

import java.nio.file.Path;
import java.util.*;

public class PlushRarityOverrides {

    private static final Map<String, PlushRarity> overrides = new HashMap<>();
    private static Path configPath = null;
    private static final Gson GSON = new Gson();

    /**
     * Copies the default plush_rarity.json from assets to config if it doesn't exist,
     * then loads from config. Call during server startup.
     */
    public static void initialize(Path serverDir) {
        configPath = YupConfigFiles.ensureExtracted(serverDir, "plush_rarity.json");
        reload();
    }

    /**
     * Reloads overrides from the config file.
     */
    public static void reload() {
        overrides.clear();

        String content = YupConfigFiles.readConfigContent(configPath, "plush_rarity.json");
        if (content == null) {
            YupLog.LOGGER.info("No plush_rarity.json found, skipping rarity overrides");
        } else {
            applyContent(content);
            YupLog.LOGGER.info("Loaded {} rarity override(s)", overrides.size());
        }

        // Resource packs may contribute override entries; later packs win by key.
        List<String> packOverrides = YupConfigFiles.collectPackOverrides(
                configPath == null ? null : configPath.getParent(), "plush_rarity.json");
        for (String override : packOverrides) {
            applyContent(override);
        }
        if (!packOverrides.isEmpty()) {
            YupLog.LOGGER.debug("Applied {} pack override(s) for {}", packOverrides.size(), "plush_rarity.json");
        }
    }

    /** Parses one JSON-array content string into {@link #overrides}, merging by key (does not clear). */
    private static void applyContent(String content) {
        try {
            JsonArray array = GSON.fromJson(content, JsonArray.class);

            for (JsonElement element : array) {
                String trimmed = element.getAsString().trim();
                if (trimmed.isEmpty()) continue;

                String[] parts = trimmed.split("\\s+");
                if (parts.length < 2) {
                    YupLog.LOGGER.error("Invalid plush_rarity entry (need at least id + rarity): {}", trimmed);
                    continue;
                }

                String plush = parts[0].toLowerCase();
                String rarityStr = parts[parts.length - 1].toUpperCase();

                PlushRarity rarity;
                try {
                    rarity = PlushRarity.valueOf(rarityStr);
                } catch (IllegalArgumentException e) {
                    YupLog.LOGGER.error("Invalid rarity '{}' in plush_rarity entry: {}", parts[parts.length - 1], trimmed);
                    continue;
                }

                // Flags are the tokens between the pokemon (first) and rarity (last).
                Set<ModelFlag> flags = PlushFlagParser.parseFlags(parts, 1, parts.length - 1, trimmed);

                String key = buildKey(plush, flags);
                overrides.put(key, rarity);
            }
        } catch (Exception e) {
            YupLog.LOGGER.error("Failed to load plush_rarity.json", e);
        }
    }

    public static String buildKey(String plush, Set<ModelFlag> flags) {
        StringBuilder sb = new StringBuilder(plush.toLowerCase());
        List<ModelFlag> sorted = new ArrayList<>(flags);
        sorted.sort(Comparator.comparingInt(ModelFlag::getSortOrder));
        for (ModelFlag f : sorted) {
            sb.append(":").append(f.getTagName());
        }
        return sb.toString();
    }

    public static PlushRarity getOverride(String plush, Set<ModelFlag> activeFlags) {
        String key = buildKey(plush, activeFlags);
        ServerOverrides.Remote remote = ServerOverrides.current();
        if (remote != null) return remote.plushRarity().get(key);
        return overrides.get(key);
    }

    /**
     * The effective local override entries as config-format lines ({@code "pokemon [flag ...] rarity"}),
     * sorted for a stable export. Used by {@link ServerOverrides#buildJson()}; intentionally reads the
     * local map (never the remote snapshot) — the server exports its own state.
     */
    public static List<String> exportLines() {
        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, PlushRarity> e : overrides.entrySet()) {
            lines.add(e.getKey().replace(':', ' ') + " " + e.getValue().name().toLowerCase());
        }
        Collections.sort(lines);
        return lines;
    }
}