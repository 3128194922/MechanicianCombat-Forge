package com.mechaniciancombat.client.entity;

import com.mechaniciancombat.client.FortressDropPodGeoModel;
import com.mechaniciancombat.entity.FortressDropPodEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** 空降仓渲染；取走重炮后隐藏 gun 骨骼并进入回收动画。 */
public final class FortressDropPodEntityRenderer
		extends GeoEntityRenderer<FortressDropPodEntity> {
	public FortressDropPodEntityRenderer(EntityRendererProvider.Context context) {
		super(context, new FortressDropPodGeoModel());
		shadowRadius = 1.0F;
	}

	@Override
	public RenderType getRenderType(FortressDropPodEntity animatable,
									net.minecraft.resources.ResourceLocation texture,
									MultiBufferSource bufferSource, float partialTick) {
		return RenderType.entityTranslucent(texture);
	}

	@Override
	public void renderRecursively(PoseStack poseStack, FortressDropPodEntity animatable,
								  GeoBone bone, RenderType renderType,
								  MultiBufferSource bufferSource, VertexConsumer buffer,
								  boolean isReRender, float partialTick, int packedLight,
								  int packedOverlay, float red, float green, float blue,
								  float alpha) {
		if ("gun".equals(bone.getName()) && animatable.isGunTaken()) {
			return;
		}
		super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource,
				buffer, isReRender, partialTick, packedLight, packedOverlay,
				red, green, blue, alpha * animatable.fadeAlpha(partialTick));
	}

	@Override
	protected void applyRotations(FortressDropPodEntity animatable, PoseStack poseStack,
								  float ageInTicks, float rotationYaw, float partialTick) {
		poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(
				180.0F - animatable.visualYaw()));
	}
}
