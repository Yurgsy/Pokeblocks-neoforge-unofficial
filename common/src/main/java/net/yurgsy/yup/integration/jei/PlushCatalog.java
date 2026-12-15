package net.yurgsy.yup.integration.jei;

import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.registry.ItemGroupRegistry;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Every valid doll variant, enumerated once per JEI start and shared by the dynamic "any doll →
 * transformed doll" recipe layouts. The list is exactly what the creative tabs show
 * ({@link ItemGroupRegistry#allPlushes()}), so the recipe inputs and the ingredient list always agree.
 */
final class PlushCatalog {

	private List<ItemStack> all;
	private List<ItemStack> nonGigantic;

	/** All valid doll variants: regular dolls (rarity-sorted) then gigantic ones. Read-only. */
	synchronized List<ItemStack> all() {
		if (all == null) {
			all = List.copyOf(ItemGroupRegistry.allPlushes());
		}
		return all;
	}

	/** The variants that can still be made gigantic (the {@code GiganticPlushRecipe} inputs). Read-only. */
	synchronized List<ItemStack> nonGigantic() {
		if (nonGigantic == null) {
			List<ItemStack> result = new ArrayList<>();
			for (ItemStack plushStack : all()) {
				if (!PlushItem.getFlagsFromStack(plushStack).contains(ModelFlag.GIGANTIC)) {
					result.add(plushStack);
				}
			}
			nonGigantic = List.copyOf(result);
		}
		return nonGigantic;
	}
}
