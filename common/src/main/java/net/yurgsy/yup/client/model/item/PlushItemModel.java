package net.yurgsy.yup.client.model.item;

import net.yurgsy.yup.client.model.PlushAppearance;
import net.yurgsy.yup.client.model.YupAssetResolver;
import net.yurgsy.yup.client.renderer.YupRenderTypes;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.PlushVariant;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;

public class PlushItemModel extends GeoModel<PlushItem> {

    /** The variant of the stack being rendered, read once per render (not once per getter). */
    private PlushVariant currentVariant = PlushVariant.DEFAULT;

    public void setCurrentItemStack(ItemStack stack) {
        this.currentVariant = stack.isEmpty() ? PlushVariant.DEFAULT : PlushItem.variantOf(stack);
    }

    /** The variant of the stack being rendered. */
    public PlushVariant currentVariant() {
        return this.currentVariant;
    }

    /** The stack's resolved files (shared with the block model and chunk mesh; cached per variant). */
    private PlushAppearance appearance() {
        return YupAssetResolver.plushAppearance(Minecraft.getInstance().getResourceManager(), this.currentVariant);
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
    public ResourceLocation getModelResource(PlushItem animatable) {
        return appearance().model();
    }

    @Override
    public ResourceLocation getTextureResource(PlushItem animatable) {
        return appearance().texture();
    }

    @Override
    public ResourceLocation getAnimationResource(PlushItem animatable) {
        return appearance().animationOrEmpty();
    }

    @Override
    public RenderType getRenderType(PlushItem animatable, ResourceLocation texture) {
        return YupRenderTypes.forModel(appearance().id(), texture);
    }
}
