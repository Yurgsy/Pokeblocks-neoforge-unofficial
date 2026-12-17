package net.yurgsy.yup.config;

import net.yurgsy.yup.YupLog;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One JSON config file under {@code config/yup/}: the admin's file (or the bundled default when there is
 * none), with each admin resource pack's {@code yup/config/<file>} layered on top in load order.
 * <p>
 * The loaded value is immutable and published through a volatile field, so readers on other threads
 * (the render thread in singleplayer, loot workers) always see a complete value. When the admin's file
 * is broken on a reload, the previously loaded values stay in effect; when it is broken on the first
 * load, the bundled default is used until it is fixed. Before {@link #initialize} (on a client that
 * isn't hosting a world), {@link #get} loads the bundled default.
 *
 * @param <T> the parsed value
 */
public final class JsonConfigFile<T> {

	private final String fileName;
	private final JsonConfigFormat<T> format;
	private volatile Path configPath;
	private volatile T value;
	private volatile List<String> problems = List.of();

	public JsonConfigFile(String fileName, JsonConfigFormat<T> format) {
		this.fileName = fileName;
		this.format = format;
	}

	public String fileName() {
		return fileName;
	}

	public JsonConfigFormat<T> format() {
		return format;
	}

	/** Points the file at {@code <serverDir>/config/yup/}, extracting the default when it's shown, and loads it. */
	public synchronized void initialize(Path serverDir) {
		configPath = YupConfigFiles.ensureExtracted(serverDir, fileName);
		reload();
	}

	/**
	 * Re-reads the file and the pack overrides. Returns {@code false} when the admin's file couldn't be
	 * used (the previous values were kept, or the bundled default was used on a first load).
	 */
	public synchronized boolean reload() {
		Path path = configPath;
		boolean usable = true;
		List<String> found = new ArrayList<>();
		T loaded;

		if (path != null && Files.exists(path)) {
			String source = "config/yup/" + fileName;
			ConfigProblems fileProblems = ConfigProblems.logging(fileName, source);
			String reason;
			try {
				loaded = format.parse(Files.readString(path), fileProblems);
				reason = null;
			} catch (IOException e) {
				loaded = null;
				reason = "it could not be read (" + e.getMessage() + ")";
			} catch (JsonConfigFormat.FormatException e) {
				loaded = null;
				reason = e.getMessage();
			}
			if (reason != null) {
				usable = false;
				if (value != null) {
					YupLog.LOGGER.error("[config] {} can't be used: {}. Keeping the values loaded before; fix "
							+ "the file and reload.", source, reason);
					problems = List.of(fileName + " can't be used, kept the previous values: " + reason);
					return false;
				}
				YupLog.LOGGER.error("[config] {} can't be used: {}. Using the bundled default until it is fixed.",
						source, reason);
				found.add(fileName + " can't be used, using the bundled default: " + reason);
				loaded = parseBundled(found);
			} else {
				collect(fileProblems, found);
			}
		} else {
			loaded = parseBundled(found);
		}

		int packs = 0;
		for (YupConfigFiles.PackOverride override : YupConfigFiles.collectPackOverrides(
				path == null ? null : path.getParent(), fileName)) {
			ConfigProblems packProblems = ConfigProblems.logging(fileName, "pack " + override.source());
			try {
				loaded = format.merge(loaded, format.parse(override.content(), packProblems));
				packs++;
				collect(packProblems, found);
			} catch (JsonConfigFormat.FormatException e) {
				YupLog.LOGGER.error("[config] {} in pack {} can't be used: {}. Ignoring that pack's copy.",
						fileName, override.source(), e.getMessage());
				found.add(fileName + " (pack " + override.source() + ") can't be used, ignored it: "
						+ e.getMessage());
			}
		}

		value = loaded;
		problems = List.copyOf(found);
		YupLog.LOGGER.info("[config] Loaded {}: {}{}", fileName, format.describe(loaded),
				packs == 0 ? "" : " (with " + packs + " pack override" + (packs == 1 ? ")" : "s)"));
		return usable;
	}

	/**
	 * What went wrong in the last load, one line each: skipped entries (from the admin's file and packs),
	 * and files or pack copies that couldn't be used. Empty when everything loaded cleanly.
	 */
	public List<String> problems() {
		return problems;
	}

	private void collect(ConfigProblems from, List<String> into) {
		List<String> messages = from.messages();
		into.addAll(messages);
		int more = from.skipped() - messages.size();
		if (more > 0) into.add(fileName + ": " + more + " more skipped entries");
	}

	/** The loaded value; loads the bundled default first if nothing was loaded yet. */
	public T get() {
		T current = value;
		if (current == null) {
			synchronized (this) {
				if (value == null) reload();
				current = value;
			}
		}
		return current;
	}

	private T parseBundled(List<String> found) {
		String bundled = YupConfigFiles.readBundled(fileName);
		if (bundled == null) return format.empty();
		ConfigProblems bundledProblems = ConfigProblems.logging(fileName, "bundled default");
		try {
			T parsed = format.parse(bundled, bundledProblems);
			collect(bundledProblems, found);
			return parsed;
		} catch (JsonConfigFormat.FormatException e) {
			YupLog.LOGGER.error("[config] The bundled default of {} can't be used: {}", fileName, e.getMessage());
			found.add("The bundled default of " + fileName + " can't be used: " + e.getMessage());
			return format.empty();
		}
	}
}
