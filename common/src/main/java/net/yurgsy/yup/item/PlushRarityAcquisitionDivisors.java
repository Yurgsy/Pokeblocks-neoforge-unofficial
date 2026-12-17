package net.yurgsy.yup.item;

import net.yurgsy.yup.config.JsonConfigFile;
import net.yurgsy.yup.config.LineListFormat;
import net.yurgsy.yup.config.VariantValueFormat;
import net.yurgsy.yup.plush.ModelFlag;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A per-variant acquisition divisor applied on top of the rarity weight, for variants that are rarer
 * because of how they are obtained. A divisor of 12 divides the variant's loot weight by 12, and the
 * displayed drop chance follows.
 *
 * <p>Config format ({@code rarity_acquisition_divisors.json}, hidden by default): a JSON array of
 * {@code "id [flag ...] divisor"} entries, e.g. {@code "sinistea antique 100"}. The divisor is a whole
 * number of at least 1.
 */
public final class PlushRarityAcquisitionDivisors {

	public static final VariantValueFormat<Integer> FORMAT = new VariantValueFormat<>("divisor",
			PlushRarityAcquisitionDivisors::parseDivisor, String::valueOf);

	public static final JsonConfigFile<Map<String, Integer>> FILE =
			new JsonConfigFile<>("rarity_acquisition_divisors.json", FORMAT);

	private PlushRarityAcquisitionDivisors() {}

	/** Points the file at the server's config folder and loads it. Call during server startup. */
	public static void initialize(Path serverDir) {
		FILE.initialize(serverDir);
	}

	public static void reload() {
		FILE.reload();
	}

	/**
	 * The divisor for this exact variant, or {@code 1} (no extra penalty). Answers from the server's
	 * {@link ServerOverrides} snapshot when one is active.
	 */
	public static int getAcquisitionDivisor(String plush, Set<ModelFlag> flags) {
		String key = PlushRarityOverrides.buildKey(plush, flags);
		ServerOverrides.Remote remote = ServerOverrides.current();
		return (remote != null ? remote.acquisitionDivisors() : FILE.get()).getOrDefault(key, 1);
	}

	/** The local entries as config lines, sorted; the server exports these to clients. */
	public static List<String> exportLines() {
		return FORMAT.export(FILE.get());
	}

	private static Integer parseDivisor(String token) throws LineListFormat.EntryException {
		int divisor;
		try {
			divisor = Integer.parseInt(token);
		} catch (NumberFormatException e) {
			throw new LineListFormat.EntryException("'" + token + "' is not a whole number");
		}
		if (divisor < 1) throw new LineListFormat.EntryException("the divisor must be at least 1");
		return divisor;
	}
}
