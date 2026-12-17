package net.yurgsy.yup.config;

import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import net.yurgsy.yup.YupLog;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the mod's JSON config files in {@code config/yup/} current with the defaults
 * bundled in the jar, without discarding server-admin customizations.
 *
 * <p>For each managed file it performs a three-way merge (see {@link ConfigMergers}) between:
 * <ul>
 *   <li>the <b>baseline</b> snapshot of the bundled default from the last sync, stored under
 *       {@code config/yup/.sync/baseline/};</li>
 *   <li>the admin's <b>live</b> file;</li>
 *   <li>the <b>bundled</b> default in the current jar.</li>
 * </ul>
 * New default entries are added, upstream changes to untouched entries are applied, and the
 * admin's custom entries and deliberate deletions are preserved. After a successful pass the
 * baseline snapshot is advanced to the current bundled default so the next update diffs cleanly.
 *
 * <p>Behaviour is governed by the {@code [config_sync]} section of {@code config.toml}
 * ({@link YupConfig}): a master {@code auto_update_configs} switch, {@code backup_before_update},
 * and a {@code frozen_files} list for opting individual files out. When a file is frozen or
 * auto-update is off, its baseline is intentionally <em>not</em> advanced, so re-enabling later
 * replays every change accumulated in the meantime.
 */
public final class ConfigSync {

    private ConfigSync() {}

    private static final String SYNC_DIR = ".sync";
    private static final String BASELINE_DIR = "baseline";
    private static final String BACKUP_DIR = "backups";
    private static final String REPORT_FILE = "last_sync_report.txt";

    enum Strategy { ARRAY_HEAD, ARRAY_ALL_BUT_LAST, ARRAY_WHOLE, JSON_OBJECT, JSON_GROUPS }

    /**
     * A managed config file.
     *
     * @param shownByDefault whether the file is written into the config folder by default. Niche
     *        files tied to hardcoded values (e.g. the acquisition divisors) are hidden to
     *        reduce clutter; their bundled defaults still apply via
     *        {@link YupConfigFiles#readConfigContent}. Admins override visibility per file
     *        with the {@code show_files}/{@code hide_files} lists in {@code config.toml} (#68).
     */
    private record Managed(String file, Strategy strategy, boolean shownByDefault) {}

    /**
     * The config files ConfigSync owns. {@code sounds.json} is intentionally excluded — it is a
     * vanilla resource-pack asset, not an admin-editable config.
     */
    private static final List<Managed> MANAGED = List.of(
            new Managed("plush_rarity.json", Strategy.ARRAY_ALL_BUT_LAST, true),
            new Managed("rarity_acquisition_divisors.json", Strategy.ARRAY_ALL_BUT_LAST, false),
            new Managed("plush_names.json", Strategy.ARRAY_HEAD, true),
            new Managed("plush_descriptions.json", Strategy.ARRAY_HEAD, true),
            new Managed("ignored_rarity_flags.json", Strategy.ARRAY_WHOLE, false),
            new Managed("rarity_weights.json", Strategy.JSON_OBJECT, true),
            new Managed("loot_groups.json", Strategy.JSON_GROUPS, true)
    );

    /**
     * Whether a config file should be written into {@code config/yup/}. Honors the admin's
     * {@code hide_files}/{@code show_files} overrides first, then the file's default visibility.
     * Unmanaged files are always shown. Hidden files still load their bundled defaults at runtime.
     */
    public static boolean isFileShown(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (YupConfig.getHiddenConfigFiles().contains(lower)) return false;
        if (YupConfig.getShownConfigFiles().contains(lower)) return true;
        for (Managed m : MANAGED) {
            if (m.file().equals(fileName)) return m.shownByDefault();
        }
        return true;
    }

