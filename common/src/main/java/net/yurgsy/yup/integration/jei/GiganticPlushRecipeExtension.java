package net.yurgsy.yup.integration.jei;

import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.recipe.GiganticPlushRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static net.yurgsy.yup.integration.jei.JeiCraftingLayouts.BOTTOM;
import static net.yurgsy.yup.integration.jei.JeiCraftingLayouts.CENTER;
import static net.yurgsy.yup.integration.jei.JeiCraftingLayouts.LEFT;
import static net.yurgsy.yup.integration.jei.JeiCraftingLayouts.RIGHT;
import static net.yurgsy.yup.integration.jei.JeiCraftingLayouts.TOP;

/**
 * Layout for {@link GiganticPlushRecipe}: four identical non-gigantic dolls in a plus around any
 * wool → that doll's gigantic variant. The four doll slots and the output are focus-linked so they
 * always show one species/variant at a time, mirroring what {@code assemble} produces.
 */
final class GiganticPlushRecipeExtension implements ICraftingCategoryExtension<GiganticPlushRecipe> {

	private final PlushCatalog catalog;

	GiganticPlushRecipeExtension(PlushCatalog catalog) {
		this.catalog = catalog;
	}

	@Override
	public void setRecipe(RecipeHolder<GiganticPlushRecipe> holder, IRecipeLayoutBuilder builder, ICraftingGridHelper gridHelper, IFocusGroup focuses) {
		List<IRecipeSlotBuilder> grid = JeiCraftingLayouts.createGrid(builder);

		List<ItemStack> inputs = catalog.nonGigantic();
		List<ItemStack> outputs = new ArrayList<>(inputs.size());
		for (ItemStack plushStack : inputs) {
			// Same as GiganticPlushRecipe#assemble: keep species + flags, add GIGANTIC.
			Map<ModelFlag, Boolean> flags = PlushItem.getFlagsMapFromStack(plushStack);
			flags.put(ModelFlag.GIGANTIC, true);
			outputs.add(PlushItem.createPlush(PlushItem.getPlushIdFromStack(plushStack), flags));
		}

		IRecipeSlotBuilder top = grid.get(TOP).addItemStacks(inputs);
		IRecipeSlotBuilder left = grid.get(LEFT).addItemStacks(inputs);
		IRecipeSlotBuilder right = grid.get(RIGHT).addItemStacks(inputs);
		IRecipeSlotBuilder bottom = grid.get(BOTTOM).addItemStacks(inputs);
		grid.get(CENTER).addItemStacks(JeiCraftingLayouts.tagStacks(ItemTags.WOOL));
		IRecipeSlotBuilder output = JeiCraftingLayouts.createOutput(builder)
				.addItemStacks(outputs)
				.addRichTooltipCallback(JeiCraftingLayouts.note("jei.pokeblocks.gigantic_doll"));
		builder.createFocusLink(top, left, right, bottom, output);
	}

	@Override
	public int getWidth(RecipeHolder<GiganticPlushRecipe> holder) {
		return 3;
	}

	@Override
	public int getHeight(RecipeHolder<GiganticPlushRecipe> holder) {
		return 3;
	}
}
