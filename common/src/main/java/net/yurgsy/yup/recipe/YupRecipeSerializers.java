package net.yurgsy.yup.recipe;

import net.yurgsy.yup.Yup;

import java.util.function.Supplier;

/**
 * Registers the mod's custom recipe serializers across all loaders.
 * <p>
 * Call {@link #init()} during common registration. The serializer is registered into the vanilla
 * {@code RECIPE_SERIALIZER} registry via the platform abstraction, so the same JSON recipes work on
 * Forge, NeoForge and Fabric. To add new recipes, drop JSON files referencing
 * {@code "type": "pokeblocks:crafting_shaped"} into {@code data/pokeblocks/recipe/} — no extra code
 * is required.
 */
public final class YupRecipeSerializers {

	private YupRecipeSerializers() {}

	public static Supplier<YupShapedRecipe.Serializer> SHAPED;
	public static Supplier<GiganticPlushRecipe.Serializer> GIGANTIC_PLUSH;
	public static Supplier<ThrowablePlushRecipe.Serializer> THROWABLE_PLUSH;

	public static void init() {
		SHAPED = Yup.COMMON_PLATFORM.registerRecipeSerializer(
				"crafting_shaped", YupShapedRecipe.Serializer::new);
		GIGANTIC_PLUSH = Yup.COMMON_PLATFORM.registerRecipeSerializer(
				"gigantic_doll", GiganticPlushRecipe.Serializer::new);
		THROWABLE_PLUSH = Yup.COMMON_PLATFORM.registerRecipeSerializer(
				"throwable_doll", ThrowablePlushRecipe.Serializer::new);
	}
}
