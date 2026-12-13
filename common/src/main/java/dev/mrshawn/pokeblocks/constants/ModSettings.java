package dev.mrshawn.pokeblocks.constants;

import java.util.Set;

public class ModSettings {

	public static final String DOLL_ID = "pokedoll";
	/**
	 * The fallback doll: used for stacks/blocks with no species, unknown ids and missing models. Its files
	 * ({@code pokedoll_placeholder*}) are a copy of the substitute doll for now. Excluded from loot by default.
	 */
	public static final String DEFAULT_POKEMON = "placeholder";
	public static final float GIGANTIC_SCALE = 2.0f;

	public static final String FIGURINE_ID = "figurine";
	public static final String DEFAULT_FIGURINE = "doncheadle";
	/** Every figurine geo names its display case this; renderers hide it and hitboxes exclude it. */
	public static final String FIGURINE_BOX_BONE = "box";

	/**
	 * Bones a plushie only shows when it is sealed (its display case and anything that belongs to it).
	 * The sealed trait doesn't exist yet, so plushies always hide these bones, and their subtrees, in
	 * every render path (block, item, chunk mesh) and leave them out of the hitbox. Add new names here.
	 */
	public static final Set<String> PLUSH_SEALED_BONES = Set.of(FIGURINE_BOX_BONE);

	/**
	 * Registry id of the single, generic data-driven custom-decoration block/item/block-entity.
	 * The specific decoration is a string id stored in NBT and resolved by id at render time
	 * (mirrors {@link #FIGURINE_ID}).
	 */
	public static final String CUSTOM_DECORATION_ID = "custom_decoration";
	/** Fallback decoration id used when a stack/block-entity has no decoration set or its assets are missing. */
	public static final String DEFAULT_DECORATION = "missing";

}
