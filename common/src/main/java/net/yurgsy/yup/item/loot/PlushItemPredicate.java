package net.yurgsy.yup.item.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Item sub-predicate {@code pokeblocks:doll}: matches pokedoll stacks by what they are, for
 * advancement criteria, loot conditions and anything else that takes an {@code ItemPredicate}.
 * <pre>
 * "predicates": { "pokeblocks:doll": { "pokemon": ["applin"], "flags": ["shiny"] } }
 * "predicates": { "pokeblocks:doll": { "forbidden_flags": ["gigantic"] } }
 * </pre>
 * <ul>
 *   <li>{@code pokemon} — optional name list, matched case-insensitively against the registry keys.</li>
 *   <li>{@code flags} — every listed flag must be set on the stack.</li>
 *   <li>{@code forbidden_flags} — none of the listed flags may be set.</li>
 * </ul>
 * Flags are read through {@link YupItemData}, so a stack is matched by its stored component, not
 * by its display name; a bare pokedoll with no component reads as the default pokemon, exactly as the
 * item itself treats it.
 */
public record PlushItemPredicate(Optional<List<String>> plush, Set<ModelFlag> flags, Set<ModelFlag> forbiddenFlags)
		implements ItemSubPredicate {

	public static final Codec<PlushItemPredicate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.listOf().optionalFieldOf("pokemon").forGetter(PlushItemPredicate::plush),
			PlushLootRolls.FLAG_SET_CODEC.optionalFieldOf("flags", Set.of()).forGetter(PlushItemPredicate::flags),
			PlushLootRolls.FLAG_SET_CODEC.optionalFieldOf("forbidden_flags", Set.of()).forGetter(PlushItemPredicate::forbiddenFlags)
	).apply(instance, PlushItemPredicate::new));

	@Override
	public boolean matches(ItemStack stack) {
		if (stack.getItem() instanceof PlushItem) {
			return matchesPlush(YupItemData.readString(stack, YupItemData.KEY_PLUSH, ModSettings.DEFAULT_PLUSH),
					YupItemData.readActiveFlags(stack));
		}
		return false;
	}

	/** Whether a pokedoll of this species with these active flags matches; see the class docs. */
	public boolean matchesPlush(String plushName, Set<ModelFlag> activeFlags) {
		if (plush.isPresent() && !containsIgnoreCase(plush.get(), plushName)) return false;
		if (!activeFlags.containsAll(flags)) return false;
		for (ModelFlag forbidden : forbiddenFlags) {
			if (activeFlags.contains(forbidden)) return false;
		}
		return true;
	}

	private static boolean containsIgnoreCase(List<String> names, String name) {
		String wanted = name.toLowerCase(Locale.ROOT);
		for (String candidate : names) {
			if (candidate.toLowerCase(Locale.ROOT).equals(wanted)) return true;
		}
		return false;
	}
}
