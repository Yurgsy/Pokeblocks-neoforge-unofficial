package net.yurgsy.yup.config;

import net.yurgsy.yup.YupLog;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.plush.ModelFlag;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Pattern;

public class YupConfig {

	// [creative] — controls visibility of unfinished content in the creative menu.
	private static boolean showIncompleteItems = false;

	// [resourcepack]
	private static boolean kickOnDecline = false;
	private static boolean includeBuiltinAssets = true;
	private static boolean deltaServing = true;
	// How the custom pack reaches clients, and the knobs each distribution mode needs.
	private static PackDistribution packDistribution = PackDistribution.SELF_HOST;
	private static String remotePackUrl = "";
	private static String remotePackSha1 = "";
	private static String selfHostAddress = "";
	/** TCP port of the self-hosted pack server; 0 = any free port, chosen at startup. */
	private static int selfHostPort = 0;

	// [loot]
	private static final float DEFAULT_LOOT_DROP_CHANCE = 0.33f;
	private static float lootDropChance = DEFAULT_LOOT_DROP_CHANCE;
	private static final Set<ResourceLocation> lootTables = new HashSet<>();
	private static final List<Pattern> lootTableWildcards = new ArrayList<>();
	private static final Set<ModelFlag> excludedLootFlags = EnumSet.noneOf(ModelFlag.class);
	private static final Set<String> excludedLootPlushes = new LinkedHashSet<>();

	// [config_sync] — controls how the bundled default JSON configs are updated into the server's
	// files on update, and which of them are written to the config folder at all (see ConfigSync).
	private static ConfigUpdateMode configUpdateMode = ConfigUpdateMode.MERGE;
	private static boolean configBackupBeforeUpdate = true;
	private static final Set<String> frozenConfigFiles = new LinkedHashSet<>();
	// #68 — per-file visibility overrides. show = force-create a hidden-by-default file so it can be
	// edited; hide = keep a shown-by-default file out of the folder (its bundled default still applies).
	private static final Set<String> shownConfigFiles = new LinkedHashSet<>();
	private static final Set<String> hiddenConfigFiles = new LinkedHashSet<>();

	private static Path configPath;

	/**
	 * Whether items flagged as incomplete (see {@link net.yurgsy.yup.item.IncompleteFeatureItem})
	 * are shown in the creative menu. Defaults to {@code false} so unfinished features stay hidden.
	 */
	public static boolean isShowIncompleteItems() {
		return showIncompleteItems;
	}

	public static boolean isKickOnDecline() {
		return kickOnDecline;
	}

	/**
	 * Whether the served pack also bundles the mod's own built-in doll/decoration assets, so
	 * clients running an older Pokeblocks than the server still receive (and can render) dolls that
	 * were added to the mod after their version. See the {@code include_builtin_assets} config comment.
	 */
	public static boolean isIncludeBuiltinAssets() {
		return includeBuiltinAssets;
	}

	/**
	 * Whether joins negotiate a per-client DELTA pack (only the entries the client can't resolve
	 * locally) instead of always pushing the full pack. Requires self-host distribution and a
	 * delta-capable client; everything else falls back to the full pack automatically.
	 */
	public static boolean isDeltaServing() {
		return deltaServing;
	}

	/** How the custom resource pack is distributed to clients: self-hosted (default) or an admin remote URL. */
	public static PackDistribution getPackDistribution() {
		return packDistribution;
	}

	/** The admin-provided pack URL used when {@link #getPackDistribution()} is {@link PackDistribution#REMOTE_URL}. */
	public static String getRemotePackUrl() {
		return remotePackUrl;
	}

	/** Optional SHA-1 of the remote pack; when blank the locally-built pack's hash is used instead. */
	public static String getRemotePackSha1() {
		return remotePackSha1;
	}

	/** Optional host/IP to advertise in the self-hosted pack URL (e.g. a public address); blank = auto-detect. */
	public static String getSelfHostAddress() {
		return selfHostAddress;
	}

