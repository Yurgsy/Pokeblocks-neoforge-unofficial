package net.yurgsy.yup.item.loot;

import net.yurgsy.yup.Yup;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import java.util.function.Supplier;

/**
 * Registers the data-driven loot API — the {@code pokeblocks:random_doll} loot function and the {@code pokeblocks:doll} item sub-predicate — on every loader through
 * {@code YupPlatform}, mirroring {@code YupRecipeSerializers}. Called from
 * {@code Yup.doRegistrations()}.
 * <p>
 * These exist so other mods and datapacks can put dolls in their own loot tables and advancements
 * without depending on the mod's Java API: the alternative, {@code minecraft:set_components} with a
 * hand-written {@code block_entity_data}, works but can only name one fixed doll.
 */
public final class YupLootRegistry {

	private YupLootRegistry() {}

	public static Supplier<LootItemFunctionType<RandomPlushFunction>> RANDOM_PLUSH;
	public static Supplier<ItemSubPredicate.Type<PlushItemPredicate>> PLUSH_PREDICATE;

	public static void init() {
		RANDOM_PLUSH = Yup.COMMON_PLATFORM.registerLootFunctionType(
				"random_doll", () -> new LootItemFunctionType<>(RandomPlushFunction.CODEC));
		PLUSH_PREDICATE = Yup.COMMON_PLATFORM.registerItemSubPredicateType(
				"doll", () -> new ItemSubPredicate.Type<>(PlushItemPredicate.CODEC));
	}
}
