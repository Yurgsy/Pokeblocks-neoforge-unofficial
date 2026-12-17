package net.yurgsy.yup.item.loot;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.PlushRarity;
import net.yurgsy.yup.item.YupItemData;
import net.yurgsy.yup.item.custom.DecorativeItem;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.DecorativeRegistry;
import net.minecraft.world.item.ItemStack;

import java.util.*;

/**
 * Builds the complete map of all valid Pokedoll variants to their
 * rarity-derived loot chances, with support for filtering out
 * unwanted ModelFlags.
 */
public class LootTableItemMap {

    /**
     * Map key used for the default global pool — the entries that are injected into the
     * standard configured loot tables (everything not routed to a named {@link LootGroup}).
     */
    public static final String DEFAULT_GROUP = "";

    /**
     * A loot entry pairing an ItemStack with its integer weight for weighted selection.
     */
    public record LootEntry(ItemStack stack, int weight) {}

    /**
     * Builds the loot entries from all valid variants, partitioned by loot group. Entries that
     * belong to a named {@link LootGroup} (see {@code loot_groups.json}) are placed under that
     * group's name and removed from the default pool; everything else goes under
     * {@link #DEFAULT_GROUP}. Within each partition, rarity weights drive weighted selection.
     *
     * @param excludedFlags flags that disqualify a variant from loot tables
     * @return map of group name to its loot entries (default pool under {@link #DEFAULT_GROUP})
     */
    public static Map<String, List<LootEntry>> build(Set<ModelFlag> excludedFlags) {
        Map<String, List<LootEntry>> grouped = new LinkedHashMap<>();
        grouped.put(DEFAULT_GROUP, new ArrayList<>());

        // Dolls: the eligible variants, their weights and their group routing all come from
        // PlushLootCandidates so the yup:random_plush loot function rolls exactly this distribution.
        for (PlushLootCandidates.PlushCandidate candidate : PlushLootCandidates.plushes(excludedFlags)) {
            ItemStack stack = PlushItem.createPlush(candidate.plush(), candidate.flags().toArray(ModelFlag[]::new));
            grouped.computeIfAbsent(candidate.group(), k -> new ArrayList<>()).add(new LootEntry(stack, candidate.weight()));
        }

        // Add decorative block entries. Rarity and flag-variant enumeration are resolved through
        // DecorativeItem (the single source of truth shared with the creative tab and tooltips), so
        // shiny/gigantic variants always get a rarity (override first, then flag-based fallback)
        // without needing an explicit plush_rarity.json entry. NBT variants (e.g. head counts) are
        // intentionally left at their default here so they don't multiply loot weight.
        for (DecorativeRegistry.DecorativeEntry decorative : DecorativeRegistry.ALL_ENTRIES) {
            String id = decorative.definition().id();
            String blockEntityId = YupItemData.blockEntityId(id);

            for (Set<ModelFlag> flags : DecorativeItem.validFlagCombinations(decorative.definition().supportedFlags())) {
                boolean hasExcluded = false;
                for (ModelFlag flag : flags) {
                    if (excludedFlags.contains(flag)) { hasExcluded = true; break; }
                }
                if (hasExcluded) continue;

                PlushRarity rarity = DecorativeItem.resolveRarity(id, flags);
                if (rarity == null || rarity == PlushRarity.NONE) continue;
                if (rarity.getWeight() <= 0) continue; // tier weight 0: never in loot
                if (YupConfig.isPlushExcludedFromLoot(id, flags)) continue;

                int lootWeight = PlushLootCandidates.lootWeight(rarity.getWeight());
                ItemStack stack = DecorativeItem.createStack(decorative.item().get(), blockEntityId, flags);
                addToGroup(grouped, id, flags, new LootEntry(stack, lootWeight));
            }
        }

        int total = grouped.values().stream().mapToInt(List::size).sum();
        Yup.LOGGER.info("[YUP] Built loot entry list: {} variants across {} group(s) {} (excluded flags: {}, excluded plushes: {})",
                total, grouped.size(), grouped.keySet(), excludedFlags, YupConfig.getExcludedLootPlushes());
        return grouped;
    }

    /**
     * Routes a loot entry into the partition for the group its doll belongs to, or the default
     * pool if the doll is not assigned to any {@link LootGroup}.
     */
    private static void addToGroup(Map<String, List<LootEntry>> grouped, String plush,
                                   Set<ModelFlag> flags, LootEntry entry) {
        LootGroup group = LootGroupConfig.groupForPlush(plush, flags);
        String key = group == null ? DEFAULT_GROUP : group.name();
        grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
    }
}