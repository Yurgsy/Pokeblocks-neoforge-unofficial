package net.yurgsy.yup.item;

import net.yurgsy.yup.config.IdTextFormat;
import net.yurgsy.yup.config.JsonConfigFile;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Optional per-plushie flavor text from {@code config/yup/plush_descriptions.json}: entries
 * {@code "id Description text"} (the text may contain spaces). Shown in the tooltip and the compendium.
 */
public final class PlushDescriptionOverrides {

	public static final IdTextFormat FORMAT = new IdTextFormat("description");

	public static final JsonConfigFile<Map<String, String>> FILE =
			new JsonConfigFile<>("plush_descriptions.json", FORMAT);

	private PlushDescriptionOverrides() {}

	/** Points the file at the server's config folder and loads it. Call during server startup. */
	public static void initialize(Path serverDir) {
		FILE.initialize(serverDir);
	}

	public static void reload() {
		FILE.reload();
	}

	/**
	 * The description for a plushie id, or {@code null}. Answers from the server's
	 * {@link ServerOverrides} snapshot when one is active.
	 */
	public static String getOverride(String id) {
		if (id == null) return null;
		ServerOverrides.Remote remote = ServerOverrides.current();
		return (remote != null ? remote.plushDescriptions() : FILE.get()).get(id.toLowerCase(Locale.ROOT));
	}

	/** The local entries as config lines, sorted; the server exports these to clients. */
	public static List<String> exportLines() {
		return FORMAT.export(FILE.get());
	}
}
