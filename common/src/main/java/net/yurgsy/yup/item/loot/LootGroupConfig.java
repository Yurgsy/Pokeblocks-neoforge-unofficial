package net.yurgsy.yup.item.loot;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.yurgsy.yup.config.ConfigProblems;
import net.yurgsy.yup.config.JsonConfigFile;
import net.yurgsy.yup.config.JsonConfigFormat;
import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.plush.ModelFlag;
import net.minecraft.resources.ResourceLocation;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Loads {@code loot_groups.json}, which routes specific plushes into their own loot pools injected only
 * into targeted loot tables (e.g. archaeology brushing loot). A plush assigned to a group is removed
 * from the default pool. A resource pack's copy replaces groups with the same name and adds new ones.
 */
public final class LootGroupConfig {

	/** The loaded groups, by top-level name (a tiered group expands to one {@link LootGroup} per tier). */
	public record Groups(Map<String, List<LootGroup>> byName, List<LootGroup> all) {
		static Groups of(Map<String, List<LootGroup>> byName) {
			List<LootGroup> all = new ArrayList<>();
			for (List<LootGroup> groups : byName.values()) all.addAll(groups);
			return new Groups(Collections.unmodifiableMap(new LinkedHashMap<>(byName)), List.copyOf(all));
		}
	}

	public static final Format FORMAT = new Format();

	public static final JsonConfigFile<Groups> FILE = new JsonConfigFile<>("loot_groups.json", FORMAT);

	private LootGroupConfig() {}

	/** Points the file at the server's config folder and loads it. Call during server startup. */
	public static void initialize(Path serverDir) {
		FILE.initialize(serverDir);
	}

	public static void reload() {
		FILE.reload();
	}

	/** Every loaded group, tiers expanded, in file order. Immutable. */
	public static List<LootGroup> getGroups() {
		return FILE.get().all();
	}

	/**
	 * The group a plush variant belongs to, or {@code null} if it isn't routed to any group (and so
	 * belongs in the default pool). First match wins.
	 */
	public static LootGroup groupForPlush(String plush, Set<ModelFlag> flags) {
		for (LootGroup group : getGroups()) {
			if (group.containsPlush(plush, flags)) return group;
		}
		return null;
	}

	/** The {@code loot_groups.json} format. */
	public static final class Format implements JsonConfigFormat<Groups> {

		@Override
		public Groups empty() {
			return Groups.of(Map.of());
		}

		@Override
		public Groups parse(String json, ConfigProblems problems) throws FormatException {
			JsonElement root;
			try {
				root = JsonParser.parseString(json);
			} catch (JsonParseException | StackOverflowError e) {
				throw new FormatException(JsonConfigFormat.invalidJson(e), e);
			}
			if (root == null || !root.isJsonObject()) {
				throw new FormatException("it must be a JSON object, like {\"groups\": {...}}");
			}
			JsonObject rootObj = root.getAsJsonObject();
			if (!rootObj.has("groups")) return empty();
			if (!rootObj.get("groups").isJsonObject()) {
				throw new FormatException("\"groups\" must be an object of named groups");
			}

			Map<String, List<LootGroup>> byName = new LinkedHashMap<>();
			for (Map.Entry<String, JsonElement> entry : rootObj.getAsJsonObject("groups").entrySet()) {
				String name = entry.getKey();
				if (!entry.getValue().isJsonObject()) {
					problems.skip("group " + name, "a group must be an object");
					continue;
				}
				List<LootGroup> groups = parseGroupEntry(name, entry.getValue().getAsJsonObject(), problems);
				if (!groups.isEmpty()) byName.put(name, groups);
			}
			return Groups.of(byName);
		}

		@Override
		public Groups merge(Groups base, Groups override) {
			Map<String, List<LootGroup>> merged = new LinkedHashMap<>(base.byName());
			merged.putAll(override.byName());
			return Groups.of(merged);
		}

		@Override
		public String describe(Groups value) {
			return value.byName().size() + " group(s)" + (value.byName().isEmpty() ? "" : ": "
					+ String.join(", ", value.byName().keySet()));
		}

