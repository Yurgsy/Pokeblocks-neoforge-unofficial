package net.yurgsy.yup.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Entries {@code "id text that may contain spaces"}: {@code plush_names.json} and
 * {@code plush_descriptions.json}. The id is split off at the first whitespace. A pack's entry
 * replaces the same id's entry.
 */
public final class IdTextFormat extends LineListFormat<Map<String, String>, Map<String, String>> {

	private final String textName;

	/** @param textName what the text is, for messages (e.g. "display name") */
	public IdTextFormat(String textName) {
		this.textName = textName;
	}

	@Override
	protected Map<String, String> newBuilder() {
		return new HashMap<>();
	}

	@Override
	protected void parseLine(Map<String, String> builder, String line) throws EntryException {
		String[] parts = line.split("\\s+", 2);
		if (parts.length < 2 || parts[1].isBlank()) throw new EntryException("needs a plush id and a " + textName);
		builder.put(id(parts[0]), parts[1].trim());
	}

	@Override
	protected Map<String, String> build(Map<String, String> builder) {
		return Map.copyOf(builder);
	}

	@Override
	public Map<String, String> merge(Map<String, String> base, Map<String, String> override) {
		Map<String, String> merged = new HashMap<>(base);
		merged.putAll(override);
		return Map.copyOf(merged);
	}

	@Override
	public List<String> export(Map<String, String> value) {
		List<String> lines = new ArrayList<>();
		for (Map.Entry<String, String> e : value.entrySet()) {
			lines.add(e.getKey() + " " + e.getValue());
		}
		Collections.sort(lines);
		return lines;
	}

	@Override
	public String describe(Map<String, String> value) {
		return value.size() + (value.size() == 1 ? " entry" : " entries");
	}
}
