package net.yurgsy.yup.block.entity;

/**
 * Which path draws a placed pokedoll on the client.
 * <p>
 * Every doll block renders as {@code RenderShape.MODEL} <em>and</em> keeps its GeckoLib block-entity
 * renderer registered; the two paths look at the doll's current mode and exactly one of them draws it:
 * <ul>
 *   <li>{@link #BAKED}: the doll's posed geometry is emitted into the chunk mesh by the doll's baked
 *       model ({@code ChunkPlushModel}) and the block-entity renderer skips it. Costs nothing per frame —
 *       a wall of still dolls is as cheap as a wall of fence posts. Only dolls whose idle animation is a
 *       static pose, that fit near their block and have a block-atlas texture qualify.</li>
 *   <li>{@link #LIVE}: the GeckoLib block-entity renderer draws it every frame as before — needed while
 *       the doll squishes, turns toward the compendium camera or a laser dot, or when its model genuinely
 *       animates / is gigantic / can't be baked.</li>
 * </ul>
 * Decided per doll on the client by {@code PlushRenderModes}; a flip re-meshes the doll's chunk section.
 */
public enum PlushRenderMode {
	LIVE,
	BAKED
}
