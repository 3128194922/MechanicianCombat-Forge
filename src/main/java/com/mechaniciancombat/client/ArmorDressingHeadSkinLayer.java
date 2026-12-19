package com.mechaniciancombat.client;

import com.mechaniciancombat.block.ArmorDressingStationBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Draws the dressing player's skin on the authored head cube. */
public final class ArmorDressingHeadSkinLayer
		extends GeoRenderLayer<ArmorDressingStationBlockEntity> {
	public ArmorDressingHeadSkinLayer(
			GeoRenderer<ArmorDressingStationBlockEntity> renderer) {
		super(renderer);
	}

	@Override
	public void renderForBone(PoseStack poseStack,
			ArmorDressingStationBlockEntity animatable, GeoBone bone,
			RenderType renderType, MultiBufferSource buffers,
			VertexConsumer buffer, float tickDelta, int light, int overlay) {
		if (!"head".equals(bone.getName())
				|| animatable.phase()
						== ArmorDressingStationBlockEntity.Phase.INACTIVE) {
			return;
		}
		AbstractClientPlayer player = playerAt(animatable);
		if (player == null) {
			return;
		}
		if (animatable.phase()
				!= ArmorDressingStationBlockEntity.Phase.DRESSING) {
			return;
		}
		ResourceLocation texture = player.getSkinTextureLocation();
		VertexConsumer skinBuffer = buffers.getBuffer(
				RenderType.entityCutoutNoCull(texture));
		for (GeoCube cube : bone.getCubes()) {
			getRenderer().renderCube(poseStack, ArmorHeadSkinGeometry.base(cube),
					skinBuffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
		}
	}

	private static AbstractClientPlayer playerAt(
			ArmorDressingStationBlockEntity station) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return null;
		}
		int id = ArmorDressingClientState.playerAtStation(
				station.getBlockPos());
		return client.level.getEntity(id) instanceof AbstractClientPlayer player
				? player : null;
	}
}