    /**
     * Runs a sync pass.
     *
     * @param serverDir the server root ({@code MinecraftServer#getServerDirectory})
     * @param dryRun    when true, computes what would change but writes nothing (no files, no
     *                  baselines, no backups) — used by the status command
     * @param force     when true, ignores the global {@code auto_update_configs} switch (frozen files are
     *                  still respected) — used by the manual sync command so admins who keep
     *                  auto-update off can pull new content on demand
     */
    public static SyncReport sync(Path serverDir, boolean dryRun, boolean force) {
        SyncReport report = new SyncReport(dryRun);

        Path modDir = serverDir.resolve("config").resolve("yup");
        Path syncDir = modDir.resolve(SYNC_DIR);
        Path baselineDir = syncDir.resolve(BASELINE_DIR);

        ConfigUpdateMode mode = YupConfig.getConfigUpdateMode();
        // A forced run (the manual /yup config sync command) pulls updates even when the mode
        // is OFF, so admins who keep auto-update off can still sync on demand: a forced OFF runs once
        // as a (non-destructive) MERGE.
        ConfigUpdateMode effectiveMode = (force && mode == ConfigUpdateMode.OFF) ? ConfigUpdateMode.MERGE : mode;
        boolean backup = YupConfig.isConfigBackupBeforeUpdate();
        Set<String> frozen = YupConfig.getFrozenConfigFiles();

        if (!dryRun) {
            if (mode == ConfigUpdateMode.OVERWRITE) {
                YupLog.LOGGER.warn("[ConfigSync] auto_update_configs = overwrite: managed config files will be "
                        + "reset to the mod defaults (backups kept in {}/{}). Use 'merge' to keep your customizations.",
                        SYNC_DIR, BACKUP_DIR);
            } else if (mode == ConfigUpdateMode.OFF && !force) {
                YupLog.LOGGER.info("[ConfigSync] auto_update_configs = off: config files are not auto-updated. "
                        + "Run \"/yup config sync\" after a mod update to pull new content.");
            }
        }

        if (!dryRun) {
            try {
                Files.createDirectories(baselineDir);
            } catch (Exception e) {
                YupLog.LOGGER.error("[ConfigSync] Could not create {}", baselineDir, e);
                return report;
            }
        }

        for (Managed managed : MANAGED) {
            try {
                processFile(managed, modDir, baselineDir, syncDir, effectiveMode, backup, frozen, dryRun, report);
            } catch (Exception e) {
                YupLog.LOGGER.error("[ConfigSync] Failed to sync {}", managed.file(), e);
            }
        }

        if (!dryRun && report.anyChanges()) {
            try {
                Files.writeString(syncDir.resolve(REPORT_FILE), report.render());
            } catch (Exception ignored) {
                // The report file is a convenience; failing to write it must not break sync.
            }
        }

        return report;
    }

