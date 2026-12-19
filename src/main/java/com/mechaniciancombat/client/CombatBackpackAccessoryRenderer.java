package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import io.wispforest.accessories.api.client.AccessoryRenderer;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import com.mojang.math.Axis;

/**
 * Accessories renderer for players using the vanilla player renderer.
 *
 * <p>Uses the same pure rigid-body waist-relative transform as
 * {@link FortressBackFeatureRenderer} (no negative scaling or item-centering
 * offsets), so the unified waist-relative backpack model aligns identically on
 * both vanilla and custom-rig players.</p>
 */
public final class CombatBackpackAccessoryRenderer implements AccessoryRenderer {
	private static final java.util.Set<String> ATTACH_DIAGNOSTICS =
			new java.util.HashSet<>();

	@Override
	@SuppressWarnings({"rawtypes", "unchecked"})
	public <M extends LivingEntity> void render(ItemStack stack, SlotReference reference,
												 PoseStack matrices, EntityModel<M> model,
												 MultiBufferSource consumers, int light,
												 float limbAngle, float limbDistance, float tickDelta,
												 float animationProgress, float yHeadRot, float headPitch) {
		// Holding a gun/melee rig renders the backpack from CombatBackpackRigLayer.
		ItemStack renderStack =
				BackpackPlatformClientState.renderStack(reference.entity());
		if (renderStack.isEmpty()) {
			return;
		}
		if (reference.entity() instanceof net.minecraft.world.entity.player.Player player
				&& TkGun.holdingGun(player)) {
			return;
		}
		if (!(model instanceof PlayerModel playerModel)) {
			return;
		}
		net.minecraft.client.model.geom.ModelPart body = playerModel.body;
		String diagnosticKey = reference.entity().getId() + ":"
				+ JumpBackpackClientState.phase(reference.entity().getId());
		if (JumpBackpackClientState.isActive(reference.entity().getId())
				&& ATTACH_DIAGNOSTICS.add(diagnosticKey)) {
			TkGun.LOGGER.info(
					"[mechaniciancombat] backpack chest attach part=body pivot=({},{},{}) "
							+ "rotation=({},{},{})",
					body.x, body.y, body.z,
					body.xRot, body.yRot, body.zRot);
		}
		matrices.pushPose();
		try {
			// Vanilla body pivot is at shoulders (y=24 Bedrock) with +Y down;
			// translate 12 px down to waist (y=12) and rotate Z by 180 deg so
			// coordinates match Bedrock chest-relative space 1:1 with positive scale.
			body.translateAndRotate(matrices);
			matrices.translate(0.0F, 12.0F / 16.0F, 0.0F);
			matrices.mulPose(Axis.ZP.rotationDegrees(180.0F));
			CombatBackpackGeoRenderer renderer =
					CombatBackpackGeoRenderer.getForStack(renderStack);
			if (renderer != null) {
				renderer.renderAttached(renderStack, reference.entity(), matrices,
						consumers, light, tickDelta);
			}
		} finally {
			matrices.popPose();
		}
	}

	@Override
	public boolean shouldRenderInFirstPerson(net.minecraft.world.entity.HumanoidArm arm, ItemStack stack,
											 SlotReference reference) {
		return false;
	}
}
