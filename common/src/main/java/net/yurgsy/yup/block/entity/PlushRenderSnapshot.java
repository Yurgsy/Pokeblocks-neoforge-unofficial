package net.yurgsy.yup.block.entity;

import net.yurgsy.yup.plush.ModelFlag;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * The immutable, thread-safe view of a pokedoll block entity that the chunk-mesh path reads while a
 * chunk section compiles on a worker thread: which doll it is and whether it is currently
 * {@link PlushRenderMode#BAKED}. Published through a volatile field on the block entity (and, on
 * Fabric, through {@code RenderDataBlockEntity#getRenderData}); the block entity swaps in a fresh
 * record whenever any of this changes and marks its section dirty, so a compile never sees a
 * half-updated doll.
 */
public record PlushRenderSnapshot(String plush, Set<ModelFlag> flags, boolean baked) {

	public PlushRenderSnapshot(String plush, Set<ModelFlag> flags, boolean baked) {
		this.plush = plush;
		this.flags = flags.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(flags));
		this.baked = baked;
	}
}