    private static void processFile(Managed managed, Path modDir, Path baselineDir, Path syncDir,
                                    ConfigUpdateMode mode, boolean backup, Set<String> frozen,
                                    boolean dryRun, SyncReport report) {
        String file = managed.file();
        Path live = modDir.resolve(file);

        String theirs = readBundled(file);
        if (theirs == null) {
            YupLog.LOGGER.warn("[ConfigSync] No bundled default for {}, skipping", file);
            return;
        }

        // First run / fresh install: extract the default so there is something to merge against —
        // unless the file is hidden (#68), in which case it is deliberately kept out of the folder
        // and its bundled default applies at load time (via YupConfigFiles.readConfigContent).
        if (!Files.exists(live)) {
            if (!isFileShown(file)) {
                if (dryRun) {
                    report.notes.add(file + ": hidden by default (not created; its bundled default still "
                            + "applies). Add it to show_files to edit it.");
                }
                return;
            }
            if (dryRun) {
                report.notes.add(file + ": would be created from the bundled default");
                return;
            }
            try {
                Files.createDirectories(live.getParent());
                writeAtomically(live, theirs);
                YupLog.LOGGER.info("[ConfigSync] Extracted default {}", file);
            } catch (Exception e) {
                YupLog.LOGGER.error("[ConfigSync] Failed to extract {}", file, e);
                return;
            }
        }

        boolean isFrozen = frozen.contains(file.toLowerCase(Locale.ROOT));
        if (isFrozen || mode == ConfigUpdateMode.OFF) {
            // Do NOT advance the baseline — that lets a later re-enable replay everything since.
            report.skipped.add(file + (isFrozen ? " (frozen)" : " (auto-update off)"));
            return;
        }

        // OVERWRITE: replace the admin's file wholesale with the bundled default (backing it up first).
        if (mode == ConfigUpdateMode.OVERWRITE) {
            String current = readFile(live);
            if (current == null || !current.equals(theirs)) {
                report.overwritten.add(file);
                if (!dryRun) {
                    if (backup) backup(live, syncDir, file);
                    try {
                        writeAtomically(live, theirs);
                        YupLog.LOGGER.info("[ConfigSync] Overwrote {} with the bundled default", file);
                    } catch (Exception e) {
                        YupLog.LOGGER.error("[ConfigSync] Failed to overwrite {}", file, e);
                        return;
                    }
                }
            }
            if (!dryRun) {
                try {
                    Files.writeString(baselineDir.resolve(file), theirs);
                } catch (Exception e) {
                    YupLog.LOGGER.error("[ConfigSync] Failed to update baseline for {}", file, e);
                }
            }
            return;
        }

        String mine = readFile(live);
        if (mine == null) return;

        try {
            JsonParser.parseString(mine);
        } catch (JsonSyntaxException e) {
            YupLog.LOGGER.error("[ConfigSync] {} is not valid JSON; skipping (fix it or delete it to "
                    + "regenerate the default). {}", file, e.getMessage());
            report.skipped.add(file + " (invalid JSON — left untouched)");
            return;
        }

        Path snapshot = baselineDir.resolve(file);
        String base = Files.exists(snapshot) ? readFile(snapshot) : null;

        ConfigMergers.Outcome outcome = switch (managed.strategy()) {
            case ARRAY_HEAD -> ConfigMergers.mergeStringArray(base, mine, theirs, ConfigMergers::keyHead);
            // Variant keys sort the flags, matching how the loaders key entries, so an admin entry with its
            // flags in a different order still counts as the same entry as the bundled one.
            case ARRAY_ALL_BUT_LAST -> ConfigMergers.mergeStringArray(base, mine, theirs, ConfigMergers::keyVariantAllButLast);
            case ARRAY_WHOLE -> ConfigMergers.mergeStringArray(base, mine, theirs, ConfigMergers::keyVariantWhole);
            case JSON_OBJECT -> ConfigMergers.mergeJsonObject(base, mine, theirs);
            case JSON_GROUPS -> ConfigMergers.mergeLootGroups(base, mine, theirs);
        };

        if (outcome.changed()) {
            report.added.put(file, outcome.added());
            report.updated.put(file, outcome.updated());

            if (!dryRun) {
                if (backup) backup(live, syncDir, file);
                try {
                    writeAtomically(live, outcome.content());
                    YupLog.LOGGER.info("[ConfigSync] Updated {} (+{} new, ~{} changed)",
                            file, outcome.added().size(), outcome.updated().size());
                } catch (Exception e) {
                    YupLog.LOGGER.error("[ConfigSync] Failed to write {}", file, e);
                    return;
                }
            }
        }

        // Advance the baseline to the current bundled default (real apply only). Done even when
        // nothing changed so fresh installs establish a baseline for future diffs.
        if (!dryRun) {
            try {
                Files.writeString(snapshot, theirs);
            } catch (Exception e) {
                YupLog.LOGGER.error("[ConfigSync] Failed to update baseline for {}", file, e);
            }
        }
    }

    /** What {@link #resetToDefault} did. */
    public enum ResetResult { RESET, CREATED, HIDDEN, FAILED }

    /**
     * Replaces one managed file with its bundled default, backing up the current file first, and
     * records the default as the new merge baseline. A hidden file that doesn't exist is left out
     * (its bundled default already applies).
     */
    public static ResetResult resetToDefault(Path serverDir, String file) {
        String bundled = readBundled(file);
        if (bundled == null) return ResetResult.FAILED;
        Path modDir = serverDir.resolve("config").resolve("yup");
        Path live = modDir.resolve(file);
        Path syncDir = modDir.resolve(SYNC_DIR);
        boolean existed = Files.exists(live);
        if (!existed && !isFileShown(file)) return ResetResult.HIDDEN;
        try {
            if (existed && !backup(live, syncDir, file)) return ResetResult.FAILED;
            Files.createDirectories(modDir);
            writeAtomically(live, bundled);
            Path baselineDir = syncDir.resolve(BASELINE_DIR);
            Files.createDirectories(baselineDir);
            writeAtomically(baselineDir.resolve(file), bundled);
            YupLog.LOGGER.info("[ConfigSync] Reset {} to the bundled default", file);
            return existed ? ResetResult.RESET : ResetResult.CREATED;
        } catch (Exception e) {
            YupLog.LOGGER.error("[ConfigSync] Failed to reset {}", file, e);
            return ResetResult.FAILED;
        }
    }

