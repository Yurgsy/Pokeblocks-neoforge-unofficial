package net.yurgsy.yup.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.yurgsy.yup.plush.ModelFlag;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A config file that is a JSON array of one-line entries, such as {@code "applin shiny rare"}. Each
 * entry is parsed on its own: one that can't be used is skipped and logged, and the others still load.
 *
 * @param <T> the parsed, immutable value
 * @param <B> the mutable builder entries are parsed into
 */
public abstract class LineListFormat<T, B> implements JsonConfigFormat<T> {

	/** A fresh, empty builder. */
	protected abstract B newBuilder();

	/** Parses one non-blank, trimmed entry into {@code builder}. */
	protected abstract void parseLine(B builder, String line) throws EntryException;

	/** The immutable value for everything parsed into {@code builder}. */
	protected abstract T build(B builder);

	/** The value as config entries, sorted, in the same format the file uses. */
	public abstract List<String> export(T value);

	@Override
	public T empty() {
		return build(newBuilder());
	}

	@Override
	public final T parse(String json, ConfigProblems problems) throws FormatException {
		JsonElement root;
		try {
			root = JsonParser.parseString(json);
		} catch (JsonParseException | StackOverflowError e) {
			throw new FormatException(JsonConfigFormat.invalidJson(e), e);
		}
		if (root == null || !root.isJsonArray()) {
			throw new FormatException("it must be a JSON array of strings, like [\"entry one\", \"entry two\"]");
		}
		B builder = newBuilder();
		for (JsonElement element : root.getAsJsonArray()) {
			if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
				problems.skip(element.toString(), "every entry must be a quoted string");
				continue;
			}
			String line = element.getAsString().trim();
			if (line.isEmpty()) continue;
			try {
				parseLine(builder, line);
			} catch (EntryException e) {
				problems.skip(line, e.getMessage());
			}
		}
		return build(builder);
	}

	// --- Helpers for "id [flag ...] [value]" entries ---------------------------------------------

	/** The entry split on whitespace. */
	protected static String[] tokens(String line) {
		return line.trim().split("\\s+");
	}

	/** A plush id as stored: lower case, locale-independent. */
	protected static String id(String token) {
		return token.toLowerCase(Locale.ROOT);
	}

	/**
	 * The flags in {@code tokens[from..to)}. Any token that isn't a flag rejects the whole entry: a
	 * mistyped flag must not quietly turn the entry into one for a different variant.
	 */
	protected static Set<ModelFlag> flags(String[] tokens, int from, int to) throws EntryException {
		Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
		for (int i = from; i < to; i++) {
			ModelFlag flag = ModelFlag.fromTagName(tokens[i]);
			if (flag == null) {
				throw new EntryException("'" + tokens[i] + "' is not a flag (flags: " + ModelFlag.allTagNames() + ")");
			}
			flags.add(flag);
		}
		return flags;
	}

	/** One entry can't be used; the message says why. */
	public static final class EntryException extends Exception {
		public EntryException(String message) {
			super(message);
		}
	}
}
