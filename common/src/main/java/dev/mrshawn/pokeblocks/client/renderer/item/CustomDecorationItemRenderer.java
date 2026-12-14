package dev.mrshawn.pokeblocks.client.renderer.item;

import dev.mrshawn.pokeblocks.client.renderer.GeoDepthBias;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.mrshawn.pokeblocks.client.model.item.CustomDecorationItemModel;
import dev.mrshawn.pokeblocks.item.custom.CustomDecorationItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.renderer.GeoItemRenderer;

/** Item renderer for the generic custom-decoration block item. */
public class CustomDecorationItemRenderer extends GeoItemRenderer<CustomDecorationItem> {
	private final CustomDecorationItemModel model;

	public CustomDecorationItemRenderer() {
		super(new CustomDecorationItemModel());
		this.model = (CustomDecorationItemModel) this.getGeoModel();
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext transformType, PoseStack poseStack,
							 MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
		this.model.setCurrentItemStack(stack);
		super.renderByItem(stack, transformType, poseStack, bufferSource, packedLight, packedOverlay);
	}

	/**
	 * Z-fighting fix ({@link GeoDepthBias}): the buffer GeckoLib is about to emit every cube into is wrapped so
	 * the model's coplanar-overlapping cubes are nudged apart in depth. Overridden here (in our own renderer)
	 * rather than injected into GeckoLib: the interface default that emits vertices can't be mixed into, and a
	 * {@code @ModifyArgs} on the {@code super} call needs a full, loader-mapped descriptor that is fragile.
	 * {@code defaultRender} has already resolved {@code buffer}, so it is never null here.
	 */
	@Override
	public void actuallyRender(PoseStack poseStack, CustomDecorationItem animatable, BakedGeoModel model, @Nullable RenderType renderType,
							   MultiBufferSource bufferSource, @Nullable VertexConsumer buffer, boolean isReRender, float partialTick,
							   int packedLight, int packedOverlay, int colour) {
		super.actuallyRender(poseStack, animatable, model, renderType, bufferSource, GeoDepthBias.wrap(buffer, this, model),
				isReRender, partialTick, packedLight, packedOverlay, colour);
	}
}
