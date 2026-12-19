package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.model.PlayerModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import com.mojang.math.Axis;

/**
 * Renders the undersuit-backed backpack without requiring an Accessories item.
 */
public final class CombatBackpackFeatureRenderer extends RenderLayer<
		AbstractClientPlayer,
		PlayerModel<AbstractClientPlayer>> {
	public CombatBackpackFeatureRenderer(
			RenderLayerParent<AbstractClientPlayer,
					PlayerModel<AbstractClientPlayer>> context) {
		super(context);
	}

	@Override
	public void render(PoseStack matrices,
			MultiBufferSource consumers, int light,
			AbstractClientPlayer player, float limbAngle,
			float limbDistance, float tickDelta, float animationProgress,
			float yHeadRot, float headPitch) {
		if (TkGun.holdingGun(player)) {
			return;
		}
		ItemStack stack = BackpackPlatformClientState.renderStack(player);
		if (stack.isEmpty()) {
			return;
		}
		PlayerModel<AbstractClientPlayer> model =
				getParentModel();
		matrices.pushPose();
		try {
			model.body.translateAndRotate(matrices);
			matrices.translate(0.0F, 12.0F / 16.0F, 0.0F);
			matrices.mulPose(
					Axis.ZP.rotationDegrees(180.0F));
			CombatBackpackGeoRenderer renderer =
					CombatBackpackGeoRenderer.getForStack(stack);
			if (renderer != null) {
				renderer.renderAttached(stack, player, matrices, consumers,
						light, tickDelta);
			}
		} finally {
			matrices.popPose();
		}
	}
}
