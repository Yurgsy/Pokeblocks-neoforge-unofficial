package net.yurgsy.yup.plush;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The plushie asset file-name scheme, in one place for the client resolver, the hitbox code (which also
 * runs on the server) and the registry's file scan.
 * <pre>
 *   plush_&lt;id&gt;[__&lt;flag&gt;_&lt;flag&gt;...][_&lt;marker&gt;]
 *   plush_snorunt                       base
 *   plush_snorunt__animated_family      geo/animation: shape flags only
 *   plush_snorunt__animated_family_shiny_texture.png
 *   plush_bellibolt__shiny_squeak_1_texture.png
 *   plush_bellibolt__squeak_texture.png
 *   plush_amongsans1015__state_1        an interactable state (not used yet)
 * </pre>
 * A double underscore separates the id from its flags, so ids may contain single underscores. Flags
 * are written by tag name in alphabetical order; a marker ({@code squeak}, {@code squeak_N},
 * {@code state_N}) always comes last. Geo and animation names carry only the flags that
 * {@linkplain ModelFlag#affectsModel() affect the model}; texture names carry the ones that
 * {@linkplain ModelFlag#affectsTexture() affect the texture}.
 */
public final class PlushNames {

	public static final String PREFIX = "plush_";
	/**
	 * Other prefixes accepted in server packs and renamed to {@link #PREFIX} when the pack is built:
	 * {@code pokedoll_} from the original mod, and the {@code yupplush_}/{@code yup_} alternatives.
	 * Longest first, so {@code yupplush_} isn't read as {@code yup_} + {@code plush_…}.
	 */
	public static final List<String> LEGACY_PREFIXES = List.of("yupplush_", "pokedoll_", "yup_");
	public static final String SEPARATOR = "__";
	public static final String SQUEAK = "squeak";
	public static final String STATE = "state";

	private static final Comparator<ModelFlag> ALPHABETICAL = Comparator.comparing(ModelFlag::getTagName);

	private PlushNames() {}

	// --- Building -------------------------------------------------------------------------------

	/** {@code "__a_b"} for {@code flags} in alphabetical order, or {@code ""} when there are none. */
	public static String suffix(Collection<ModelFlag> flags) {
		return suffix(flags, null);
	}

	/**
	 * {@code "__a_b_<marker>"}: the flags in alphabetical order, then {@code marker} (e.g. {@code squeak},
	 * {@code squeak_2}, {@code state_1}) if given. {@code ""} when there are no flags and no marker.
	 */
	public static String suffix(Collection<ModelFlag> flags, @Nullable String marker) {
		List<String> tokens = new ArrayList<>();
		if (flags != null) {
			List<ModelFlag> sorted = new ArrayList<>(flags);
			sorted.sort(ALPHABETICAL);
			for (ModelFlag flag : sorted) tokens.add(flag.getTagName());
		}
		if (marker != null && !marker.isEmpty()) tokens.add(marker);
		return tokens.isEmpty() ? "" : SEPARATOR + String.join("_", tokens);
	}

	/** The geo/animation suffix for a plushie's active flags: only the flags that affect the model. */
	public static String modelSuffix(Collection<ModelFlag> activeFlags) {
		return suffix(modelFlags(activeFlags));
	}

	/** The active flags that appear in geo/animation file names. */
	public static Set<ModelFlag> modelFlags(Collection<ModelFlag> activeFlags) {
		Set<ModelFlag> result = EnumSet.noneOf(ModelFlag.class);
		for (ModelFlag flag : activeFlags) {
			if (flag.affectsModel()) result.add(flag);
		}
		return result;
	}

	/** The active flags that appear in texture file names. */
	public static Set<ModelFlag> textureFlags(Collection<ModelFlag> activeFlags) {
		Set<ModelFlag> result = EnumSet.noneOf(ModelFlag.class);
		for (ModelFlag flag : activeFlags) {
			if (flag.affectsTexture()) result.add(flag);
		}
		return result;
	}

	// --- Parsing --------------------------------------------------------------------------------

	/** A parsed file body: the id, its flags and an optional trailing marker. */
	public record Parsed(String id, Set<ModelFlag> flags, @Nullable String marker) {
		/** The canonical body for these parts (flags re-sorted). */
		public String canonicalBody() {
			return id + suffix(flags, marker);
		}
	}

	/**
	 * Parses a file body: the name without {@link #PREFIX}, without the extension and (for textures)
	 * without a trailing {@code _texture}. Returns {@code null} when the body is malformed: an empty id,
	 * an unknown flag, or a marker that isn't last.
	 */
	public static @Nullable Parsed parse(String body) {
		if (body == null || body.isEmpty()) return null;
		int split = body.indexOf(SEPARATOR);
		if (split < 0) {
			return new Parsed(body, EnumSet.noneOf(ModelFlag.class), null);
		}
		String id = body.substring(0, split);
		if (id.isEmpty() || id.endsWith("_")) return null;

		String[] tokens = body.substring(split + SEPARATOR.length()).split("_", -1);
		Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
		String marker = null;
		for (int i = 0; i < tokens.length; i++) {
			String token = tokens[i];
			if (token.equals(SQUEAK) || token.equals(STATE)) {
				boolean hasNumber = i + 1 < tokens.length && isNumber(tokens[i + 1]);
				if (token.equals(STATE) && !hasNumber) return null; // state always carries a number
				int end = hasNumber ? i + 2 : i + 1;
				if (end != tokens.length) return null;            // the marker must be last
				marker = hasNumber ? token + "_" + tokens[i + 1] : token;
				break;
			}
			ModelFlag flag = ModelFlag.fromTagName(token);
			if (flag == null || flag == ModelFlag.GIGANTIC) return null;
			flags.add(flag);
		}
		return new Parsed(id, flags, marker);
	}

	/** Whether {@code marker} is a squeak frame marker ({@code squeak} or {@code squeak_N}). */
	public static boolean isSqueakMarker(@Nullable String marker) {
		return marker != null && (marker.equals(SQUEAK) || marker.startsWith(SQUEAK + "_"));
	}

	private static boolean isNumber(String token) {
		if (token.isEmpty()) return false;
		for (int i = 0; i < token.length(); i++) {
			if (!Character.isDigit(token.charAt(i))) return false;
		}
		return true;
	}

	// --- Old-style names (server packs made for the original mod) ---------------------------------

	private static final String[] EXTENSIONS = {".geo.json", ".animation.json", "_texture.png", ".png"};
	private static final Pattern LEGACY_SQUEAK = Pattern.compile("_(squeak(?:_\\d+)?)$");

	/**
	 * Upgrades an old-style plushie file name to the current scheme:
	 * <ul>
	 *   <li>a {@linkplain #LEGACY_PREFIXES legacy prefix} becomes {@link #PREFIX}
	 *       ({@code pokedoll_x__shiny_texture.png} → {@code plush_x__shiny_texture.png});</li>
	 *   <li>flags written as single-underscore suffixes in any order are moved behind {@link #SEPARATOR}
	 *       in alphabetical order ({@code plush_x_shiny_family_texture.png} →
	 *       {@code plush_x__family_shiny_texture.png}).</li>
	 * </ul>
	 * Names that are already current, and names that aren't plushie files, are returned unchanged.
	 */
	public static String upgradeLegacyFileName(String fileName) {
		if (fileName == null) return null;
		String rest = stripPrefix(fileName);
		if (rest == null) return fileName;
		String extension = null;
		for (String ext : EXTENSIONS) {
			if (rest.endsWith(ext)) {
				extension = ext;
				break;
			}
		}
		if (extension == null) return fileName;
		String body = rest.substring(0, rest.length() - extension.length());
		if (!body.contains(SEPARATOR)) body = legacyToCanonicalBody(body);
		return PREFIX + body + extension;
	}

	/** {@code fileName} without {@link #PREFIX} or a {@linkplain #LEGACY_PREFIXES legacy prefix}, or {@code null}. */
	private static @Nullable String stripPrefix(String fileName) {
		if (fileName.startsWith(PREFIX)) return fileName.substring(PREFIX.length());
		for (String legacy : LEGACY_PREFIXES) {
			if (fileName.startsWith(legacy)) return fileName.substring(legacy.length());
		}
		return null;
	}

	/**
	 * The old parser's reading of a body: strip a trailing squeak marker, then strip known flag
	 * suffixes off the end until none match. Returns the canonical body for the result.
	 */
	static String legacyToCanonicalBody(String body) {
		String rest = body;
		String marker = null;
		Matcher squeak = LEGACY_SQUEAK.matcher(rest);
		if (squeak.find() && squeak.start() > 0) {
			marker = squeak.group(1);
			rest = rest.substring(0, squeak.start());
		}
		Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
		boolean found = true;
		while (found) {
			found = false;
			for (ModelFlag flag : ModelFlag.values()) {
				if (flag == ModelFlag.GIGANTIC) continue;
				String token = "_" + flag.getTagName();
				if (rest.length() > token.length() && rest.endsWith(token)) {
					flags.add(flag);
					rest = rest.substring(0, rest.length() - token.length());
					found = true;
					break;
				}
			}
		}
		return rest + suffix(flags, marker);
	}
}
