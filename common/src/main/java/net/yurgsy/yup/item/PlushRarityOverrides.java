package net.yurgsy.yup.item;

import net.yurgsy.yup.config.JsonConfigFile;
import net.yurgsy.yup.config.LineListFormat;
import net.yurgsy.yup.config.VariantValueFormat;
import net.yurgsy.yup.plush.ModelFlag;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Per-variant rarity overrides from {@code plush_rarity.json}: entries {@code "id [flag ...] rarity"},
 * e.g. {@code "calyrex animated legendary"}. A variant without an entry gets its rarity from its flags.
 */
public final class PlushRarityOverrides {

	public static final VariantValueFormat<PlushRarity> FORMAT = new VariantValueFormat<>("rarity",
			PlushRarityOverrides::parseRarity, rarity -> rarity.name().toLowerCase(Locale.ROOT));

	public static final JsonConfigFile<Map<String, PlushRarity>> FILE = new JsonConfigFile<>("plush_rarity.json", FORMAT);

	private PlushRarityOverrides() {}

	/** Points the file at the server's config folder and loads it. Call during server startup. */
	public static void initialize(Path serverDir) {
		FILE.initialize(serverDir);
	}

	public static void reload() {
		FILE.reload();
	}

	/**
	 * The canonical key for a plush variant in the config maps: the lower-case id, then the flags in
	 * {@link ModelFlag#getSortOrder} order, joined by {@code :} (e.g. {@code "snorunt:animated:family"}).
	 */
	public static String buildKey(String plush, Collection<ModelFlag> flags) {
		StringBuilder sb = new StringBuilder(plush.toLowerCase(Locale.ROOT));
		List<ModelFlag> sorted = new ArrayList<>(flags);
		sorted.sort(Comparator.comparingInt(ModelFlag::getSortOrder));
		for (ModelFlag f : sorted) {
			sb.append(":").append(f.getTagName());
		}
		return sb.toString();
	}

	/**
	 * The configured rarity for this exact variant, or {@code null}. Answers from the server's
	 * {@link ServerOverrides} snapshot when one is active.
	 */
	public static PlushRarity getOverride(String plush, Set<ModelFlag> activeFlags) {
		String key = buildKey(plush, activeFlags);
		ServerOverrides.Remote remote = ServerOverrides.current();
		return (remote != null ? remote.plushRarity() : FILE.get()).get(key);
	}

	/** The local entries as config lines, sorted; the server exports these to clients. */
	public static List<String> exportLines() {
		return FORMAT.export(FILE.get());
	}

	private static PlushRarity parseRarity(String token) throws LineListFormat.EntryException {
		try {
			return PlushRarity.valueOf(token.toUpperCase(Locale.ROOT));
		} catch (IllegalArgumentException e) {
			List<String> names = new ArrayList<>();
			for (PlushRarity rarity : PlushRarity.values()) names.add(rarity.name().toLowerCase(Locale.ROOT));
			throw new LineListFormat.EntryException("'" + token + "' is not a rarity (rarities: "
					+ String.join(", ", names) + ")");
		}
	}
}
