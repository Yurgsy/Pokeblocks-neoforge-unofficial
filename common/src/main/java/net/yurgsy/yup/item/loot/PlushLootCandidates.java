package net.yurgsy.yup.item.loot;

import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.RarityScoreCalculator;
import net.yurgsy.yup.item.RarityScoreCalculator.ScoredVariant;
import net.yurgsy.yup.plush.ModelFlag;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The single list of {@code (pokemon, flags)} doll variants that may come out of a
 * random source, with the integer weight and loot group each one carries.
 * <p>
 * Both consumers of this list must agree exactly, or a datapack's {@code yup:random_plush}
 * roll would drift from the mod's own chest injection:
 * <ul>
 *   <li>{@link LootTableItemMap} turns every candidate into a weighted {@code ItemStack} entry for
 *       the injected loot pools;</li>
 *   <li>{@link PlushLootRolls} picks one candidate at loot-roll time for the
 *       {@code yup:random_plush} function.</li>
 * </ul>
 * This class therefore owns the filtering (no {@link PlushRarity#NONE} tier, the config's
 * {@code excluded_plushes}, the add-on {@code excludesFromLoot} hook via
 * {@link YupConfig#isPlushExcludedFromLoot}) and the weight scaling, and deliberately touches
 * no item or registry object so it stays usable from headless unit tests.
 */
public final class PlushLootCandidates {

	private PlushLootCandidates() {}

	/** A doll variant that may be rolled, with its resolved tier, loot weight and loot group. */
	public record PlushCandidate(String plush, Set<ModelFlag> flags, PlushRarity rarity, int weight, String group) {}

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
	 * {@link PlushRarity#NONE} (the {@code plush_rarity.json} way of saying "never in loot"), variants
	 * whose tier has weight 0 in {@code rarity_weights.json}, and variants the config excludes. Each candidate is tagged with the {@code loot_groups.json} group
	 * it is routed to ({@link LootTableItemMap#DEFAULT_GROUP} when none).
	 *
	 * @param excludedFlags flags that disqualify a variant (normally {@link YupConfig#getExcludedLootFlags()})
	 */
	public static List<PlushCandidate> plushes(Set<ModelFlag> excludedFlags) {
		List<PlushCandidate> candidates = new ArrayList<>();
		for (ScoredVariant variant : RarityScoreCalculator.computeAllVariants(excludedFlags)) {
			if (variant.rarity() == PlushRarity.NONE) continue;
			// Weight 0 (the tier's weight is 0 in rarity_weights.json) means "never in loot".
			if (variant.weight() <= 0) continue;
			if (YupConfig.isPlushExcludedFromLoot(variant.plush(), variant.flags())) continue;
			candidates.add(new PlushCandidate(variant.plush(), variant.flags(), variant.rarity(),
					lootWeight(variant.weight()), groupOf(variant.plush(), variant.flags())));
		}
		return candidates;
	}

	/** The loot group a doll is routed to, or {@link LootTableItemMap#DEFAULT_GROUP}. */
	public static String groupOf(String plush, Set<ModelFlag> flags) {
		LootGroup group = LootGroupConfig.groupForPlush(plush, flags);
		return group == null ? LootTableItemMap.DEFAULT_GROUP : group.name();
	}
}
