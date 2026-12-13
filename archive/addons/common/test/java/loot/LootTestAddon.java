package loot;

import dev.mrshawn.pokeblocks.addon.PokeblocksAddon;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;

import java.util.Set;

/**
 * Test-only add-on (listed in {@code META-INF/services} under the test resources) that keeps one doll out
 * of loot, so the tests can prove the loot API honours {@link PokeblocksAddon#excludesFromLoot} through
 * the real {@code ServiceLoader} path rather than a stand-in predicate.
 */
public final class LootTestAddon implements PokeblocksAddon {

	/** The doll this add-on excludes from every random source. */
	public static final String EXCLUDED_POKEMON = "luvdisc";

	@Override
	public boolean excludesFromLoot(String pokemon, Set<ModelFlag> flags) {
		return EXCLUDED_POKEMON.equals(pokemon);
	}
}
