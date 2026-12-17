package net.yurgsy.yup.item;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import net.yurgsy.yup.config.ConfigProblems;
import net.yurgsy.yup.config.JsonConfigFile;
import net.yurgsy.yup.config.JsonConfigFormat;

import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Loot weight per rarity tier from {@code rarity_weights.json}: an object {@code {"common": 500, ...}}.
 * Higher is more common; {@code 0} keeps that tier out of loot. A tier missing from the file uses its
 * built-in weight. Keys starting with {@code _} are comments. A pack's copy sets only the tiers it lists.
 */
public final class RarityWeightConfig {

	public static final Format FORMAT = new Format();

	public static final JsonConfigFile<Map<PlushRarity, Integer>> FILE = new JsonConfigFile<>("rarity_weights.json", FORMAT);

	private RarityWeightConfig() {}

	/** Points the file at the server's config folder and loads it. Call during server startup. */
	public static void initialize(Path serverDir) {
		FILE.initialize(serverDir);
	}

	public static void reload() {
		FILE.reload();
	}

	/**
	 * The weight for a tier. Answers from the server's {@link ServerOverrides} snapshot when one is
	 * active (a client on a server), else the local config.
	 */
	public static int getWeight(PlushRarity rarity) {
		ServerOverrides.Remote remote = ServerOverrides.current();
		Map<PlushRarity, Integer> weights = remote != null ? remote.rarityWeights() : FILE.get();
		return weights.getOrDefault(rarity, rarity.getDefaultWeight());
	}

	/** The local weight for a tier, ignoring any server snapshot; used by the server-side export. */
	public static int getLocalWeight(PlushRarity rarity) {
		return FILE.get().getOrDefault(rarity, rarity.getDefaultWeight());
	}

	/** The {@code rarity_weights.json} format. */
	public static final class Format implements JsonConfigFormat<Map<PlushRarity, Integer>> {

		@Override
		public Map<PlushRarity, Integer> empty() {
			return Collections.unmodifiableMap(new EnumMap<>(PlushRarity.class));
		}

		@Override
		public Map<PlushRarity, Integer> parse(String json, ConfigProblems problems) throws FormatException {
			JsonElement root;
			try {
				root = JsonParser.parseString(json);
			} catch (JsonParseException | StackOverflowError e) {
				throw new FormatException(JsonConfigFormat.invalidJson(e), e);
			}
			if (root == null || !root.isJsonObject()) {
				throw new FormatException("it must be a JSON object, like {\"common\": 500, \"rare\": 150}");
			}
			Map<PlushRarity, Integer> weights = new EnumMap<>(PlushRarity.class);
			for (Map.Entry<String, JsonElement> e : ((JsonObject) root).entrySet()) {
				String key = e.getKey();
				if (key.startsWith("_")) continue; // "_comment" and similar
				String entry = key + ": " + e.getValue();
				PlushRarity rarity;
				try {
					rarity = PlushRarity.valueOf(key.toUpperCase(Locale.ROOT));
				} catch (IllegalArgumentException ex) {
					problems.skip(entry, "'" + key + "' is not a rarity");
					continue;
				}
				Integer weight = wholeNumber(e.getValue());
				if (weight == null || weight < 0) {
					problems.skip(entry, "the weight must be a whole number of 0 or more");
					continue;
				}
				weights.put(rarity, weight);
			}
			return Collections.unmodifiableMap(weights);
		}

		@Override
		public Map<PlushRarity, Integer> merge(Map<PlushRarity, Integer> base, Map<PlushRarity, Integer> override) {
			Map<PlushRarity, Integer> merged = new EnumMap<>(PlushRarity.class);
			merged.putAll(base);
			merged.putAll(override);
			return Collections.unmodifiableMap(merged);
		}

		@Override
		public String describe(Map<PlushRarity, Integer> value) {
			return value.size() + " tier weight(s)";
		}

		private static Integer wholeNumber(JsonElement element) {
			if (!element.isJsonPrimitive()) return null;
			JsonPrimitive primitive = element.getAsJsonPrimitive();
			if (!primitive.isNumber()) return null;
			double number = primitive.getAsDouble();
			if (number != Math.rint(number) || number > Integer.MAX_VALUE) return null;
			return (int) number;
		}
	}
}
