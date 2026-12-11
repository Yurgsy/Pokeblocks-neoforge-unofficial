package dev.mrshawn.pokeblocks.registry;

import dev.mrshawn.pokeblocks.PokeblocksCommon;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.item.custom.CompendiumItem;
import dev.mrshawn.pokeblocks.item.custom.CustomDecorationItem;
import dev.mrshawn.pokeblocks.item.custom.FigurineCompendiumItem;
import dev.mrshawn.pokeblocks.item.custom.FigurineItem;
import dev.mrshawn.pokeblocks.item.custom.PokedollItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

public final class ItemRegistry {
	private ItemRegistry() {}

	public static void init() {}

	public static final Supplier<BlockItem> POKEDOLL_ITEM = registerItem("pokedoll", () -> new PokedollItem(BlockRegistry.POKEDOLL_BLOCK.get(), new Item.Properties()));
	public static final Supplier<BlockItem> FIGURINE_ITEM = registerItem("figurine", () -> new FigurineItem(BlockRegistry.FIGURINE_BLOCK.get(), new Item.Properties()));
	public static final Supplier<BlockItem> CUSTOM_DECORATION_ITEM = registerItem(ModSettings.CUSTOM_DECORATION_ID, () -> new CustomDecorationItem(BlockRegistry.CUSTOM_DECORATION_BLOCK.get(), new Item.Properties()));

	/** Doll compendium book — browses every doll as a 3D render, silhouetted until collected. */
	public static final Supplier<Item> COMPENDIUM_ITEM = registerItem("compendium", () -> new CompendiumItem(new Item.Properties().stacksTo(1)));

	/** Figurine compendium book — opens a screen of 3D figurine silhouettes with per-entry descriptions. */
	public static final Supplier<Item> FIGURINE_COMPENDIUM_ITEM = registerItem("figurine_compendium", () -> new FigurineCompendiumItem(new Item.Properties().stacksTo(1)));

	private static <T extends Item> Supplier<T> registerItem(String id, Supplier<T> item) {
		return PokeblocksCommon.COMMON_PLATFORM.registerItem(id, item);
	}
}
