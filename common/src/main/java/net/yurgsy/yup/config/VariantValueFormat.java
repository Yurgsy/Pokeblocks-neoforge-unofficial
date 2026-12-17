package net.yurgsy.yup.config;

import net.yurgsy.yup.item.PlushRarityOverrides;
import net.yurgsy.yup.plush.ModelFlag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Entries {@code "id [flag ...] value"} giving one value per plush variant, keyed by
 * {@link PlushRarityOverrides#buildKey}: {@code plush_rarity.json} ({@code "applin shiny rare"}) and
 * {@code rarity_acquisition_divisors.json} ({@code "sinistea antique 100"}). A pack's entry replaces
 * the same variant's entry.
 *
 * @param <V> the value type
 */
public final class VariantValueFormat<V> extends LineListFormat<Map<String, V>, Map<String, V>> {

	/** Parses the value token, throwing with a reason when it isn't valid. */
	@FunctionalInterface
	public interface ValueParser<V> {
		V parse(String token) throws EntryException;
	}

	private final String valueName;
	private final ValueParser<V> valueParser;
	private final Function<V, String> valueWriter;

	/**
	 * @param valueName   what the last token is, for messages (e.g. "rarity")
	 * @param valueParser parses the last token
	 * @param valueWriter writes a value back as the last token, for the export
	 */
	public VariantValueFormat(String valueName, ValueParser<V> valueParser, Function<V, String> valueWriter) {
		this.valueName = valueName;
		this.valueParser = valueParser;
		this.valueWriter = valueWriter;
	}

	@Override
	protected Map<String, V> newBuilder() {
		return new HashMap<>();
	}

	@Override
	protected void parseLine(Map<String, V> builder, String line) throws EntryException {
		String[] tokens = tokens(line);
		if (tokens.length < 2) throw new EntryException("needs a plush id and a " + valueName);
		V value = valueParser.parse(tokens[tokens.length - 1]);
		Set<ModelFlag> flags = flags(tokens, 1, tokens.length - 1);
		builder.put(PlushRarityOverrides.buildKey(id(tokens[0]), flags), value);
	}

	@Override
	protected Map<String, V> build(Map<String, V> builder) {
		return Map.copyOf(builder);
	}

	@Override
	public Map<String, V> merge(Map<String, V> base, Map<String, V> override) {
		Map<String, V> merged = new HashMap<>(base);
		merged.putAll(override);
		return Map.copyOf(merged);
	}

	@Override
	public List<String> export(Map<String, V> value) {
		List<String> lines = new ArrayList<>();
		for (Map.Entry<String, V> e : value.entrySet()) {
			lines.add(e.getKey().replace(':', ' ') + " " + valueWriter.apply(e.getValue()));
		}
		Collections.sort(lines);
		return lines;
	}

	@Override
	public String describe(Map<String, V> value) {
		return value.size() + (value.size() == 1 ? " entry" : " entries");
	}
}
