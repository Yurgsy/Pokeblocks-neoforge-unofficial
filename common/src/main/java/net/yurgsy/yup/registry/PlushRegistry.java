package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.client.renderer.animation.AnimationProfile;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.plush.PlushNames;
import net.yurgsy.yup.plush.PlushData;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PlushRegistry {
	// Standalone logger (see AssetScanner): this class scans during static init, reachable from
	// unit tests that don't bootstrap a platform, so it must not touch Yup.
	private static final Logger LOGGER = LoggerFactory.getLogger(Yup.MOD_ID);

	private PlushRegistry() {}

	public static void init() {
	}

	public static final Map<String, PlushData> ALL_PLUSHES = new ConcurrentHashMap<>();

	static final Pattern MODEL_PATTERN = Pattern.compile(
			"^plush_(.+)\\.geo\\.json$", Pattern.CASE_INSENSITIVE
	);
	static final Pattern TEXTURE_PATTERN = Pattern.compile(
			"^plush_(.+)\\.png$", Pattern.CASE_INSENSITIVE
	);
	static final Pattern ANIMATION_PATTERN = Pattern.compile(
			"^plush_(.+)\\.animation\\.json$", Pattern.CASE_INSENSITIVE
	);

	static {
		scanBuiltInAssets();
	}

	private static void scanBuiltInAssets() {
		Set<String> modelFiles = AssetScanner.scanClasspath("assets/yup/geo/block", n -> n.endsWith(".geo.json"));
		Set<String> textureFiles = AssetScanner.scanClasspath("assets/yup/textures/block", n -> n.endsWith(".png"));
		Set<String> animationFiles = AssetScanner.scanClasspath("assets/yup/animations/block", n -> n.endsWith(".animation.json"));

		if (!modelFiles.isEmpty() || !textureFiles.isEmpty()) {
			registerFromFileNames(modelFiles, textureFiles, animationFiles, "built-in");
		}
	}

	public static boolean isRegistered(String name) {
		return ALL_PLUSHES.containsKey(name.toLowerCase(Locale.ROOT));
	}

	public static PlushData getPlushData(String name) {
		return ALL_PLUSHES.get(name.toLowerCase(Locale.ROOT));
	}

	public static void registerCustom(String id, PlushData data) {
		if (id == null || id.isBlank()) return;
		ALL_PLUSHES.put(id.toLowerCase(Locale.ROOT), data == null ? new PlushData() : data);
	}

	public static void registerFromFileNames(Set<String> modelFiles, Set<String> textureFiles, Set<String> animationFiles, String source) {
		warnAboutBadNames(modelFiles, MODEL_PATTERN);
		warnAboutBadNames(textureFiles, TEXTURE_PATTERN);
		warnAboutBadNames(animationFiles, ANIMATION_PATTERN);

		Map<String, Set<ModelFlag>> plushFlags = parseModelFlags(modelFiles);
		Map<String, List<Set<ModelFlag>>> requiredCombos = detectRequiredCombos(modelFiles);
		Map<String, Set<Set<ModelFlag>>> validTexCombos = parseTextureCombos(textureFiles, plushFlags);
		AnimationScan animScan = parseAnimations(animationFiles);

		// Register animation-only variant flags
		// If a variant animation exists (e.g. plush_chikorita__posed.animation.json)
		// but there's no matching geo model, the variant should still be registered
		// as an available flag — it will use the base geo model at render time.
		for (var animEntry : animScan.variants().entrySet()) {
			String name = animEntry.getKey();
			if (!plushFlags.containsKey(name)) continue; // no base model exists at all
			plushFlags.get(name).addAll(animEntry.getValue().keySet());
		}

		int newCount = 0;
		for (var entry : plushFlags.entrySet()) {
			String name = entry.getKey();
			Set<ModelFlag> detectedFlags = entry.getValue();

			// A normal doll ships a flagless base model. A variant-only doll (e.g. sinistea, which ships
			// only plush_sinistea__antique/__phony and no plush_sinistea.geo.json) has none — register
			// it anyway so it loads as a base doll whose flag variants each use their own model. The
			// flagless combo is naturally excluded downstream (no base texture -> isValidCombination drops
			// it). Only skip a name with no usable model at all (shouldn't happen: keys come from models).
			if (!hasBaseModel(modelFiles, name)) {
				if (!hasAnyVariantModel(modelFiles, name)) {
					LOGGER.warn("Skipping plush '{}': no models found", name);
					continue;
				}
				LOGGER.info("Plush '{}': no flagless base model — registering as a variant-only plush", name);
			}

			Set<Set<ModelFlag>> texCombos = validTexCombos.getOrDefault(name, Collections.emptySet());
			List<Set<ModelFlag>> combos = requiredCombos.getOrDefault(name, List.of());
			PlushData existing = ALL_PLUSHES.get(name);
			if (existing == null) newCount++;

			ALL_PLUSHES.put(name, buildPlushData(name, detectedFlags, texCombos, animScan, combos, existing));
		}

		LOGGER.info("{} scan: {} plushes ({} new)", source, plushFlags.size(), newCount);
	}

	/** Extracts base pokemon names and their model-level flags from the geo model file names. */
	private static Map<String, Set<ModelFlag>> parseModelFlags(Set<String> modelFiles) {
		Map<String, Set<ModelFlag>> plushFlags = new LinkedHashMap<>();
		for (String filename : modelFiles) {
			Matcher m = MODEL_PATTERN.matcher(filename);
			if (!m.matches()) continue; // silently skip non-pokedoll files

			ParseResult result = parseSuffixes(m.group(1));
			if (result.name().isEmpty()) continue;

			String name = result.name().toLowerCase(Locale.ROOT);
			plushFlags.computeIfAbsent(name, k -> EnumSet.noneOf(ModelFlag.class)).addAll(result.flags());
		}
		return plushFlags;
	}

	/**
	 * Detects required flag combinations from multi-flag models. If
	 * {@code plush_snorunt__animated_family.geo.json} exists but neither
	 * {@code plush_snorunt__family.geo.json} nor {@code plush_snorunt__animated.geo.json} exist,
	 * then family+animated is a required combination for snorunt.
	 */
	private static Map<String, List<Set<ModelFlag>>> detectRequiredCombos(Set<String> modelFiles) {
		Map<String, List<Set<ModelFlag>>> requiredCombos = new HashMap<>();
		for (String filename : modelFiles) {
			Matcher m = MODEL_PATTERN.matcher(filename);
			if (!m.matches()) continue;

			ParseResult result = parseSuffixes(m.group(1));
			if (result.name().isEmpty() || result.flags().size() < 2) continue;

			String name = result.name().toLowerCase(Locale.ROOT);

			// Check if any individual flag from this combo has its own standalone model
			boolean anyStandaloneExists = false;
			for (ModelFlag flag : result.flags()) {
				String standaloneModel = PlushNames.PREFIX + name + PlushNames.suffix(Set.of(flag)) + ".geo.json";
				if (modelFiles.stream().anyMatch(f -> f.equalsIgnoreCase(standaloneModel))) {
					anyStandaloneExists = true;
					break;
				}
			}

			if (!anyStandaloneExists) {
				// No individual flag model exists — these flags are mutually dependent
				Set<ModelFlag> combo = EnumSet.copyOf(result.flags());
				requiredCombos.computeIfAbsent(name, k -> new ArrayList<>()).add(combo);
			}
		}
		return requiredCombos;
	}

	/**
	 * Parses textures to detect flag variants and track the flag combinations that have a valid
	 * texture. Texture-only flags are folded back into {@code plushFlags} in place.
	 */
	private static Map<String, Set<Set<ModelFlag>>> parseTextureCombos(Set<String> textureFiles, Map<String, Set<ModelFlag>> plushFlags) {
		Map<String, Set<Set<ModelFlag>>> validTexCombos = new HashMap<>();
		for (String filename : textureFiles) {
			Matcher m = TEXTURE_PATTERN.matcher(filename);
			if (!m.matches()) continue; // silently skip non-pokedoll files
			// A squeak texture re-skins a variant that already exists; it is never a variant of its own,
			// so it must neither invent a pokemon nor mark a flag combination as having a valid texture.
			if (isSqueakTexture(m.group(1))) continue;

			ParseResult result = parseSuffixes(m.group(1));
			if (result.name().isEmpty()) continue;

			String name = result.name().toLowerCase(Locale.ROOT);

			if (plushFlags.containsKey(name)) {
				plushFlags.get(name).addAll(result.flags());
				// Record this flag combination as having a valid texture
				Set<ModelFlag> texCombo = result.flags().isEmpty()
						? Collections.emptySet()
						: EnumSet.copyOf(result.flags());
				validTexCombos.computeIfAbsent(name, k -> new HashSet<>()).add(texCombo);
			} else {
				LOGGER.info("Texture '{}' has no matching model for plush: {}", filename, result.name());
			}
		}
		return validTexCombos;
	}

	/**
	 * Whether {@code body} (a pokedoll texture file name minus the {@code plush_} prefix and the
	 * {@code .png} extension) names a squeak texture, e.g. {@code pikachu__shiny_squeak_2_texture}.
	 */
	public static boolean isSqueakTexture(String body) {
		PlushNames.Parsed parsed = PlushNames.parse(stripTextureSuffix(body).toLowerCase(Locale.ROOT));
		return parsed != null && PlushNames.isSqueakMarker(parsed.marker());
	}

	/**
	 * Parses animation files into base and variant animation maps.
	 * Naming: {@code plush_<name>.animation.json} = base animation,
	 * {@code plush_<name>__<flags>.animation.json} = variant animation (see {@link PlushNames}).
	 */
	private static AnimationScan parseAnimations(Set<String> animationFiles) {
		Map<String, Boolean> baseAnimations = new HashMap<>();
		Map<String, Map<ModelFlag, Boolean>> variantAnimations = new HashMap<>();

		for (String filename : animationFiles) {
			Matcher m = ANIMATION_PATTERN.matcher(filename);
			if (!m.matches()) continue;

			ParseResult result = parseSuffixes(m.group(1));
			if (result.name().isEmpty()) continue;

			String name = result.name().toLowerCase(Locale.ROOT);

			if (result.flags().isEmpty()) {
				// Base animation (e.g. plush_froslass.animation.json)
				baseAnimations.put(name, true);
			} else {
				// Variant animation (e.g. plush_calyrex__animated.animation.json)
				Map<ModelFlag, Boolean> variants = variantAnimations.computeIfAbsent(name, k -> new EnumMap<>(ModelFlag.class));
				for (ModelFlag flag : result.flags()) {
					variants.put(flag, true);
				}
			}
		}
		return new AnimationScan(baseAnimations, variantAnimations);
	}

	/** Whether a flagless base geo model exists for {@code name}. */
	private static boolean hasBaseModel(Set<String> modelFiles, String name) {
		return modelFiles.stream().anyMatch(f -> {
			Matcher m = MODEL_PATTERN.matcher(f);
			if (!m.matches()) return false;
			ParseResult r = parseSuffixes(m.group(1));
			return r.name().equalsIgnoreCase(name) && r.flags().isEmpty();
		});
	}

	/** Whether a flag-variant geo model (e.g. {@code plush_sinistea__antique.geo.json}) exists for {@code name}. */
	private static boolean hasAnyVariantModel(Set<String> modelFiles, String name) {
		return modelFiles.stream().anyMatch(f -> {
			Matcher m = MODEL_PATTERN.matcher(f);
			if (!m.matches()) return false;
			ParseResult r = parseSuffixes(m.group(1));
			return r.name().equalsIgnoreCase(name) && !r.flags().isEmpty();
		});
	}

	/**
	 * Builds the {@link PlushData} for one pokemon, merging with any previously-registered data
	 * (e.g. a built-in scan followed by a custom-pack scan).
	 */
	private static PlushData buildPlushData(String name, Set<ModelFlag> detectedFlags,
			Set<Set<ModelFlag>> texCombos, AnimationScan animScan,
			List<Set<ModelFlag>> requiredCombos, PlushData existing) {

		// GIGANTIC is always available
		detectedFlags.add(ModelFlag.GIGANTIC);

		// Build flag map
		Map<ModelFlag, Boolean> flagMap = new EnumMap<>(ModelFlag.class);
		for (ModelFlag flag : ModelFlag.values()) {
			flagMap.put(flag, detectedFlags.contains(flag));
		}

		// Build animation profile
		boolean hasBase = Boolean.TRUE.equals(animScan.base().get(name));
		Map<ModelFlag, Boolean> variants = animScan.variants().getOrDefault(name, new EnumMap<>(ModelFlag.class));
		AnimationProfile animProfile = new AnimationProfile(hasBase, variants);

		List<Set<ModelFlag>> combos = requiredCombos;

		// Merge with existing
		if (existing != null) {
			Map<ModelFlag, Boolean> merged = new EnumMap<>(ModelFlag.class);
			for (ModelFlag flag : ModelFlag.values()) {
				boolean existingVal = Boolean.TRUE.equals(existing.modelFlags().get(flag));
				boolean newVal = Boolean.TRUE.equals(flagMap.get(flag));
				merged.put(flag, existingVal || newVal);
			}
			flagMap = merged;

			// Merge animation profiles
			boolean mergedBase = existing.animationProfile().hasBaseAnimation() || hasBase;
			Map<ModelFlag, Boolean> mergedVariants = new EnumMap<>(ModelFlag.class);
			for (ModelFlag flag : ModelFlag.values()) {
				boolean ev = existing.animationProfile().hasVariant(flag);
				boolean nv = Boolean.TRUE.equals(variants.get(flag));
				if (ev || nv) mergedVariants.put(flag, true);
			}
			animProfile = new AnimationProfile(mergedBase, mergedVariants);

			// Merge combinations
			List<Set<ModelFlag>> mergedCombos = new ArrayList<>(existing.requiredCombinations());
			for (Set<ModelFlag> combo : combos) {
				if (!mergedCombos.contains(combo)) mergedCombos.add(combo);
			}
			combos = mergedCombos;

			// Merge valid texture combinations from both scans
			Set<Set<ModelFlag>> mergedTexCombos = new HashSet<>(existing.validTextureCombinations());
			mergedTexCombos.addAll(texCombos);
			texCombos = mergedTexCombos;
		}

		return new PlushData(flagMap, animProfile, combos, texCombos);
	}

	public static void scanAndRegisterFromResources() {
		ResourceManager resourceManager = Minecraft.getInstance().getResourceManager();

		Set<String> modelFileNames = AssetScanner.listResourceFilenames(resourceManager, "geo/block", ".geo.json", f -> true);
		Set<String> textureFileNames = AssetScanner.listResourceFilenames(resourceManager, "textures/block", ".png", f -> true);
		Set<String> animationFileNames = AssetScanner.listResourceFilenames(resourceManager, "animations/block", ".animation.json", f -> true);

		registerFromFileNames(modelFileNames, textureFileNames, animationFileNames, "resource");
	}

	/**
	 * Parses a file body (name minus {@code plush_} and extension) with {@link PlushNames#parse}.
	 * Malformed names and names with a marker (squeak frames, {@code state_N} assets) come back with an
	 * empty name, which every caller skips: markers never define a variant of their own.
	 */
	static ParseResult parseSuffixes(String body) {
		String lower = stripTextureSuffix(body).toLowerCase(Locale.ROOT);
		PlushNames.Parsed parsed = PlushNames.parse(lower);
		// Out-of-order flags are skipped too: the resolver only ever probes the canonical name.
		if (parsed == null || parsed.marker() != null || !parsed.canonicalBody().equals(lower)) {
			return new ParseResult("", EnumSet.noneOf(ModelFlag.class));
		}
		return new ParseResult(parsed.id(), parsed.flags());
	}

	private static String stripTextureSuffix(String body) {
		return body.toLowerCase(Locale.ROOT).endsWith("_texture") ? body.substring(0, body.length() - "_texture".length()) : body;
	}

	/** Logs pokedoll files whose names can't be parsed or aren't in canonical (alphabetical) flag order. */
	private static void warnAboutBadNames(Set<String> files, Pattern pattern) {
		for (String filename : files) {
			Matcher m = pattern.matcher(filename);
			if (!m.matches()) continue;
			String body = stripTextureSuffix(m.group(1)).toLowerCase(Locale.ROOT);
			PlushNames.Parsed parsed = PlushNames.parse(body);
			if (parsed == null) {
				LOGGER.warn("Ignoring '{}': not a valid plushie file name (plush_<id>[__<flags>][_texture])", filename);
			} else if (!parsed.canonicalBody().equals(body)) {
				LOGGER.warn("Ignoring '{}': flags must be in alphabetical order (expected plush_{})", filename, parsed.canonicalBody());
			}
		}
	}

	record ParseResult(String name, Set<ModelFlag> flags) {}

	/** Base and variant animation availability, keyed by pokemon name. */
	record AnimationScan(Map<String, Boolean> base, Map<String, Map<ModelFlag, Boolean>> variants) {}
}