	/** TCP port the self-hosted pack server listens on; 0 means any free port. */
	public static int getSelfHostPort() {
		return selfHostPort;
	}

	public static float getLootDropChance() {
		return lootDropChance;
	}

	public static Set<ResourceLocation> getLootTables() {
		return lootTables;
	}

	public static List<Pattern> getLootTableWildcards() {
		return lootTableWildcards;
	}

	public static Set<ModelFlag> getExcludedLootFlags() {
		return excludedLootFlags;
	}

	public static Set<String> getExcludedLootPlushes() {
		return excludedLootPlushes;
	}

	/** How bundled default configs are applied on startup: {@code merge}, {@code overwrite}, or {@code off}. */
	public static ConfigUpdateMode getConfigUpdateMode() {
		return configUpdateMode;
	}

	/**
	 * Convenience: whether any automatic updating happens at all (i.e. the mode is not
	 * {@link ConfigUpdateMode#OFF}). Retained for callers that only care about on/off.
	 */
	public static boolean isConfigAutoUpdate() {
		return configUpdateMode != ConfigUpdateMode.OFF;
	}

	/** Whether a timestamped backup is taken before a config file is rewritten by a sync. */
	public static boolean isConfigBackupBeforeUpdate() {
		return configBackupBeforeUpdate;
	}

	/** File names (e.g. {@code "plush_rarity.json"}) that should never be auto-updated. */
	public static Set<String> getFrozenConfigFiles() {
		return frozenConfigFiles;
	}

	/** Files hidden by default that the admin has opted to have written to the config folder (#68). */
	public static Set<String> getShownConfigFiles() {
		return shownConfigFiles;
	}

	/** Files shown by default that the admin has opted to keep out of the config folder (#68). */
	public static Set<String> getHiddenConfigFiles() {
		return hiddenConfigFiles;
	}

	public static void initialize(Path serverDir) {
		configPath = serverDir.resolve("config").resolve("yup").resolve("config.toml");

		try {
			Files.createDirectories(configPath.getParent());

			if (!Files.exists(configPath)) {
				writeDefaults();
				YupLog.LOGGER.info("Created default config.toml at {}", configPath);
			} else {
				patchMissingKeys();
			}
		} catch (Exception e) {
			YupLog.LOGGER.error("Failed to create config.toml", e);
		}

		reload();
	}

