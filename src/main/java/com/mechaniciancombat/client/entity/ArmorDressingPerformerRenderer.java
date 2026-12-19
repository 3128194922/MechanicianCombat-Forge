package com.mechaniciancombat.client.entity;

import com.mechaniciancombat.client.ArmorDressingPerformerGeoModel;
import com.mechaniciancombat.entity.ArmorDressingPerformerEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import software.bernie.geckolib.util.RenderUtils;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class ArmorDressingPerformerRenderer
		extends GeoEntityRenderer<ArmorDressingPerformerEntity> {
	public ArmorDressingPerformerRenderer(
			EntityRendererProvider.Context context) {
		super(context, new ArmorDressingPerformerGeoModel());
		this.shadowRadius = 0.0F;
		addRenderLayer(new com.mechaniciancombat.client
				.ArmorDressingPerformerHeadSkinLayer(this));
	}

	@Override
	public boolean shouldRender(ArmorDressingPerformerEntity entity,
			Frustum frustum, double x, double y, double z) {
		return !entity.isRemoved();
	}

	@Override
	public void renderRecursively(PoseStack matrices,
			ArmorDressingPerformerEntity animatable,
			software.bernie.geckolib.cache.object.GeoBone bone,
			net.minecraft.client.renderer.RenderType renderType,
			MultiBufferSource consumers, VertexConsumer buffer,
			boolean isReRender, float tickDelta, int packedLight,
			int packedOverlay, float red, float green, float blue, float alpha) {
		if (bone.getParent() == null) {
			com.mechaniciancombat.client.ArmorStationCreateAnimationRuntime
					.applyPerformerRoot(animatable, bone, tickDelta);
		}
		super.renderRecursively(matrices, animatable, bone, renderType,
				consumers, buffer, isReRender, tickDelta, packedLight,
				packedOverlay, red, green, blue, alpha);
	}

	@Override
	protected void applyRotations(ArmorDressingPerformerEntity animatable,
			PoseStack matrices, float rotationYaw, float rotationPitch,
			float tickDelta) {
		matrices.mulPose(Axis.YP.rotationDegrees(
				180.0F - animatable.getYRot()));
	}
}
