package dev.mrshawn.pokeblocks.client.model;

import dev.mrshawn.pokeblocks.pokemon.ModelFlag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * The resolved files a plushie variant is drawn with, shared by the placed-block model, the item model
 * and the chunk mesh so they always agree. Resolved once per {@link dev.mrshawn.pokeblocks.pokemon.PlushVariant}
 * by {@link PokeblocksAssetResolver#pokedollAppearance} and cached until the next resource reload.
 * <p>
 * Deliberately left out, because the draw paths differ on purpose or the value changes per frame: the
 * squeak texture (block only, depends on the squeak counter), the render type (block uses the doll
 * atlas, item uses its own), scale and the hitbox pose.
 *
 * @param id        the validated id: the requested one, or the placeholder when its model is missing
 * @param flags     the variant's active flags
 * @param model     the geo file (flag variant, else base)
 * @param texture   the most specific matching texture (else the placeholder texture)
 * @param animation the idle animation, or {@code null} when the id has no registry data (callers fall
 *                  back to the empty animation)
 */
public record PlushAppearance(String id, Set<ModelFlag> flags, ResourceLocation model, ResourceLocation texture,
							  @Nullable ResourceLocation animation) {

	/** The no-op animation GeckoLib plays when a doll has nothing to pose. */
	public static final ResourceLocation EMPTY_ANIMATION = PokeblocksAssetResolver.loc("animations/block/empty.animation.json");

	/** {@link #animation}, or the empty animation. */
	public ResourceLocation animationOrEmpty() {
		return animation != null ? animation : EMPTY_ANIMATION;
	}
}
