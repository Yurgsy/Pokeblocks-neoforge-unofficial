package dev.mrshawn.pokeblocks.client.renderer.animation;

import dev.mrshawn.pokeblocks.block.entity.custom.PokedollBlockEntity;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;

import java.util.Map;
import java.util.Set;

public class AnimationResolver {

	public enum AnimationType {
		VARIANT,
		BASE,
		NONE
	}

	/**
	 * Resolves which animation type to use.
	 *
	 * - VARIANT: an active flag has a specific animation file (e.g. calyrex + animated flag)
	 * - BASE: a base animation exists to pose the model (e.g. froslass always needs posing)
	 * - NONE: no animation needed
	 */
	public static AnimationType resolve(String pokemon, Set<ModelFlag> flags, AnimationProfile profile) {
		if (profile == null) return AnimationType.NONE;

		// Check if any active flag has a variant animation
		for (ModelFlag flag : flags) {
			if (profile.hasVariant(flag)) {
				return AnimationType.VARIANT;
			}
		}

		// Base animation for posing
		if (profile.hasBaseAnimation()) {
			return AnimationType.BASE;
		}

		return AnimationType.NONE;
	}

	/** {@link #resolve(String, Set, AnimationProfile)} for a placed doll's active flags. */
	public static AnimationType resolve(String pokemon, PokedollBlockEntity entity, AnimationProfile profile) {
		return resolve(pokemon, entity.variant().flags(), profile);
	}

	/** {@link #resolve(String, Set, AnimationProfile)} for a flag map; only {@code true} entries count. */
	public static AnimationType resolve(String pokemon, Map<ModelFlag, Boolean> flags, AnimationProfile profile) {
		if (profile == null) return AnimationType.NONE;
		for (Map.Entry<ModelFlag, Boolean> entry : flags.entrySet()) {
			if (Boolean.TRUE.equals(entry.getValue()) && profile.hasVariant(entry.getKey())) {
				return AnimationType.VARIANT;
			}
		}
		return profile.hasBaseAnimation() ? AnimationType.BASE : AnimationType.NONE;
	}
}