	public static void reload() {
		// Reset to defaults
		showIncompleteItems = false;
		kickOnDecline = false;
		includeBuiltinAssets = true;
		deltaServing = true;
		packDistribution = PackDistribution.SELF_HOST;
		remotePackUrl = "";
		remotePackSha1 = "";
		selfHostAddress = "";
		selfHostPort = 0;
		lootDropChance = DEFAULT_LOOT_DROP_CHANCE;
		lootTables.clear();
		lootTableWildcards.clear();
		excludedLootFlags.clear();
		excludedLootFlags.add(ModelFlag.GIGANTIC);
		excludedLootPlushes.clear();
		configUpdateMode = ConfigUpdateMode.MERGE;
		configBackupBeforeUpdate = true;
		frozenConfigFiles.clear();
		shownConfigFiles.clear();
		hiddenConfigFiles.clear();

		if (configPath == null || !Files.exists(configPath)) return;

		try {
			String currentCategory = "";
			List<String> lines = Files.readAllLines(configPath);

			for (int i = 0; i < lines.size(); i++) {
				String rawLine = lines.get(i);
				String line = rawLine.trim();

				if (line.isEmpty() || line.startsWith("#")) continue;

				if (line.startsWith("[") && line.endsWith("]")) {
					currentCategory = line.substring(1, line.length() - 1).trim().toLowerCase(Locale.ROOT);
					continue;
				}

				int eqIndex = line.indexOf('=');
				if (eqIndex < 0) continue;

				String key = line.substring(0, eqIndex).trim().toLowerCase(Locale.ROOT);
				String value = line.substring(eqIndex + 1).trim();

				value = stripComment(value);

				switch (currentCategory) {
					case "creative" -> {
						if (key.equals("show_incomplete_items")) {
							showIncompleteItems = parseBoolean(value, false);
						}
					}
					case "resourcepack" -> {
						switch (key) {
							case "kick_on_decline" -> kickOnDecline = parseBoolean(value, false);
							case "include_builtin_assets" -> includeBuiltinAssets = parseBoolean(value, true);
							case "delta_serving" -> deltaServing = parseBoolean(value, true);
							case "distribution" -> packDistribution = PackDistribution.parse(unquote(value), PackDistribution.SELF_HOST);
							case "remote_url" -> remotePackUrl = unquote(value);
							case "remote_sha1" -> remotePackSha1 = unquote(value);
							case "self_host_address" -> selfHostAddress = unquote(value);
							case "self_host_port" -> selfHostPort = parsePort(value);
						}
					}
					case "loot" -> {
						switch (key) {
							case "loot_tables" -> i = parseLootTableList(lines, i, value);
							case "excluded_flags" -> i = parseExcludedFlagsList(lines, i, value);
							case "excluded_plushes" -> i = parseExcludedPlushesList(lines, i, value);
							case "drop_chance" -> lootDropChance = parseDropChance(value);
						}
					}
					case "config_sync" -> {
						switch (key) {
							case "auto_update_configs" -> configUpdateMode = ConfigUpdateMode.parse(value, ConfigUpdateMode.MERGE);
							case "backup_before_update" -> configBackupBeforeUpdate = parseBoolean(value, true);
							case "frozen_files" -> i = parseStringFileList(lines, i, value, frozenConfigFiles);
							case "show_files" -> i = parseStringFileList(lines, i, value, shownConfigFiles);
							case "hide_files" -> i = parseStringFileList(lines, i, value, hiddenConfigFiles);
						}
					}
				}
			}

			YupLog.LOGGER.debug("Loaded config: kick_on_decline={}, include_builtin_assets={}, "
					+ "pack_distribution={}, remote_url_set={}, self_host_address={}, drop_chance={}, "
					+ "loot_tables={}, loot_table_wildcards={}, excluded_flags={}, excluded_plushes={}, "
					+ "config_update_mode={}, config_backup={}, frozen_config_files={}, shown_config_files={}, hidden_config_files={}",
					kickOnDecline, includeBuiltinAssets, packDistribution.token(), !remotePackUrl.isBlank(),
					selfHostAddress.isBlank() ? "(auto)" : selfHostAddress, lootDropChance, lootTables, lootTableWildcards.size(),
					excludedLootFlags, excludedLootPlushes, configUpdateMode, configBackupBeforeUpdate, frozenConfigFiles,
					shownConfigFiles, hiddenConfigFiles);

		} catch (Exception e) {
			YupLog.LOGGER.error("Failed to load config.toml", e);
		}
	}

	/**
	 * Defines every config key, its category, comment, and default value.
	 * Order matters — keys are appended in this order within their category.
	 */
	private record KeyDef(String category, String key, String comment, String defaultValue) {}

