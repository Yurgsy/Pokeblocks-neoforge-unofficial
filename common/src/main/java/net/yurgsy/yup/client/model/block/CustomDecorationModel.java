package net.yurgsy.yup.client.model.block;

import net.yurgsy.yup.Yup;
import net.yurgsy.yup.block.entity.custom.CustomDecorationBlockEntity;
import net.yurgsy.yup.client.model.YupAssetResolver;
import net.yurgsy.yup.constants.ModSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;

/**
 * Block GeoModel for the generic custom-decoration block. Resolves
 * geo/texture/animation by the decoration id stored on the block entity, via
 * {@link YupAssetResolver}, with a fall back to the default decoration when assets are missing.
 */
public class CustomDecorationModel extends DefaultedBlockGeoModel<CustomDecorationBlockEntity> {

    public CustomDecorationModel() {
        super(ResourceLocation.fromNamespaceAndPath(Yup.MOD_ID, ModSettings.DEFAULT_DECORATION + "_decoration"));
    }

    @Override
    public BakedGeoModel getBakedModel(ResourceLocation location) {
        try {
            return super.getBakedModel(location);
        } catch (RuntimeException e) {
            return super.getBakedModel(YupAssetResolver.customDecorationModel(ModSettings.DEFAULT_DECORATION));
        }
    }

    @Override
    public ResourceLocation getModelResource(CustomDecorationBlockEntity animatable) {
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return YupAssetResolver.customDecorationModel(YupAssetResolver.validatedDecoration(rm, animatable.getDecoration()));
    }

    @Override
    public ResourceLocation getTextureResource(CustomDecorationBlockEntity animatable) {
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return YupAssetResolver.customDecorationTexture(rm, YupAssetResolver.validatedDecoration(rm, animatable.getDecoration()));
    }

    @Override
    public ResourceLocation getAnimationResource(CustomDecorationBlockEntity animatable) {
        ResourceManager rm = Minecraft.getInstance().getResourceManager();
        return YupAssetResolver.customDecorationAnimation(rm, YupAssetResolver.validatedDecoration(rm, animatable.getDecoration()));
    }

    @Override
    public RenderType getRenderType(CustomDecorationBlockEntity animatable, ResourceLocation texture) {
        return RenderType.entityTranslucent(getTextureResource(animatable));
    }
}
