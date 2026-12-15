package net.yurgsy.yup.recipe;

import com.mojang.serialization.MapCodec;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.ThrowablePlushes;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.registry.ItemRegistry;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Shapeless recipe that combines any pokedoll with a single snowball into the throwable version of
 * that exact doll: the same species and flags, plus the {@link ThrowablePlushes} marker. Right-clicking
 * the result throws it like a snowball (see
 * {@link net.yurgsy.yup.entity.custom.ThrownPlushEntity} for what happens on impact).
 * Already-throwable dolls don't match again, so a snowball can't be crafted into nothing.
 *
 * <p>Registered as {@code pokeblocks:throwable_doll}; the JSON needs no parameters:
 * <pre>{ "type": "pokeblocks:throwable_doll" }</pre>
 */
public class ThrowablePlushRecipe implements CraftingRecipe {

	@Override
	public boolean matches(CraftingInput input, Level level) {
		ItemStack plushStack = ItemStack.EMPTY;
		ItemStack snowball = ItemStack.EMPTY;

		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.isEmpty()) continue;

			if (stack.is(ItemRegistry.PLUSH_ITEM.get())) {
				if (!plushStack.isEmpty()) return false; // at most one doll
				plushStack = stack;
			} else if (stack.is(Items.SNOWBALL)) {
				if (!snowball.isEmpty()) return false; // at most one snowball
				snowball = stack;
			} else {
				return false; // anything else disqualifies the recipe
			}
		}

		return !plushStack.isEmpty() && !snowball.isEmpty() && !ThrowablePlushes.isThrowable(plushStack);
	}

	@Override
	public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getItem(i);
			if (stack.is(ItemRegistry.PLUSH_ITEM.get())) {
				return ThrowablePlushes.makeThrowable(stack);
			}
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canCraftInDimensions(int width, int height) {
		return width * height >= 2;
	}

	/**
	 * Static preview shown in the recipe book. Returns a throwable Substitute Pokedoll as a
	 * representative output, since the actual result depends on the input doll.
	 */
	@Override
	public ItemStack getResultItem(HolderLookup.Provider registries) {
		return ThrowablePlushes.makeThrowable(PlushItem.createPlush(ModSettings.DEFAULT_PLUSH));
	}

	@Override
	public CraftingBookCategory category() {
		return CraftingBookCategory.MISC;
	}

	@Override
	public RecipeSerializer<?> getSerializer() {
		return YupRecipeSerializers.THROWABLE_PLUSH.get();
	}

	// ── Serializer ────────────────────────────────────────────────────────────

	/** Trivial serializer — the recipe has no configurable parameters, so it encodes a singleton. */
	public static class Serializer implements RecipeSerializer<ThrowablePlushRecipe> {

		private static final ThrowablePlushRecipe INSTANCE = new ThrowablePlushRecipe();

		public static final MapCodec<ThrowablePlushRecipe> CODEC = MapCodec.unit(INSTANCE);
		public static final StreamCodec<RegistryFriendlyByteBuf, ThrowablePlushRecipe> STREAM_CODEC =
				StreamCodec.unit(INSTANCE);

		@Override
		public MapCodec<ThrowablePlushRecipe> codec() {
			return CODEC;
		}

		@Override
		public StreamCodec<RegistryFriendlyByteBuf, ThrowablePlushRecipe> streamCodec() {
			return STREAM_CODEC;
		}
	}
}