	private static final List<KeyDef> ALL_KEYS = List.of(
			new KeyDef("config_sync", "auto_update_configs",
					"""
					# How YUP updates its bundled config & override files (plush_rarity.json,
					# rarity_weights.json, loot_groups.json, etc.) when the mod itself updates:
					#   merge     = (default, recommended) pull in new and changed defaults, but KEEP your
					#               own custom entries and your deletions. Non-destructive.
					#   overwrite = replace these files with the mod's defaults on startup, DISCARDING your
					#               edits. A timestamped backup is taken first (see backup_before_update).
					#   off       = never touch your files automatically; pull updates yourself afterwards
					#               with "/yup config sync".""",
					"merge"),
			new KeyDef("config_sync", "backup_before_update",
					"# Take a timestamped backup (in config/yup/.sync/backups/) before a merge or overwrite rewrites a file.",
					"true"),
			new KeyDef("config_sync", "frozen_files",
					"""
					# Individual config files to exclude from auto-update (merge or overwrite) while the rest keep updating.
					# Use this for a file you have heavily customized. Example: ["plush_rarity.json"].
					# Run "/yup config status" to preview pending changes, "/yup config sync" to apply.""",
					"""
					[
					]"""),
			new KeyDef("config_sync", "show_files",
					"""
					# Config files that are hidden by default but that you want written into this folder so you
					# can edit them. To reduce clutter, YUP keeps niche files tied to hardcoded values out
					# of the folder by default (e.g. rarity_acquisition_divisors.json, ignored_rarity_flags.json) —
					# their bundled defaults still apply. List a file here to have it created for editing.
					# Example: ["rarity_acquisition_divisors.json"].""",
					"""
					[
					]"""),
			new KeyDef("config_sync", "hide_files",
					"""
					# Config files to keep OUT of this folder even though they are shown by default. Their bundled
					# defaults still apply; this only removes clutter. An already-existing file is left in place.
					# Example: ["loot_groups.json"].""",
					"""
					[
					]"""),
			new KeyDef("creative", "show_incomplete_items",
					"""
					# Whether items whose feature is still unfinished appear in the creative menu. When false
					# (default) they are hidden. When true they show up but carry a tooltip warning that the
					# feature may not be fully working.""",
					"false"),
			new KeyDef("resourcepack", "kick_on_decline",
					"""
					# Whether to kick players who decline the custom YUP resource pack, or whose download fails.
					# Off by default: players without the pack still play, but custom plushes show as the
					# placeholder plush for them.""",
					"false"),
			new KeyDef("resourcepack", "include_builtin_assets",
					"""
					# Whether the served pack also bundles the plush/decoration assets that ship inside
					# the YUP mod itself, in addition to any admin-added custom assets. With this on
					# (default), players whose YUP is OLDER than the server's still see plushes added by a
					# newer mod update - the server supplies the missing models/textures via the pack, so client
					# updates are optional for releases that only add plushes. (Updates that add new blocks, items
					# or features still require a matching client update.) With this off, only admin custom
					# assets are served, and players need the server's mod version to see newly added plushes.""",
					"true"),
			new KeyDef("resourcepack", "delta_serving",
					"""
					# Whether joining players with a delta-capable YUP negotiate a SMALL per-player pack
					# holding only what their install is missing (new plushes, admin custom assets, the server's
					# rarity/name overrides) instead of downloading the full pack. Players whose game can't
					# negotiate (older mod versions) automatically get the full pack instead. Only applies when
					# distribution = self_host; remote_url always advertises the full remote zip.""",
					"true"),
			new KeyDef("resourcepack", "distribution",
					"""
					# How the custom resource pack is delivered to players:
					#   self_host  = (default) YUP serves the pack from a small built-in web server and
					#                tells clients where to download it. Works out of the box in singleplayer and
					#                for worlds opened to LAN. For a PUBLIC server, also set self_host_address and
					#                self_host_port below, and forward that port (TCP) on your router/firewall.
					#   remote_url = advertise your own remote_url instead of self-hosting (e.g. a CDN or web host).
					#                Set remote_url (and ideally remote_sha1) below.""",
					"self_host"),
			new KeyDef("resourcepack", "self_host_address",
					"""
					# Host or IP advertised in the self-hosted download URL. Leave blank to auto-detect
					# (server-ip from server.properties, else a LAN address). Set this to your server's public
					# address/domain so off-LAN players can download the pack. Only used when distribution = self_host.""",
					"\"\""),
			new KeyDef("resourcepack", "self_host_port",
					"""
					# TCP port the self-hosted pack server listens on. 0 (default) picks a free port at every start,
					# which is fine for singleplayer and LAN. For a public server, set a fixed port (e.g. 25580)
					# and forward it, so players outside your network can download the pack.""",
					"0"),
			new KeyDef("resourcepack", "remote_url",
					"""
					# Direct download URL of the pack .zip when distribution = remote_url
					# (e.g. "https://cdn.example.com/yup_pack.zip"). Ignored when self-hosting.""",
					"\"\""),
			new KeyDef("resourcepack", "remote_sha1",
					"""
					# SHA-1 hash of the file at remote_url. Strongly recommended so clients can verify and cache
					# the download. If left blank, YUP uses the hash of the pack it built locally — in which
					# case you MUST upload that exact built zip to remote_url or clients will reject the download.""",
					"\"\""),
			new KeyDef("loot", "drop_chance",
					"# Chance (0.0 to 1.0) that a Plush appears in a configured loot chest.",
					"0.33f"),
			new KeyDef("loot", "loot_tables",
					"""
					# Loot tables that YUP items can be injected into.
					# Use the full namespaced loot table ID (e.g. "minecraft:chests/simple_dungeon").""",
					"""
					[
					  "minecraft:chests/end_city_treasure",
					  "minecraft:chests/simple_dungeon",
					  "minecraft:chests/village/village_weaponsmith",
					  "minecraft:chests/village/village_toolsmith",
					  "minecraft:chests/village/village_armorer",
					  "minecraft:chests/village/village_cartographer",
					  "minecraft:chests/village/village_mason",
					  "minecraft:chests/village/village_shepherd",
					  "minecraft:chests/village/village_butcher",
					  "minecraft:chests/village/village_fletcher",
					  "minecraft:chests/village/village_fisher",
					  "minecraft:chests/village/village_tannery",
					  "minecraft:chests/village/village_temple",
					  "minecraft:chests/village/village_desert_house",
					  "minecraft:chests/village/village_plains_house",
					  "minecraft:chests/village/village_taiga_house",
					  "minecraft:chests/village/village_snowy_house",
					  "minecraft:chests/village/village_savanna_house",
					  "minecraft:chests/abandoned_mineshaft",
					  "minecraft:chests/nether_bridge",
					  "minecraft:chests/stronghold_library",
					  "minecraft:chests/stronghold_crossing",
					  "minecraft:chests/stronghold_corridor",
					  "minecraft:chests/desert_pyramid",
					  "minecraft:chests/jungle_temple",
					  "minecraft:chests/igloo_chest",
					  "minecraft:chests/woodland_mansion",
					  "minecraft:chests/pillager_outpost",
					  "minecraft:chests/bastion_treasure",
					  "minecraft:chests/bastion_other",
					  "minecraft:chests/bastion_bridge",
					  "minecraft:chests/bastion_hoglin_stable",
					  "minecraft:chests/ancient_city",
					  "minecraft:chests/ancient_city_ice_box"
					]"""),
			new KeyDef("loot", "excluded_flags",
					"""
					# Model flags to exclude from loot table drops.
					# Plushes with any of these flags will never appear in loot.""",
					"""
					[
					  "gigantic",
					  "noice"
					]"""),
			new KeyDef("loot", "excluded_plushes",
					"""
					# Specific plush IDs to exclude from loot table drops, regardless of their rarity.
					# Format: "id" to exclude all variants, or "id flag1 flag2" for a specific variant.
					# Example: "placeholder" excludes all placeholder variants; "placeholder shiny" excludes only the shiny one.""",
					"""
					[
					  "placeholder"
					]""")
	);

