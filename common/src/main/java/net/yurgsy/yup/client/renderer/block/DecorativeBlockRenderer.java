package net.yurgsy.yup.client.renderer.block;

import com.mojang.blaze3d.vertex.PoseStack;
import net.yurgsy.yup.block.custom.decorative.DecorativeDefinition;
import net.yurgsy.yup.block.entity.custom.DecorativeBlockEntity;
import net.yurgsy.yup.client.model.block.DecorativeModel;
import net.yurgsy.yup.constants.ModSettings;
import software.bernie.geckolib.cache.object.BakedGeoModel;

public class DecorativeBlockRenderer extends CullAwareGeoBlockRenderer<DecorativeBlockEntity> {
	public DecorativeBlockRenderer(DecorativeDefinition definition) {
		super(new DecorativeModel(definition));
	}

	@Override
	public void scaleModelForRender(float widthScale, float heightScale, PoseStack poseStack, DecorativeBlockEntity animatable, BakedGeoModel model, boolean isReRender, float partialTick, int packedLight, int packedOverlay) {
		if (animatable != null && animatable.isGigantic()) {
			poseStack.scale(ModSettings.GIGANTIC_SCALE, ModSettings.GIGANTIC_SCALE, ModSettings.GIGANTIC_SCALE);
		}
		super.scaleModelForRender(widthScale, heightScale, poseStack, animatable, model, isReRender, partialTick, packedLight, packedOverlay);
	}
}