package dev.mrshawn.pokeblocks.pokemon;

import dev.mrshawn.pokeblocks.compendium.CompendiumVariantKey;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * What a plushie is: its id and its active flags. The one value shared by the block entity, the item
 * and the render snapshot, with the one serializer for the doll NBT format:
 * <pre>
 *   { pokemon: "applin", shiny: 1b, gigantic: 1b }   (plus "id" on items and block entities)
 * </pre>
 * Only {@code true} flags are written; a missing flag reads as {@code false}. This is the format the
 * wiki documents for datapacks ({@code block_entity_data}), so it must not change.
 * <p>
 * Immutable. The id keeps its case as stored (lower-casing it would change existing items' bytes and
 * stop them stacking); compare ids case-insensitively where it matters. A blank id becomes
 * {@link ModSettings#DEFAULT_POKEMON}.
 */
public record PlushVariant(String id, Set<ModelFlag> flags) {

	/** NBT key of the id (historical name). */
	public static final String KEY_ID = "pokemon";

	/** The fallback plushie with no flags. */
	public static final PlushVariant DEFAULT = new PlushVariant(null, Set.of());

	public PlushVariant {
		id = id == null || id.isEmpty() ? ModSettings.DEFAULT_POKEMON : id;
		flags = flags == null || flags.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(flags));
	}

	public static PlushVariant of(String id, ModelFlag... flags) {
		Set<ModelFlag> set = EnumSet.noneOf(ModelFlag.class);
		Collections.addAll(set, flags);
		return new PlushVariant(id, set);
	}

	public boolean has(ModelFlag flag) {
		return flags.contains(flag);
	}

	/** A copy with {@code flag} set or cleared. */
	public PlushVariant with(ModelFlag flag, boolean on) {
		if (has(flag) == on) return this;
		Set<ModelFlag> next = flags.isEmpty() ? EnumSet.noneOf(ModelFlag.class) : EnumSet.copyOf(flags);
		if (on) next.add(flag);
		else next.remove(flag);
		return new PlushVariant(id, next);
	}

	/** A copy with a different id (blank → the default plushie). */
	public PlushVariant withId(String newId) {
		return new PlushVariant(newId, flags);
	}

	/** A copy with exactly these flags. */
	public PlushVariant withFlags(Collection<ModelFlag> newFlags) {
		return new PlushVariant(id, newFlags == null ? Set.of() : Set.copyOf(newFlags));
	}

	// --- NBT --------------------------------------------------------------------------------------

	/**
	 * Reads the id and flags from a doll compound. Every flag not present (or {@code false}) reads as
	 * cleared, so reading a full update tag over an existing value never leaves a stale flag set.
	 * A missing or empty id reads as the default plushie.
	 */
	public static PlushVariant readFrom(CompoundTag tag) {
		String id = tag.contains(KEY_ID) ? tag.getString(KEY_ID) : null;
		Set<ModelFlag> flags = EnumSet.noneOf(ModelFlag.class);
		for (ModelFlag flag : ModelFlag.values()) {
			if (tag.getBoolean(flag.getTagName())) flags.add(flag);
		}
		return new PlushVariant(id, flags);
	}

	/** Writes the id and the {@code true} flags into {@code tag} (other keys are left alone). */
	public void writeTo(CompoundTag tag) {
		tag.putString(KEY_ID, id);
		for (ModelFlag flag : flags) {
			tag.putBoolean(flag.getTagName(), true);
		}
	}

	// --- Keys -------------------------------------------------------------------------------------

	/** The compendium progress key: lower-case id plus sorted flag names (see {@link CompendiumVariantKey}). */
	public String compendiumKey() {
		List<String> names = new ArrayList<>(flags.size());
		for (ModelFlag flag : flags) names.add(flag.getTagName());
		return CompendiumVariantKey.of(id, names);
	}
}