	/** Every config key (see {@link #ALL_KEYS}). */
	private static List<KeyDef> allKeys() {
		return ALL_KEYS;
	}

	/**
	 * Reads the existing config, detects missing keys and categories,
	 * and appends them with their default values and comments.
	 */
	private static void patchMissingKeys() {
		try {
			List<String> lines = new ArrayList<>(Files.readAllLines(configPath));

			// Collect existing keys per category from the file
			Map<String, Set<String>> existingKeys = new HashMap<>();
			String currentCategory = "";

			for (String rawLine : lines) {
				String line = rawLine.trim();
				if (line.startsWith("[") && line.endsWith("]")) {
					currentCategory = line.substring(1, line.length() - 1).trim().toLowerCase(Locale.ROOT);
					existingKeys.computeIfAbsent(currentCategory, k -> new HashSet<>());
					continue;
				}
				int eqIndex = line.indexOf('=');
				if (eqIndex > 0 && !line.startsWith("#")) {
					String key = line.substring(0, eqIndex).trim().toLowerCase(Locale.ROOT);
					existingKeys.computeIfAbsent(currentCategory, k -> new HashSet<>()).add(key);
				}
			}

			boolean modified = false;

			for (KeyDef def : allKeys()) {
				Set<String> keys = existingKeys.get(def.category());
				if (keys != null && keys.contains(def.key())) continue;

				// Category might not exist yet
				if (!existingKeys.containsKey(def.category())) {
					lines.add("");
					lines.add("[" + def.category() + "]");
					existingKeys.put(def.category(), new HashSet<>());
				}

				// Find the end of the category section to insert the new key
				int insertIndex = findCategoryEnd(lines, def.category());

				List<String> toInsert = new ArrayList<>();
				toInsert.add(""); // blank line before comment
				for (String commentLine : def.comment().split("\n")) {
					toInsert.add(commentLine);
				}
				toInsert.add(def.key() + " = " + def.defaultValue());

				lines.addAll(insertIndex, toInsert);
				existingKeys.get(def.category()).add(def.key());
				modified = true;

				YupLog.LOGGER.info("Added missing config key: [{}] {}", def.category(), def.key());
			}

			if (modified) {
				Files.write(configPath, lines);
			}

		} catch (Exception e) {
			YupLog.LOGGER.error("Failed to patch config.toml", e);
		}
	}

