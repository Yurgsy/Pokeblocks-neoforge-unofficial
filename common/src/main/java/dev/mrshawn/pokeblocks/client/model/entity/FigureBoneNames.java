package dev.mrshawn.pokeblocks.client.model.entity;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Bone-name heuristics for figurine geo models: which bones are limbs, arms or tails, and which side
 * they are on. Used to pose boxless figurine dolls ({@code FigurineModel}, {@link FigureSwingPlans}).
 */
public final class FigureBoneNames {
	private FigureBoneNames() {}

	private static final Set<String> LEG_KEYWORDS = Set.of("leg", "legs", "foot", "feet");
	private static final Set<String> ARM_KEYWORDS = Set.of("arm", "arms", "hand", "hands", "wing", "wings");
	private static final Set<String> TAIL_KEYWORDS = Set.of("tail", "tails");

	/** camelCase seams, so {@code leftLeg2} splits like {@code left_leg2} does. */
	private static final Pattern CAMEL_SEAM = Pattern.compile("(?<=[a-z0-9])(?=[A-Z])");
	private static final Pattern NON_LETTERS = Pattern.compile("[^a-z]+");

	public static boolean isLimb(String boneName) {
		for (String token : tokensOf(boneName)) {
			if (LEG_KEYWORDS.contains(token) || ARM_KEYWORDS.contains(token)) return true;
		}
		return false;
	}

	public static boolean isArm(String boneName) {
		for (String token : tokensOf(boneName)) {
			if (ARM_KEYWORDS.contains(token)) return true;
		}
		return false;
	}

	public static boolean isTail(String boneName) {
		for (String token : tokensOf(boneName)) {
			if (TAIL_KEYWORDS.contains(token)) return true;
		}
		return false;
	}

	public static boolean hasSide(String boneName) {
		String lower = boneName.toLowerCase(Locale.ROOT);
		return lower.contains("left") || lower.contains("right");
	}

	public static boolean isLeft(String boneName) {
		return boneName.toLowerCase(Locale.ROOT).contains("left");
	}

	/**
	 * The whole words of a bone name: split on non-letters and camelCase seams, digits dropped —
	 * {@code leftLeg2} becomes {@code left, leg} — so a figure bone like {@code charmander} never
	 * false-positives on {@code arm}.
	 */
	private static String[] tokensOf(String boneName) {
		return NON_LETTERS.split(CAMEL_SEAM.matcher(boneName).replaceAll("_").toLowerCase(Locale.ROOT));
	}
}
