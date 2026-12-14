package dev.mrshawn.pokeblocks.item.loot;

import dev.mrshawn.pokeblocks.PokeblocksCommon;
import net.minecraft.advancements.critereon.ItemSubPredicate;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import java.util.function.Supplier;

/**
 * Registers the data-driven loot API — the {@code pokeblocks:random_doll} loot function and the {@code pokeblocks:doll} item sub-predicate — on every loader through
 * {@code PokeblocksPlatform}, mirroring {@code PokeblocksRecipeSerializers}. Called from
 * {@code PokeblocksCommon.doRegistrations()}.
 * <p>
 * These exist so other mods and datapacks can put dolls in their own loot tables and advancements
 * without depending on the mod's Java API: the alternative, {@code minecraft:set_components} with a
 * hand-written {@code block_entity_data}, works but can only name one fixed doll.
 */
public final class PokeblocksLootRegistry {

	private PokeblocksLootRegistry() {}

	public static Supplier<LootItemFunctionType<RandomDollFunction>> RANDOM_DOLL;
	public static Supplier<ItemSubPredicate.Type<DollItemPredicate>> DOLL_PREDICATE;

	public static void init() {
		RANDOM_DOLL = PokeblocksCommon.COMMON_PLATFORM.registerLootFunctionType(
				"random_doll", () -> new LootItemFunctionType<>(RandomDollFunction.CODEC));
		DOLL_PREDICATE = PokeblocksCommon.COMMON_PLATFORM.registerItemSubPredicateType(
				"doll", () -> new ItemSubPredicate.Type<>(DollItemPredicate.CODEC));
	}
}
