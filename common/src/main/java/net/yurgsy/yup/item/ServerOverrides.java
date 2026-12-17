package net.yurgsy.yup.item;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.yurgsy.yup.YupLog;
import net.yurgsy.yup.YupServerLifecycle;
import net.yurgsy.yup.config.ConfigProblems;
import net.yurgsy.yup.config.JsonConfigFormat;

import java.util.Locale;
import java.util.Map;

/**
 * The server's effective display-override values, carried to clients inside the served resource pack
 * (entry {@value #PACK_PATH}) so that tooltips and compendium screens show the <em>server's</em>
 * rarity and name configuration rather than the client's local files.
 * <p>
 * <b>Server side</b>: {@link #buildJson()} exports the loaded config files into one JSON document; the
 * pack builder writes it into every built pack, and the input fingerprint hashes it so config edits
 * re-hash the pack.
 * <p>
 * <b>Client side</b>: when a resource reload finds the entry (a server pack is applied),
 * {@link #applyJson(String)} parses it, with the same formats as the config files, into an immutable
 * {@link Remote} snapshot; when the entry disappears (pack removed on disconnect), {@link #clear()}
 * drops it. While a snapshot is active, the config holders' getters answer from it instead of their
 * local values. Remote replaces local entirely, because a key absent on the server must also resolve as
 * absent on the client.
 * <p>
 * While this JVM hosts a world (singleplayer or LAN host), {@link #current()} is {@code null}: the local
 * values are the server's own, and the snapshot (a copy taken when the pack was built) would lag behind
 * a reload.
 */
public final class ServerOverrides {

	/** Path of the export inside the served pack (namespaced: {@code yup:server_overrides.json}). */
	public static final String PACK_PATH = "assets/yup/server_overrides.json";

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int FORMAT = 1;

	/**
	 * Hard cap on the size of a server's override document. It rides inside the resource pack, so a
	 * malicious server controls its contents entirely; this bounds how much we allocate while parsing
	 * it on the client. Far above any real server's overrides (the whole roster is a few hundred KiB of
	 * lines at most). The pack reader ({@code YupClient}) caps its read to this too.
	 */
	public static final int MAX_JSON_CHARS = 4 * 1024 * 1024;

	private static volatile Remote remote = null;

	private ServerOverrides() {}

	/** An immutable snapshot of the server's effective values, in the config files' own value types. */
	public record Remote(
			Map<String, PlushRarity> plushRarity,
			Map<String, Integer> acquisitionDivisors,
			PlushRarityIgnoredFlags.Rules ignoredFlags,
			Map<PlushRarity, Integer> rarityWeights,
			Map<String, String> plushNames,
			Map<String, String> plushDescriptions
	) {}

	/**
	 * The active server snapshot, or {@code null} when not connected to a server pack or when this JVM
	 * hosts the world itself.
	 */
	public static Remote current() {
		if (YupServerLifecycle.currentServer() != null) return null;
		return remote;
	}

	public static void clear() {
		if (remote != null) {
			remote = null;
			RarityScoreCalculator.invalidateTotalWeightCache();
			YupLog.LOGGER.debug("[ServerOverrides] Cleared remote override snapshot");
		}
	}

	// --- Server side: export ---------------------------------------------------------------

	/** Exports the loaded config files into the JSON document served inside the pack. */
	public static String buildJson() {
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.add("plush_rarity", toArray(PlushRarityOverrides.exportLines()));
		root.add("rarity_acquisition_divisors", toArray(PlushRarityAcquisitionDivisors.exportLines()));
		root.add("ignored_rarity_flags", toArray(PlushRarityIgnoredFlags.exportLines()));
		JsonObject weights = new JsonObject();
		for (PlushRarity rarity : PlushRarity.values()) {
			weights.addProperty(rarity.name().toLowerCase(Locale.ROOT), RarityWeightConfig.getLocalWeight(rarity));
		}
		root.add("rarity_weights", weights);
		root.add("plush_names", toArray(PlushNameOverrides.exportLines()));
		root.add("plush_descriptions", toArray(PlushDescriptionOverrides.exportLines()));
		return GSON.toJson(root);
	}

	private static JsonArray toArray(Iterable<String> lines) {
		JsonArray array = new JsonArray();
		for (String line : lines) array.add(line);
		return array;
	}

	// --- Client side: parse + publish ------------------------------------------------------

	/**
	 * Parses a served {@code server_overrides.json} into a fresh snapshot and publishes it. A malformed
	 * document logs and leaves the previous state untouched.
	 */
	public static void applyJson(String json) {
		if (json == null) return;
		if (json.length() > MAX_JSON_CHARS) {
			YupLog.LOGGER.error("[ServerOverrides] server_overrides.json is {} chars (> {} cap); ignoring it "
					+ "and keeping previous state", json.length(), MAX_JSON_CHARS);
			return;
		}
		try {
			JsonObject root = GSON.fromJson(json, JsonObject.class);
			if (root == null) return; // "null"/empty document: leave the current snapshot in place

			Map<String, PlushRarity> plushRarity = section(root, "plush_rarity", PlushRarityOverrides.FORMAT);
			Map<String, Integer> divisors = section(root, "rarity_acquisition_divisors", PlushRarityAcquisitionDivisors.FORMAT);
			PlushRarityIgnoredFlags.Rules ignored = section(root, "ignored_rarity_flags", PlushRarityIgnoredFlags.FORMAT);
			Map<PlushRarity, Integer> weights = section(root, "rarity_weights", RarityWeightConfig.FORMAT);
			Map<String, String> names = section(root, "plush_names", PlushNameOverrides.FORMAT);
			Map<String, String> descriptions = section(root, "plush_descriptions", PlushDescriptionOverrides.FORMAT);

			remote = new Remote(plushRarity, divisors, ignored, weights, names, descriptions);
			// Tooltip drop-chance percentages are derived from a cached total weight; the server's
			// weights/overrides just replaced the inputs, so force a recompute.
			RarityScoreCalculator.invalidateTotalWeightCache();
			YupLog.LOGGER.info("[ServerOverrides] Applied server override snapshot: {} rarity, {} divisor, "
							+ "{} ignored-flag, {} name entr{}",
					plushRarity.size(), divisors.size(), ignored.byPlush().size() + ignored.global().size(),
					names.size(), names.size() == 1 ? "y" : "ies");
		} catch (Throwable t) {
			// Untrusted server data: a malformed or deliberately pathological document (deeply nested,
			// StackOverflowError; enormous, OutOfMemoryError; neither is an Exception) must not escape
			// into the client resource-reload thread. Any such input leaves the previous snapshot in place.
			YupLog.LOGGER.error("[ServerOverrides] Failed to parse server_overrides.json; keeping previous state", t);
		}
	}

	/** One section parsed with its config file's format; an absent section is empty. */
	private static <T> T section(JsonObject root, String name, JsonConfigFormat<T> format)
			throws JsonConfigFormat.FormatException {
		JsonElement element = root.get(name);
		if (element == null || element.isJsonNull()) return format.empty();
		// The server wrote these lines from its own validated config, so skipped entries can only come
		// from a newer server (e.g. a flag this client doesn't know); they are dropped quietly.
		return format.parse(element.toString(), ConfigProblems.silent());
	}
}
