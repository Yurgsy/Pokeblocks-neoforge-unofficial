package net.yurgsy.yup.config;

import net.yurgsy.yup.YupLog;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects the entries a {@link JsonConfigFormat} skipped while parsing one document, logging each
 * with the file and where it came from (the config folder, the bundled default, or a resource pack),
 * and keeping the messages so commands can show them in chat.
 */
public final class ConfigProblems {

	/** Messages kept per document; the count keeps going past this. */
	private static final int MAX_KEPT = 50;

	private final String file;
	private final String source;
	private final boolean log;
	private final List<String> messages = new ArrayList<>();
	private int skipped;

	private ConfigProblems(String file, String source, boolean log) {
		this.file = file;
		this.source = source;
		this.log = log;
	}

	/** Logs every skipped entry as a warning naming {@code file} and {@code source}, and keeps the messages. */
	public static ConfigProblems logging(String file, String source) {
		return new ConfigProblems(file, source, true);
	}

	/** Counts skipped entries without logging (for data whose problems aren't the reader's to fix). */
	public static ConfigProblems silent() {
		return new ConfigProblems(null, null, false);
	}

	/** Records that {@code entry} was skipped because of {@code reason}. */
	public void skip(String entry, String reason) {
		skipped++;
		if (!log) return;
		YupLog.LOGGER.warn("[config] {} ({}): skipped entry \"{}\": {}", file, source, entry, reason);
		if (messages.size() < MAX_KEPT) {
			messages.add(file + (source.startsWith("config/") ? "" : " (" + source + ")")
					+ ": skipped \"" + entry + "\": " + reason);
		}
	}

	public int skipped() {
		return skipped;
	}

	/** The kept messages, for chat. */
	public List<String> messages() {
		return List.copyOf(messages);
	}
}
