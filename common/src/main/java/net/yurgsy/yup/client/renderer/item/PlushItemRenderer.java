package net.yurgsy.yup.client.renderer.item;

import net.yurgsy.yup.client.renderer.GeoDepthBias;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.vertex.PoseStack;
import net.yurgsy.yup.client.model.item.PlushItemModel;
import net.yurgsy.yup.constants.ModSettings;
import net.yurgsy.yup.item.custom.PlushItem;
import net.yurgsy.yup.plush.ModelFlag;
import net.yurgsy.yup.shape.PlushShapes;
import net.yurgsy.yup.shape.HeadFit;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.util.Color;


public class PlushItemRenderer extends GeoItemRenderer<PlushItem> {

    /**
     * When {@code true}, dolls render as a flat dark silhouette instead of their textured form.
     * Toggled by the compendium screen around each uncollected doll so the same shared renderer
     * can draw both states. Read on the render thread only, so a plain static flag is sufficient.
     */
    public static boolean SILHOUETTE = false;

    private static final Color SILHOUETTE_COLOR = Color.ofRGB(0, 0, 0);

    private final PlushItemModel model;
    private ItemDisplayContext currentTransformType = ItemDisplayContext.NONE;

    private static final float GIGANTIC_HELD_SCALE = 0.75f;
    private static final float GIGANTIC_INVENTORY_SCALE = 0.7f;

    public PlushItemRenderer() {
        super(new PlushItemModel());
        this.model = (PlushItemModel) this.getGeoModel();
    }

    @Override
    public Color getRenderColor(PlushItem animatable, float partialTick, int packedLight) {
        // Multiplying every vertex by a near-black color collapses the textured model into a
        // solid silhouette while the texture's alpha still carves out the doll's shape.
        return SILHOUETTE ? SILHOUETTE_COLOR : super.getRenderColor(animatable, partialTick, packedLight);
    }

    @Override
    public long getInstanceId(PlushItem animatable) {
        final long cachedId = GeoItem.getId(this.currentItemStack);

        return cachedId == Long.MAX_VALUE ? this.currentItemStack.hashCode() : cachedId;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
							 MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        this.model.setCurrentItemStack(stack);
        this.currentTransformType = transformType;
        super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
    }

    @Override
    public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack,
                                    PlushItem animatable, BakedGeoModel model, boolean isReRender,
                                    float partialTick, int packedLight, int packedOverlay) {
        // Both branches compose against GeckoLib's (0.5, 0.51, 0.5) post-translate, which only
        // runs on the initial render — re-renders (render layers) must not re-apply them.
        if (!isReRender) {
            boolean gigantic = this.model.currentVariant().has(ModelFlag.GIGANTIC);
            if (currentTransformType == ItemDisplayContext.HEAD) {
                // Worn on a head: seat the doll on top instead of leaving its origin buried
                // mid-head. Bounds of the model as it renders: the resolved geo in the static pose
                // of the resolved idle animation (the empty.animation.json fallback poses nothing).
                double[] bounds = PlushShapes.modelBounds(
                        this.model.getModelResource(animatable).getPath(),
                        this.model.getAnimationResource(animatable).getPath());
                float[] ops = HeadFit.headPoseOps(bounds, gigantic);
                poseStack.translate(ops[0], ops[1], ops[2]);
                poseStack.scale(ops[3], ops[3], ops[3]);
                poseStack.translate(ops[4], ops[5], ops[6]);
            } else if (gigantic) {
                float scale = currentTransformType == ItemDisplayContext.GUI ? (GIGANTIC_INVENTORY_SCALE / 0.5f) : (GIGANTIC_HELD_SCALE / 0.5f);
                // Grow the doll about its base so it starts at the same height in the slot/hand
                // as a regular doll and just renders bigger.
                float[] ops = HeadFit.anchoredScaleOps(scale);
                poseStack.translate(ops[0], ops[1], ops[2]);
                poseStack.scale(ops[3], ops[3], ops[3]);
            }
        }
        super.scaleModelForRender(widthScale, heightScale, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
    }

    /** Bones only a sealed plushie shows (see {@link ModSettings#PLUSH_SEALED_BONES}) are skipped with their subtree. */
    @Override
    public void renderRecursively(PoseStack poseStack, PlushItem animatable, GeoBone bone, RenderType renderType,
                                  MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                                  float partialTick, int packedLight, int packedOverlay, int colour) {
        if (ModSettings.PLUSH_SEALED_BONES.contains(bone.getName())) return;
        super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
                partialTick, packedLight, packedOverlay, colour);
    }

    /**
     * Z-fighting fix ({@link GeoDepthBias}): the buffer GeckoLib is about to emit every cube into is wrapped so
     * the model's coplanar-overlapping cubes are nudged apart in depth. Overridden here (in our own renderer)
     * rather than injected into GeckoLib: the interface default that emits vertices can't be mixed into, and a
     * {@code @ModifyArgs} on the {@code super} call needs a full, loader-mapped descriptor that is fragile.
     * {@code defaultRender} has already resolved {@code buffer}, so it is never null here.
     */
    @Override
    public void actuallyRender(PoseStack poseStack, PlushItem animatable, BakedGeoModel model, @Nullable RenderType renderType,
                               MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, boolean isReRender, float partialTick,
                               int packedLight, int packedOverlay, int colour) {
        super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, GeoDepthBias.wrap(buffer, this, model),
                isReRender, partialTick, packedLight, packedOverlay, colour);
    }
}