		/**
		 * One entry under {@code groups}. A plain entry ({@code loot_tables} + {@code plushes}) yields one
		 * {@link LootGroup}. A tiered entry ({@code tiers: [...]}) yields one group per tier: this is how
		 * per-table rarity gating is written (common plushes in a tier for every table, rarer ones in a
		 * tier for the richer tables only). Tiers inherit the group's {@code drop_chance} unless they set
		 * their own.
		 */
		private static List<LootGroup> parseGroupEntry(String name, JsonObject obj, ConfigProblems problems) {
			if (!obj.has("tiers")) {
				LootGroup group = buildGroup(name, name, obj, null, problems);
				return group == null ? List.of() : List.of(group);
			}
			if (!obj.get("tiers").isJsonArray()) {
				problems.skip("group " + name, "\"tiers\" must be an array");
				return List.of();
			}

			Float groupDropChance = parseDropChance(name, obj, problems);
			List<LootGroup> tiers = new ArrayList<>();
			JsonArray tierArray = obj.getAsJsonArray("tiers");
			for (int i = 0; i < tierArray.size(); i++) {
				JsonElement tierEl = tierArray.get(i);
				if (!tierEl.isJsonObject()) {
					problems.skip("group " + name + " tier #" + i, "a tier must be an object");
					continue;
				}
				JsonObject tierObj = tierEl.getAsJsonObject();
				// The pool cache key must be unique: the tier's name, or its index.
				String tierLabel = tierObj.has("name") ? tierObj.get("name").getAsString() : String.valueOf(i);
				LootGroup tier = buildGroup(name + ":" + tierLabel, name, tierObj, groupDropChance, problems);
				if (tier != null) tiers.add(tier);
			}
			return tiers;
		}

		/**
		 * One {@link LootGroup} from its loot tables, plushes and optional drop chance, or {@code null}
		 * when it has no usable table or plush.
		 *
		 * @param cacheName           the unique pool cache key ({@code group} or {@code group:tier})
		 * @param groupName           the top-level group name, for messages
		 * @param inheritedDropChance the parent group's drop chance for a tier; {@code null} = global default
		 */
		private static LootGroup buildGroup(String cacheName, String groupName, JsonObject obj,
				Float inheritedDropChance, ConfigProblems problems) {
			Set<ResourceLocation> tables = new HashSet<>();
			List<Pattern> wildcards = new ArrayList<>();
			for (String raw : readStringArray(obj, "loot_tables")) {
				if (raw.contains("*")) {
					wildcards.add(YupConfig.globToPattern(raw));
				} else {
					ResourceLocation id = ResourceLocation.tryParse(raw);
					if (id != null) {
						tables.add(id);
					} else {
						problems.skip(raw, "not a valid loot table id (group " + cacheName + ")");
					}
				}
			}

			Set<String> plushKeys = new LinkedHashSet<>();
			for (String raw : readStringArray(obj, "plushes")) {
				String[] words = raw.trim().toLowerCase(Locale.ROOT).split("\\s+");
				Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
				String unknown = null;
				for (int i = 1; i < words.length; i++) {
					ModelFlag flag = ModelFlag.fromTagName(words[i]);
					if (flag == null) {
						unknown = words[i];
						break;
					}
					flags.add(flag);
				}
				if (unknown != null) {
					// A mistyped flag must not turn the entry into "every variant of this plush".
					problems.skip(raw, "'" + unknown + "' is not a flag (group " + cacheName + "; flags: "
							+ ModelFlag.allTagNames() + ")");
					continue;
				}
				plushKeys.add(PlushRarityOverrides.buildKey(words[0], flags));
			}

			if (tables.isEmpty() && wildcards.isEmpty()) {
				problems.skip("group " + cacheName, "it has no valid loot tables");
				return null;
			}
			if (plushKeys.isEmpty()) {
				problems.skip("group " + cacheName, "it has no plushes");
				return null;
			}

			// An explicit drop_chance here wins; otherwise inherit (a tier from its group), and null
			// falls back to the global default when the pool is built.
			Float ownDropChance = parseDropChance(groupName, obj, problems);
			Float dropChance = ownDropChance != null ? ownDropChance : inheritedDropChance;
			return new LootGroup(cacheName, Set.copyOf(tables), List.copyOf(wildcards), Set.copyOf(plushKeys), dropChance);
		}

		/** The optional {@code drop_chance} (0.0 to 1.0), or {@code null} (global default) when absent or invalid. */
		private static Float parseDropChance(String name, JsonObject obj, ConfigProblems problems) {
			if (!obj.has("drop_chance")) return null;
			JsonElement el = obj.get("drop_chance");
			if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
				float value = el.getAsFloat();
				if (value >= 0.0f && value <= 1.0f) return value;
			}
			problems.skip("drop_chance " + el, "must be a number from 0.0 to 1.0 (group " + name
					+ " uses the global default)");
			return null;
		}

		private static List<String> readStringArray(JsonObject obj, String key) {
			List<String> values = new ArrayList<>();
			if (!obj.has(key) || !obj.get(key).isJsonArray()) return values;
			for (JsonElement el : obj.getAsJsonArray(key)) {
				if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) continue;
				String s = el.getAsString().trim();
				if (!s.isEmpty()) values.add(s);
			}
			return values;
		}
	}
}