	/**
	 * Finds the line index where new keys should be inserted for a category.
	 * This is the line before the next category header, or the end of the file.
	 */
	private static int findCategoryEnd(List<String> lines, String category) {
		boolean inCategory = false;

		for (int i = 0; i < lines.size(); i++) {
			String line = lines.get(i).trim();

			if (line.startsWith("[") && line.endsWith("]")) {
				String cat = line.substring(1, line.length() - 1).trim().toLowerCase(Locale.ROOT);
				if (cat.equals(category)) {
					inCategory = true;
					continue;
				} else if (inCategory) {
					// Found the next category — insert before it
					return i;
				}
			}
		}

		// Category is the last one (or only one), insert at end
		return lines.size();
	}

	private static int parseLootTableList(List<String> lines, int startIndex, String firstLineValue) {
		List<String> entries = new ArrayList<>();
		int i = readStringArray(lines, startIndex, firstLineValue, entries);
		for (String entry : entries) {
			if (entry.contains("*")) {
				lootTableWildcards.add(globToPattern(entry));
			} else {
				ResourceLocation id = ResourceLocation.tryParse(entry);
				if (id != null) {
					lootTables.add(id);
				} else {
					YupLog.LOGGER.warn("[config] config.toml: skipped loot_tables entry \"{}\": not a valid loot table id", entry);
				}
			}
		}
		return i;
	}

	private static int parseExcludedFlagsList(List<String> lines, int startIndex, String firstLineValue) {
		List<String> entries = new ArrayList<>();
		int i = readStringArray(lines, startIndex, firstLineValue, entries);
		excludedLootFlags.clear();
		for (String entry : entries) {
			ModelFlag flag = ModelFlag.fromTagName(entry);
			if (flag != null) {
				excludedLootFlags.add(flag);
			} else {
				YupLog.LOGGER.warn("[config] config.toml: skipped excluded_flags entry \"{}\": not a flag (flags: {})",
						entry, ModelFlag.allTagNames());
			}
		}
		return i;
	}

