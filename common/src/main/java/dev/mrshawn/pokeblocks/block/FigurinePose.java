package dev.mrshawn.pokeblocks.block;

/**
 * A procedural static pose for figurine-style plushie models (the former figurines, which ship no
 * animation files): the authored idle pose, a sit fold, a mid-stride walk frame and a strike punch.
 * <p>
 * Not used right now. The figurine block that applied these was removed; its renderer (cube-level, for
 * rigid one-bone figures) and model (bone-level, for figures with real limb bones) are kept in
 * {@code archive/poses/} as the reference for wiring poses into plushies later (as a model-type flag or
 * as states).
 */
public enum FigurinePose {

	STANDING,
	SITTING,
	WALKING,
	STRIKING;

	private static final FigurinePose[] VALUES = values();

	/** The next pose in the cycle (wraps back to {@link #STANDING}). */
	public FigurinePose next() {
		return VALUES[(ordinal() + 1) % VALUES.length];
	}

	/** The pose for a stored ordinal; out-of-range values (older/newer saves) fall back to standing. */
	public static FigurinePose byId(int id) {
		return id >= 0 && id < VALUES.length ? VALUES[id] : STANDING;
	}
}
