package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.item.ThunderHammerFpaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** First-person full-bright Thunder Hammer effect atlas renderer. */
public final class ThunderHammerEffectItemLayer
		extends GeoRenderLayer<ThunderHammerFpaItem> {
	public ThunderHammerEffectItemLayer(
			GeoItemRenderer<ThunderHammerFpaItem> renderer) {
		super(renderer);
	}

	@Override
	public void renderForBone(PoseStack poseStack,
			ThunderHammerFpaItem animatable, GeoBone bone, RenderType type,
			MultiBufferSource bufferSource, VertexConsumer buffer,
			float partialTick, int packedLight, int packedOverlay) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || !ThunderHammerEffect.isEffectBone(
				bone.getName()) || bone.getCubes().isEmpty()
				|| !visible(bone)) {
			return;
		}
		VertexConsumer effect = bufferSource.getBuffer(
				RenderType.entityTranslucentEmissive(
						ThunderHammerEffectLayer.TEXTURE, false));
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			BowgunCloseCombatEffectLayer.renderUnshadedCube(
					poseStack, ThunderHammerEffectLayer.rescaleUv(cube),
					effect, packedOverlay);
			poseStack.popPose();
		}
	}

	private static boolean visible(GeoBone bone) {
		return Math.abs(bone.getScaleX()) > 1.0E-4F
				&& Math.abs(bone.getScaleY()) > 1.0E-4F
				&& Math.abs(bone.getScaleZ()) > 1.0E-4F;
	}
}
