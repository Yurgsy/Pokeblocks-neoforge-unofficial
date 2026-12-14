package dev.mrshawn.pokeblocks.item.loot;

import dev.mrshawn.pokeblocks.config.PokeblocksConfig;
import dev.mrshawn.pokeblocks.item.DollRarity;
import dev.mrshawn.pokeblocks.item.RarityScoreCalculator;
import dev.mrshawn.pokeblocks.item.RarityScoreCalculator.DollVariant;
import dev.mrshawn.pokeblocks.pokemon.ModelFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The single list of {@code (pokemon, flags)} doll variants that may come out of a
 * random source, with the integer weight and loot group each one carries.
 * <p>
 * Both consumers of this list must agree exactly, or a datapack's {@code pokeblocks:random_doll}
 * roll would drift from the mod's own chest injection:
 * <ul>
 *   <li>{@link LootTableItemMap} turns every candidate into a weighted {@code ItemStack} entry for
 *       the injected loot pools;</li>
 *   <li>{@link DollLootRolls} picks one candidate at loot-roll time for the
 *       {@code pokeblocks:random_doll} function.</li>
 * </ul>
 * This class therefore owns the filtering (no {@link DollRarity#NONE} tier, the config's
 * {@code excluded_dolls}, the add-on {@code excludesFromLoot} hook via
 * {@link PokeblocksConfig#isDollExcludedFromLoot}) and the weight scaling, and deliberately touches
 * no item or registry object so it stays usable from headless unit tests.
 */
public final class DollLootCandidates {

	private DollLootCandidates() {}

	/** A doll variant that may be rolled, with its resolved tier, loot weight and loot group. */
	public record DollCandidate(String pokemon, Set<ModelFlag> flags, DollRarity rarity, int weight, String group) {}

	/**
	 * Converts a fractional rarity weight to the integer weight loot pools need, scaled so relative
	 * differences between tiers survive the rounding (a {@code 0.3} vs {@code 0.07} split stays 30:7).
	 */
	public static int lootWeight(double weight) {
		return Math.max(1, (int) (weight * 100));
	}

	/**
	 * Every doll variant eligible for random sources: all valid flag combinations of every registered
	 * pokemon, minus variants carrying an excluded flag, variants whose tier resolves to
	 * {@link DollRarity#NONE} (the {@code doll_rarity.json} way of saying "never in loot") and variants
	 * the config or an add-on excludes. Each candidate is tagged with the {@code loot_groups.json} group
	 * it is routed to ({@link LootTableItemMap#DEFAULT_GROUP} when none).
	 *
	 * @param excludedFlags flags that disqualify a variant (normally {@link PokeblocksConfig#getExcludedLootFlags()})
	 */
	public static List<DollCandidate> dolls(Set<ModelFlag> excludedFlags) {
		List<DollCandidate> candidates = new ArrayList<>();
		for (DollVariant variant : RarityScoreCalculator.computeAllVariants(excludedFlags)) {
			if (variant.rarity() == DollRarity.NONE) continue;
			if (PokeblocksConfig.isDollExcludedFromLoot(variant.pokemon(), variant.flags())) continue;
			candidates.add(new DollCandidate(variant.pokemon(), variant.flags(), variant.rarity(),
					lootWeight(variant.weight()), groupOf(variant.pokemon(), variant.flags())));
		}
		return candidates;
	}

	/** The loot group a doll is routed to, or {@link LootTableItemMap#DEFAULT_GROUP}. */
	public static String groupOf(String pokemon, Set<ModelFlag> flags) {
		LootGroup group = LootGroupConfig.groupForDoll(pokemon, flags);
		return group == null ? LootTableItemMap.DEFAULT_GROUP : group.name();
	}
}
