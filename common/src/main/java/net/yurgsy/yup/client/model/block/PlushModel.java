package net.yurgsy.yup.client.model.block;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.block.entity.custom.PlushBlockEntity;
import net.yurgsy.yup.client.model.PlushAppearance;
import net.yurgsy.yup.client.model.YupAssetResolver;
import net.yurgsy.yup.client.renderer.YupRenderTypes;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.plush.PlushVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;

public class PlushModel extends DefaultedBlockGeoModel<PlushBlockEntity> {

	public PlushModel() {
		super(ResourceLocation.fromNamespaceAndPath(
				Yup.MOD_ID,
				"pokedoll_" + ModSettings.DEFAULT_PLUSH
		));
	}

	/** @deprecated use {@link YupAssetResolver#clearPlushCache()}. Retained for callers. */
	@Deprecated
	public static void clearCache() {
		YupAssetResolver.clearPlushCache();
	}

	/** The doll's resolved files (shared with the item model and chunk mesh; cached per variant). */
	private static PlushAppearance appearance(PlushBlockEntity animatable) {
		return YupAssetResolver.plushAppearance(Minecraft.getInstance().getResourceManager(),
				animatable != null ? animatable.variant() : PlushVariant.DEFAULT);
	}

	@Override
	public BakedGeoModel getBakedModel(ResourceLocation location) {
		try {
			return super.getBakedModel(location);
		} catch (RuntimeException e) {
			return super.getBakedModel(YupAssetResolver.loc(
					"geo/block/pokedoll_" + ModSettings.DEFAULT_PLUSH + ".geo.json"));
		}
	}

	@Override
	public ResourceLocation getModelResource(PlushBlockEntity animatable) {
		return appearance(animatable).model();
	}

	@Override
	public ResourceLocation getTextureResource(PlushBlockEntity animatable) {
		PlushAppearance appearance = appearance(animatable);

		// While the doll is mid-squeak, an optional squeak texture (cycling through the numbered
		// frames, one per squeak) replaces the regular one. Falls through when the doll ships none.
		if (animatable.isSqueaking()) {
			ResourceLocation squeak = YupAssetResolver.plushSqueakTexture(
					Minecraft.getInstance().getResourceManager(), appearance.id(), appearance.flags(),
					animatable.getSqueakIndex());
			if (squeak != null) return squeak;
		}

		return appearance.texture();
	}

	@Override
	public ResourceLocation getAnimationResource(PlushBlockEntity animatable) {
		return appearance(animatable).animationOrEmpty();
	}

	@Override
	public RenderType getRenderType(PlushBlockEntity animatable, ResourceLocation texture) {
		return YupRenderTypes.forModel(appearance(animatable).id(), texture);
	}
}
