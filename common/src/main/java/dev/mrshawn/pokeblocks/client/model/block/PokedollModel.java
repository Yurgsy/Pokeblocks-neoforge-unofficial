package dev.mrshawn.pokeblocks.client.model.block;

import dev.mrshawn.pokeblocks.PokeblocksCommon;
import dev.mrshawn.pokeblocks.block.entity.custom.PokedollBlockEntity;
import dev.mrshawn.pokeblocks.client.model.PlushAppearance;
import dev.mrshawn.pokeblocks.client.model.PokeblocksAssetResolver;
import dev.mrshawn.pokeblocks.client.renderer.PokeblocksRenderTypes;
import dev.mrshawn.pokeblocks.constants.ModSettings;
import dev.mrshawn.pokeblocks.pokemon.PlushVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;

public class PokedollModel extends DefaultedBlockGeoModel<PokedollBlockEntity> {

	public PokedollModel() {
		super(ResourceLocation.fromNamespaceAndPath(
				PokeblocksCommon.MOD_ID,
				"pokedoll_" + ModSettings.DEFAULT_POKEMON
		));
	}

	/** @deprecated use {@link PokeblocksAssetResolver#clearPokemonCache()}. Retained for callers. */
	@Deprecated
	public static void clearCache() {
		PokeblocksAssetResolver.clearPokemonCache();
	}

	/** The doll's resolved files (shared with the item model and chunk mesh; cached per variant). */
	private static PlushAppearance appearance(PokedollBlockEntity animatable) {
		return PokeblocksAssetResolver.pokedollAppearance(Minecraft.getInstance().getResourceManager(),
				animatable != null ? animatable.variant() : PlushVariant.DEFAULT);
	}

	@Override
	public BakedGeoModel getBakedModel(ResourceLocation location) {
		try {
			return super.getBakedModel(location);
		} catch (RuntimeException e) {
			return super.getBakedModel(PokeblocksAssetResolver.loc(
					"geo/block/pokedoll_" + ModSettings.DEFAULT_POKEMON + ".geo.json"));
		}
	}

	@Override
	public ResourceLocation getModelResource(PokedollBlockEntity animatable) {
		return appearance(animatable).model();
	}

	@Override
	public ResourceLocation getTextureResource(PokedollBlockEntity animatable) {
		PlushAppearance appearance = appearance(animatable);

		// While the doll is mid-squeak, an optional squeak texture (cycling through the numbered
		// frames, one per squeak) replaces the regular one. Falls through when the doll ships none.
		if (animatable.isSqueaking()) {
			ResourceLocation squeak = PokeblocksAssetResolver.pokedollSqueakTexture(
					Minecraft.getInstance().getResourceManager(), appearance.id(), appearance.flags(),
					animatable.getSqueakIndex());
			if (squeak != null) return squeak;
		}

		return appearance.texture();
	}

	@Override
	public ResourceLocation getAnimationResource(PokedollBlockEntity animatable) {
		return appearance(animatable).animationOrEmpty();
	}

	@Override
	public RenderType getRenderType(PokedollBlockEntity animatable, ResourceLocation texture) {
		return PokeblocksRenderTypes.forModel(appearance(animatable).id(), texture);
	}
}