    /** Copies the live file into {@code .sync/backups/}; returns whether it worked. */
    private static boolean backup(Path live, Path syncDir, String file) {
        try {
            Path dir = syncDir.resolve(BACKUP_DIR);
            Files.createDirectories(dir);
            // Millisecond resolution so two syncs in the same second don't overwrite each other's backup.
            String ts = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS").format(new Date());
            Files.copy(live, dir.resolve(file + "." + ts + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            YupLog.LOGGER.warn("[ConfigSync] Backup failed for {}", file, e);
            return false;
        }
    }

    /**
     * Writes through a temporary file and a move, so a crash mid-write never leaves a half-written
     * config behind. Falls back to a plain replace where the file system can't move atomically.
     */
    private static void writeAtomically(Path target, String content) throws java.io.IOException {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(temp, content);
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String readBundled(String file) {
        try (InputStream is = ConfigSync.class.getResourceAsStream("/assets/yup/" + file)) {
            if (is == null) return null;
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            YupLog.LOGGER.error("[ConfigSync] Failed to read bundled default for {}", file, e);
            return null;
        }
    }

    private static String readFile(Path path) {
        try {
            return Files.readString(path);
        } catch (Exception e) {
            YupLog.LOGGER.error("[ConfigSync] Could not read {}", path, e);
            return null;
        }
    }

    /** Accumulates what a sync pass did (or would do, for a dry run) for logging and commands. */
    public static final class SyncReport {

        public final boolean dryRun;
        /** file → entries added (insertion-ordered). */
        public final Map<String, List<String>> added = new LinkedHashMap<>();
        /** file → entries updated to a new default. */
        public final Map<String, List<String>> updated = new LinkedHashMap<>();
        /** Files replaced wholesale by the bundled default (overwrite mode). */
        public final List<String> overwritten = new ArrayList<>();
        /** Human-readable notes about files skipped (frozen, auto-update off, invalid JSON). */
        public final List<String> skipped = new ArrayList<>();
        /** Other notes (e.g. a file that would be created on a dry run). */
        public final List<String> notes = new ArrayList<>();

        SyncReport(boolean dryRun) {
            this.dryRun = dryRun;
        }

        public boolean anyChanges() {
            return totalAdded() > 0 || totalUpdated() > 0 || !overwritten.isEmpty();
        }

        public int totalAdded() {
            int n = 0;
            for (List<String> v : added.values()) n += v.size();
            return n;
        }

        public int totalUpdated() {
            int n = 0;
            for (List<String> v : updated.values()) n += v.size();
            return n;
        }

        public String render() {
            StringBuilder sb = new StringBuilder();
            sb.append("YUP config sync — ")
                    .append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()))
                    .append(dryRun ? " (preview)\n" : "\n");
            sb.append("Added ").append(totalAdded()).append(" entr").append(totalAdded() == 1 ? "y" : "ies")
                    .append(", updated ").append(totalUpdated());
            if (!overwritten.isEmpty()) sb.append(", overwrote ").append(overwritten.size()).append(" file(s)");
            sb.append(".\n");

            for (String file : added.keySet()) {
                List<String> a = added.getOrDefault(file, List.of());
                List<String> u = updated.getOrDefault(file, List.of());
                if (a.isEmpty() && u.isEmpty()) continue;
                sb.append('\n').append(file).append(":\n");
                for (String e : a) sb.append("  + ").append(e).append('\n');
                for (String e : u) sb.append("  ~ ").append(e).append('\n');
            }

            if (!overwritten.isEmpty()) {
                sb.append("\nOverwritten with bundled defaults:\n");
                for (String f : overwritten) sb.append("  ! ").append(f).append('\n');
            }

            if (!skipped.isEmpty()) {
                sb.append("\nSkipped:\n");
                for (String s : skipped) sb.append("  - ").append(s).append('\n');
            }
            if (!notes.isEmpty()) {
                sb.append("\nNotes:\n");
                for (String s : notes) sb.append("  - ").append(s).append('\n');
            }
            return sb.toString();
        }
    }
}
