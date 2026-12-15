package net.yurgsy.yup;

import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.item.RarityScoreCalculator;
import net.yurgsy.yup.item.loot.LootGroup;
import net.yurgsy.yup.item.loot.LootGroupConfig;
import net.yurgsy.yup.item.loot.LootInjector;
import net.yurgsy.yup.item.loot.LootTableItemMap;
import net.yurgsy.yup.item.loot.YupLootRegistry;
import net.yurgsy.yup.platform.YupPlatform;
import net.yurgsy.yup.interaction.PlushInteractions;
import net.yurgsy.yup.recipe.YupRecipeSerializers;
import net.yurgsy.yup.registry.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

public final class Yup {

	public static final String MOD_ID = "pokeblocks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static final YupPlatform COMMON_PLATFORM = ServiceLoader.load(YupPlatform.class).findFirst().orElseThrow();

	private static Map<String, List<LootTableItemMap.LootEntry>> groupedEntries;
	private static final Map<String, LootPool> cachedLootPools = new HashMap<>();

	/**
	 * Returns the loot entries for every group, keyed by group name. The default global pool
	 * is under {@link LootTableItemMap#DEFAULT_GROUP}; named groups (from {@code loot_groups.json})
	 * hold only the dolls routed to them.
	 */
	public static Map<String, List<LootTableItemMap.LootEntry>> getGroupedLootEntries() {
		if (groupedEntries == null) {
			groupedEntries = LootTableItemMap.build(YupConfig.getExcludedLootFlags());
		}
		return groupedEntries;
	}

	/** Returns the loot entries for the default global pool. */
	public static List<LootTableItemMap.LootEntry> getLootEntries() {
		return getGroupedLootEntries().getOrDefault(LootTableItemMap.DEFAULT_GROUP, List.of());
	}

	/**
	 * Returns every loot entry that can actually drop from the given table — the default pool's
	 * entries if the table is a standard configured table, plus the entries of any named group
	 * whose tables match. Used for diagnostics (e.g. the {@code intable} command).
	 */
	public static List<LootTableItemMap.LootEntry> getLootEntriesFor(ResourceLocation tableId) {
		List<LootTableItemMap.LootEntry> result = new ArrayList<>();
		Map<String, List<LootTableItemMap.LootEntry>> grouped = getGroupedLootEntries();

		if (LootInjector.matchesDefaultTables(tableId)) {
			result.addAll(grouped.getOrDefault(LootTableItemMap.DEFAULT_GROUP, List.of()));
		}
		for (LootGroup group : LootGroupConfig.getGroups()) {
			if (group.matchesTable(tableId)) {
				result.addAll(grouped.getOrDefault(group.name(), List.of()));
			}
		}
		return result;
	}

	/**
	 * Returns the cached {@link LootPool} for a single group, or {@code null} if that group has
	 * no entries. The same instance is reused across tables: a {@link LootPool} is effectively
	 * immutable once built, so sharing it is safe and avoids rebuilding it per table-open event.
	 */
	public static LootPool getLootPool(String group) {
		if (cachedLootPools.containsKey(group)) {
			return cachedLootPools.get(group);
		}
		LootPool pool = LootInjector.buildPool(getGroupedLootEntries().get(group), resolveDropChance(group));
		cachedLootPools.put(group, pool);
		return pool;
	}

	/**
	 * Resolves the drop chance for a group: the default pool uses the global {@code [loot]
	 * drop_chance}, while a named group uses its own {@code drop_chance} override (falling back
	 * to the global default when it doesn't specify one).
	 */
	private static float resolveDropChance(String group) {
		if (LootTableItemMap.DEFAULT_GROUP.equals(group)) {
			return YupConfig.getLootDropChance();
		}
		for (LootGroup g : LootGroupConfig.getGroups()) {
			if (g.name().equals(group)) {
				return g.resolveDropChance();
			}
		}
		return YupConfig.getLootDropChance();
	}

	/**
	 * Call this when config reloads to force the loot map to rebuild
	 * with updated settings.
	 */
	public static void invalidateLootMap() {
		groupedEntries = null;
		cachedLootPools.clear();
		RarityScoreCalculator.invalidateTotalWeightCache();
	}

	public static void doRegistrations() {
		PlushRegistry.init();
		CustomDecorationRegistry.init();
		BlockRegistry.init();
		DecorativeRegistry.init();
		EntityRegistry.init();
		BlockEntityRegistry.init();
		ItemRegistry.init();
		ItemGroupRegistry.init();
		SoundRegistry.init();
		YupRecipeSerializers.init();
		YupLootRegistry.init();
		PlushInteractions.init();
	}
}
