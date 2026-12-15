package net.yurgsy.yup.registry;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.custom.CompendiumItem;
import net.yurgsy.yup.item.custom.CustomDecorationItem;
import net.yurgsy.yup.item.custom.PlushItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

public final class ItemRegistry {
	private ItemRegistry() {}

	public static void init() {}

	public static final Supplier<BlockItem> PLUSH_ITEM = registerItem("pokedoll", () -> new PlushItem(BlockRegistry.PLUSH_BLOCK.get(), new Item.Properties()));
	public static final Supplier<BlockItem> CUSTOM_DECORATION_ITEM = registerItem(ModSettings.CUSTOM_DECORATION_ID, () -> new CustomDecorationItem(BlockRegistry.CUSTOM_DECORATION_BLOCK.get(), new Item.Properties()));

	/** Doll compendium book — browses every doll as a 3D render, silhouetted until collected. */
	public static final Supplier<Item> COMPENDIUM_ITEM = registerItem("compendium", () -> new CompendiumItem(new Item.Properties().stacksTo(1)));

	private static <T extends Item> Supplier<T> registerItem(String id, Supplier<T> item) {
		return Yup.COMMON_PLATFORM.registerItem(id, item);
	}
}