	private static int parseExcludedPlushesList(List<String> lines, int startIndex, String firstLineValue) {
		List<String> entries = new ArrayList<>();
		int i = readStringArray(lines, startIndex, firstLineValue, entries);
		excludedLootPlushes.clear();
		for (String entry : entries) {
			// "id" excludes every variant; "id flag ..." excludes that exact variant.
			String[] words = entry.toLowerCase(Locale.ROOT).split("\\s+");
			Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
			String unknown = null;
			for (int j = 1; j < words.length; j++) {
				ModelFlag flag = ModelFlag.fromTagName(words[j]);
				if (flag == null) {
					unknown = words[j];
					break;
				}
				flags.add(flag);
			}
			if (unknown != null) {
				// A mistyped flag must not turn the entry into "every variant of this plush".
				YupLog.LOGGER.warn("[config] config.toml: skipped excluded_plushes entry \"{}\": '{}' is not a flag "
						+ "(flags: {})", entry, unknown, ModelFlag.allTagNames());
				continue;
			}
			excludedLootPlushes.add(PlushRarityOverrides.buildKey(words[0], flags));
		}
		return i;
	}

	/** Parses a (possibly multi-line) string array of file names into {@code target}, lower-cased. */
	private static int parseStringFileList(List<String> lines, int startIndex, String firstLineValue, Set<String> target) {
		List<String> entries = new ArrayList<>();
		int i = readStringArray(lines, startIndex, firstLineValue, entries);
		target.clear();
		for (String entry : entries) target.add(entry.toLowerCase(Locale.ROOT));
		return i;
	}

	/**
	 * Reads a TOML array of strings that may span several lines, starting with {@code firstLineValue}
	 * (the text after {@code =}, comment already stripped). Entries may be quoted ({@code "a"} or
	 * {@code 'a'}) or bare; {@code #} comments outside quotes and blank entries are ignored. Adds the
	 * trimmed entries to {@code out} and returns the index of the array's last line.
	 */
	static int readStringArray(List<String> lines, int startIndex, String firstLineValue, List<String> out) {
		StringBuilder text = new StringBuilder(firstLineValue);
		int i = startIndex;
		while (!closesArray(text) && i + 1 < lines.size()) {
			i++;
			text.append('\n').append(stripComment(lines.get(i)));
		}

		int open = text.indexOf("[");
		if (open < 0) return i;
		StringBuilder current = new StringBuilder();
		char quote = 0;
		for (int k = open + 1; k < text.length(); k++) {
			char c = text.charAt(k);
			if (quote != 0) {
				if (c == '\\' && quote == '"' && k + 1 < text.length()) {
					current.append(text.charAt(++k));
				} else if (c == quote) {
					quote = 0;
				} else {
					current.append(c);
				}
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == ',' || c == ']' || c == '\n') {
				String entry = current.toString().trim();
				if (!entry.isEmpty()) out.add(entry);
				current.setLength(0);
				if (c == ']') break;
			} else {
				current.append(c);
			}
		}
		return i;
	}

	/** Whether {@code text} contains a {@code ]} outside quotes. */
	private static boolean closesArray(CharSequence text) {
		char quote = 0;
		for (int k = 0; k < text.length(); k++) {
			char c = text.charAt(k);
			if (quote != 0) {
				if (c == '\\' && quote == '"') k++;
				else if (c == quote) quote = 0;
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == ']') {
				return true;
			}
		}
		return false;
	}

	/** {@code line} without a trailing {@code #} comment; a {@code #} inside quotes is kept. Trimmed. */
	static String stripComment(String line) {
		char quote = 0;
		for (int k = 0; k < line.length(); k++) {
			char c = line.charAt(k);
			if (quote != 0) {
				if (c == '\\' && quote == '"') k++;
				else if (c == quote) quote = 0;
			} else if (c == '"' || c == '\'') {
				quote = c;
			} else if (c == '#') {
				return line.substring(0, k).trim();
			}
		}
		return line.trim();
	}

	/**
	 * Returns true if this doll variant should be excluded from loot tables.
	 * A bare pokemon name (e.g. "placeholder") matches all variants of that pokemon;
	 * a name with flags (e.g. "placeholder shiny") matches only that exact variant.
	 */
	public static boolean isPlushExcludedFromLoot(String plush, Set<ModelFlag> flags) {
		// Bare pokemon name in the set means all variants of that pokemon are excluded.
		// Lowercase to match the canonical keys (buildKey lowercases) and LootGroup.containsPlush.
		if (excludedLootPlushes.contains(plush.toLowerCase(Locale.ROOT))) return true;
		// Check for an exact variant match using the canonical key
		return excludedLootPlushes.contains(PlushRarityOverrides.buildKey(plush, flags));
	}

