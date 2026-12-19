package com.mechaniciancombat.client;

import com.mechaniciancombat.entity.ArmorDressingPerformerEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Draws the dressing player's skin and second skin layer on the performer head. */
public final class ArmorDressingPerformerHeadSkinLayer
		extends GeoRenderLayer<ArmorDressingPerformerEntity> {
	public ArmorDressingPerformerHeadSkinLayer(
			GeoRenderer<ArmorDressingPerformerEntity> renderer) {
		super(renderer);
	}

	@Override
	public void renderForBone(PoseStack matrices,
			ArmorDressingPerformerEntity animatable, GeoBone bone,
			RenderType renderLayer, MultiBufferSource consumers,
			VertexConsumer buffer, float tickDelta, int light, int overlay) {
		if (!"head".equals(bone.getName())) {
			return;
		}
		AbstractClientPlayer player = animatable.level()
				.getEntity(animatable.playerId())
				instanceof AbstractClientPlayer found ? found : null;
		ResourceLocation texture = player == null
				? DefaultPlayerSkin.getDefaultSkin()
				: player.getSkinTextureLocation();
		VertexConsumer skinBuffer = consumers.getBuffer(
				RenderType.entityCutoutNoCull(texture));
		boolean hideSecondLayer =
				"盔甲着装3".equals(animatable.animationName())
				|| ArmorHeadSkinGeometry.shouldHideOverlay(
						player, true,
						(float) animatable.animationSeconds(tickDelta));
		for (GeoCube cube : bone.getCubes()) {
			getRenderer().renderCube(matrices,
					ArmorHeadSkinGeometry.base(cube),
					skinBuffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
			if (!hideSecondLayer) {
				getRenderer().renderCube(matrices,
						ArmorHeadSkinGeometry.overlay(cube),
						skinBuffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
			}
		}
	}
}
