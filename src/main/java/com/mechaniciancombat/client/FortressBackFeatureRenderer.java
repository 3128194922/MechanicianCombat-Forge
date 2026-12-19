package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.model.PlayerModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/**
 * Vanilla player feature renderer that draws the stowed Fortress Destroyer Gun
 * on the player's back when they are not holding a custom-rig weapon.
 */
public final class FortressBackFeatureRenderer extends RenderLayer<
		AbstractClientPlayer,
		PlayerModel<AbstractClientPlayer>> {
	public FortressBackFeatureRenderer(
			RenderLayerParent<AbstractClientPlayer,
					PlayerModel<AbstractClientPlayer>> context) {
		super(context);
	}

	@Override
	public void render(PoseStack matrices,
					   MultiBufferSource consumers,
					   int light,
					   AbstractClientPlayer player,
					   float limbAngle,
					   float limbDistance,
					   float tickDelta,
					   float animationProgress,
					   float yHeadRot,
					   float headPitch) {
		if (TkGun.holdingGun(player)
				|| !FortressBackGeoRenderer.shouldRenderStowedFortress(player)) {
			return;
		}
		matrices.pushPose();
		try {
			var body = getParentModel().body;
			body.translateAndRotate(matrices);
			// Vanilla body pivot is at shoulders (y=24 Bedrock) with +Y down;
			// translate 12 px down to waist (y=12) and flip Z by 180 deg to
			// align exactly with Bedrock chest-relative coordinates.
			matrices.translate(0.0F, 12.0F / 16.0F, 0.0F);
			matrices.mulPose(Axis.ZP.rotationDegrees(180.0F));
			// Counter-compensate 75% of torso twist/roll during running animations.
			double compYDeg = -0.75D * Math.toDegrees(body.yRot);
			double compZDeg = -0.75D * Math.toDegrees(body.zRot);
			FortressBackGeoRenderer.renderAttached(
					player, matrices, consumers, light, tickDelta,
					compYDeg, compZDeg);
		} finally {
			matrices.popPose();
		}
	}
}
