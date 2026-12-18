package net.yurgsy.yup.item.loot;

import net.yurgsy.yup.config.YupConfig;
import net.yurgsy.yup.registry.ItemRegistry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The pools the mod adds to loot tables. Each pool holds one {@code yup:plush} entry with
 * {@link RandomPlushFunction#forPool}, so which plush or decorative comes out is decided when the
 * loot is rolled, from the current config. Which tables get a pool and the pool's drop chance are
 * decided when the loot tables load (server start and {@code /reload}).
 */
public final class LootInjector {

	private LootInjector() {}

	/**
	 * Every pool to add to the given loot table: the default pool if the table is one of the
	 * {@code [loot] loot_tables} in {@code config.toml}, and the pool of every {@link LootGroup}
	 * (from {@code loot_groups.json}) whose tables match. Each pool rolls against its own drop chance.
	 */
	public static List<LootPool> poolsFor(ResourceLocation tableId) {
		List<LootPool> pools = new ArrayList<>();
		if (matchesDefaultTables(tableId)) {
			pools.add(buildPool(Optional.empty(), YupConfig.getLootDropChance()));
		}
		for (LootGroup group : LootGroupConfig.getGroups()) {
			if (group.matchesTable(tableId)) {
				pools.add(buildPool(Optional.of(group.name()), group.resolveDropChance()));
			}
		}
		return pools;
	}

	private static LootPool buildPool(Optional<String> group, float dropChance) {
		return LootPool.lootPool()
				.setRolls(ConstantValue.exactly(1))
				.when(LootItemRandomChanceCondition.randomChance(dropChance))
				.add(LootItem.lootTableItem(ItemRegistry.PLUSH_ITEM.get())
						.apply(() -> RandomPlushFunction.forPool(group)))
				.build();
	}

	/**
	 * Returns true if the table is one of the standard configured loot tables (the default
	 * pool's targets): an explicit entry or wildcard match in the {@code [loot]} config. This
	 * intentionally ignores named loot groups.
	 */
	public static boolean matchesDefaultTables(ResourceLocation tableId) {
		if (YupConfig.getLootTables().contains(tableId)) return true;
		String tableStr = tableId.toString();
		for (Pattern pattern : YupConfig.getLootTableWildcards()) {
			if (pattern.matcher(tableStr).matches()) return true;
		}
		return false;
	}
}
