package net.yurgsy.yup.item.loot;

import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.custom.DecorativeItem;
import net.yurgsy.yup.item.loot.PlushLootCandidates.DecorativeCandidate;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.DecorativeRegistry;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The decorative block variants (applin basket, eiscue head, ...) that may drop from the mod's chest
 * pools, next to the plushes from {@link PlushLootCandidates}. Rarity and flag combinations come from
 * {@link DecorativeItem} (shared with the creative tab and tooltips): a decorative with no
 * {@code plush_rarity.json} override and no rarity-bearing flag has no tier and never drops. NBT
 * variants (e.g. head counts) stay at their default so they don't multiply the loot weight.
 * <p>
 * Kept apart from {@link PlushLootCandidates} because it needs the item registry.
 */
public final class DecorativeLootCandidates {

	private DecorativeLootCandidates() {}

	private static volatile List<DecorativeCandidate> current;

	/** The eligible decorative variants for the current config, cached until {@link #invalidate}. */
	public static List<DecorativeCandidate> current() {
		List<DecorativeCandidate> cached = current;
		if (cached == null) {
			cached = List.copyOf(build(YupConfig.getExcludedLootFlags()));
			current = cached;
		}
		return cached;
	}

	/** Drops the cached list; call after the config changed. */
	public static void invalidate() {
		current = null;
	}

	/** A stack of the rolled decorative variant, or {@link ItemStack#EMPTY} if it is no longer registered. */
	public static ItemStack createStack(DecorativeCandidate candidate) {
		DecorativeRegistry.DecorativeEntry entry = DecorativeRegistry.getById(candidate.id());
		if (entry == null) return ItemStack.EMPTY;
		return DecorativeItem.createStack(entry.item().get(), YupItemData.blockEntityId(candidate.id()), candidate.flags());
	}

	private static List<DecorativeCandidate> build(Set<ModelFlag> excludedFlags) {
		List<DecorativeCandidate> candidates = new ArrayList<>();
		for (DecorativeRegistry.DecorativeEntry decorative : DecorativeRegistry.ALL_ENTRIES) {
			String id = decorative.definition().id();
			for (Set<ModelFlag> flags : DecorativeItem.validFlagCombinations(decorative.definition().supportedFlags())) {
				if (flags.stream().anyMatch(excludedFlags::contains)) continue;

				PlushRarity rarity = DecorativeItem.resolveRarity(id, flags);
				if (rarity == null || rarity == PlushRarity.NONE) continue;
				if (rarity.getWeight() <= 0) continue; // tier weight 0: never in loot
				if (YupConfig.isPlushExcludedFromLoot(id, flags)) continue;

				candidates.add(new DecorativeCandidate(id, Set.copyOf(flags), rarity,
						PlushLootCandidates.lootWeight(rarity.getWeight()), PlushLootCandidates.groupOf(id, flags)));
			}
		}
		return candidates;
	}
}
