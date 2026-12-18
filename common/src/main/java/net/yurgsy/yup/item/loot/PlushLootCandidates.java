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
 * The single list of {@code (plush, flags)} variants that may come out of a random source, with the
 * integer weight and loot group each one carries. {@link PlushLootRolls} picks from it at loot-roll
 * time for the {@code yup:random_plush} function, which is also what the mod injects into chests, so
 * chests and datapacks always roll the same distribution from the current config.
 * <p>
 * This class owns the filtering (no {@link PlushRarity#NONE} tier, tier weight 0, the config's
 * {@code excluded_plushes}, the add-on {@code excludesFromLoot} hook via
 * {@link YupConfig#isPlushExcludedFromLoot}) and the weight scaling, and deliberately touches no item
 * or registry object so it stays usable from headless unit tests. Decorative blocks need the item
 * registry and live in {@link DecorativeLootCandidates}.
 */
public final class PlushLootCandidates {

	/** The group name of the default pool: everything not routed to a named {@link LootGroup}. */
	public static final String DEFAULT_GROUP = "";

	private PlushLootCandidates() {}

	/** Something a random roll can produce: a plush variant or a decorative variant. */
	public sealed interface LootCandidate permits PlushCandidate, DecorativeCandidate {
		/** The plush id or decorative id. */
		String id();
		Set<ModelFlag> flags();
		PlushRarity rarity();
		int weight();
		/** The {@code loot_groups.json} group it is routed to, or {@link #DEFAULT_GROUP}. */
		String group();
	}

	/** A plush variant that may be rolled, with its resolved tier, loot weight and loot group. */
	public record PlushCandidate(String plush, Set<ModelFlag> flags, PlushRarity rarity, int weight, String group)
			implements LootCandidate {
		@Override
		public String id() {
			return plush;
		}
	}

	/** A decorative block variant that may be rolled (see {@link DecorativeLootCandidates}). */
	public record DecorativeCandidate(String id, Set<ModelFlag> flags, PlushRarity rarity, int weight, String group)
			implements LootCandidate {}

	// Read by loot rolls and written by reloads, both on the server thread; volatile so other
	// threads (commands run from the console) see a complete list.
	private static volatile List<PlushCandidate> current;

	/**
	 * {@link #plushes} for the current config, cached until {@link #invalidate}. Every loot roll reads
	 * this, so it must not rebuild the variant list each time.
	 */
	public static List<PlushCandidate> current() {
		List<PlushCandidate> cached = current;
		if (cached == null) {
			cached = List.copyOf(plushes(YupConfig.getExcludedLootFlags()));
			current = cached;
		}
		return cached;
	}

	/** Drops the cached list; call after the config or the plush registry changed. */
	public static void invalidate() {
		current = null;
	}

	/**
	 * Converts a fractional rarity weight to the integer weight loot pools need, scaled so relative
	 * differences between tiers survive the rounding (a {@code 0.3} vs {@code 0.07} split stays 30:7).
	 */
	public static int lootWeight(double weight) {
		return Math.max(1, (int) (weight * 100));
	}

	/**
	 * Every plush variant eligible for random sources: all valid flag combinations of every registered
	 * plush, minus variants carrying an excluded flag, variants whose tier resolves to
	 * {@link PlushRarity#NONE} (the {@code plush_rarity.json} way of saying "never in loot"), variants
	 * whose tier has weight 0 in {@code rarity_weights.json}, and variants the config excludes. Each
	 * candidate is tagged with the {@code loot_groups.json} group it is routed to ({@link #DEFAULT_GROUP}
	 * when none). Not cached; loot rolls use {@link #current}.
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

	/** The loot group a plush or decorative variant is routed to, or {@link #DEFAULT_GROUP}. */
	public static String groupOf(String id, Set<ModelFlag> flags) {
		LootGroup group = LootGroupConfig.groupForPlush(id, flags);
		return group == null ? DEFAULT_GROUP : group.name();
	}
}