	public static Pattern globToPattern(String glob) {
		StringBuilder regex = new StringBuilder("^");
		for (int i = 0; i < glob.length(); i++) {
			char c = glob.charAt(i);
			if (c == '*') {
				regex.append(".*");
			} else {
				regex.append(Pattern.quote(String.valueOf(c)));
			}
		}
		regex.append("$");
		return Pattern.compile(regex.toString());
	}

	private static void writeDefaults() throws IOException {
		StringBuilder sb = new StringBuilder();
		sb.append("# YUP! Unlimited Plushies! configuration\n");

		String lastCategory = "";
		for (KeyDef def : allKeys()) {
			if (!def.category().equals(lastCategory)) {
				sb.append("\n[").append(def.category()).append("]\n");
				lastCategory = def.category();
			}
			for (String commentLine : def.comment().split("\n")) {
				sb.append(commentLine).append("\n");
			}
			sb.append(def.key()).append(" = ").append(def.defaultValue()).append("\n");
		}

		Files.writeString(configPath, sb.toString());
	}

	/** Strips a single pair of surrounding single or double quotes from a TOML scalar string value. */
	private static String unquote(String value) {
		if (value == null) return "";
		String v = value.trim();
		if (v.length() >= 2) {
			char first = v.charAt(0);
			char last = v.charAt(v.length() - 1);
			if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
				return v.substring(1, v.length() - 1);
			}
		}
		return v;
	}

	/** A TCP port 0–65535 (0 = any free port); anything else logs a warning and gives 0. */
	static int parsePort(String value) {
		try {
			int port = Integer.parseInt(unquote(value));
			if (port >= 0 && port <= 65535) return port;
		} catch (NumberFormatException ignored) {
			// fall through to the warning
		}
		YupLog.LOGGER.warn("[resourcepack] self_host_port must be a number from 0 to 65535 (0 = any free port), "
				+ "got '{}'; using 0.", value);
		return 0;
	}

	/** {@code [loot] drop_chance}: a number from 0.0 to 1.0; anything else warns and uses the default. */
	private static float parseDropChance(String value) {
		try {
			float parsed = Float.parseFloat(unquote(value).replace("f", ""));
			if (parsed >= 0f && parsed <= 1f) return parsed;
		} catch (NumberFormatException ignored) {
			// fall through to the warning
		}
		YupLog.LOGGER.warn("[config] config.toml: drop_chance must be a number from 0.0 to 1.0, got '{}'; "
				+ "using {}", value, DEFAULT_LOOT_DROP_CHANCE);
		return DEFAULT_LOOT_DROP_CHANCE;
	}

	public static boolean parseBoolean(String value, boolean defaultValue) {
		value = value.trim().toLowerCase(Locale.ROOT);
		if (value.equals("true")) return true;
		if (value.equals("false")) return false;
		return defaultValue;
	}

	public static float parseFloat(String value, float defaultValue) {
		try {
			return Float.parseFloat(value);
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	/** Parses a strictly-positive finite float, falling back to the default for junk or non-positive values. */
	public static float parsePositiveFloat(String value, float defaultValue) {
		try {
			float parsed = Float.parseFloat(value.trim());
			return Float.isFinite(parsed) && parsed > 0f ? parsed : defaultValue;
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	/** Parses a strictly-positive int, falling back to the default for junk or non-positive values. */
	public static int parsePositiveInt(String value, int defaultValue) {
		try {
			int parsed = Integer.parseInt(value.trim());
			return parsed > 0 ? parsed : defaultValue;
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	/** Parses a non-negative int (0 allowed, e.g. to disable scaling), else the default. */
	public static int parseNonNegativeInt(String value, int defaultValue) {
		try {
			int parsed = Integer.parseInt(value.trim());
			return parsed >= 0 ? parsed : defaultValue;
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}
}