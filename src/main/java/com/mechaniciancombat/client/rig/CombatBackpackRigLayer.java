package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.client.CombatBackpackGeoRenderer;
import com.mechaniciancombat.client.BackpackPlatformClientState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Draws the unified waist-relative backpack on the {@code chest} bone of the custom player rig. */
public final class CombatBackpackRigLayer extends GeoRenderLayer<BowgunRig> {
	public CombatBackpackRigLayer(BowgunRigRenderer renderer) {
		super(renderer);
	}

	public static void clearCachedStack(int entityId) {
		// Stateless: equipped stack is queried directly each frame.
	}

	public static void clearAllCachedStacks() {
		// Stateless: equipped stack is queried directly each frame.
	}

	@Override
	public void renderForBone(PoseStack matrices, BowgunRig animatable, GeoBone bone,
							  RenderType renderLayer, MultiBufferSource consumers,
							  VertexConsumer buffer, float tickDelta, int light, int overlay) {
		if (!"chest".equals(bone.getName())) {
			return;
		}
		Entity entity = ((BowgunRigRenderer) getRenderer()).getCurrentEntity();
		if (!(entity instanceof AbstractClientPlayer player)) {
			return;
		}
		ItemStack stack = BackpackPlatformClientState.renderStack(player);
		if (stack.isEmpty()) {
			return;
		}
		matrices.pushPose();
		try {
			// GeckoLib translates away from the chest bone's (0,12,0) pivot before
			// invoking renderForBone; shift back up 12 px to align with waist y=12.
			matrices.translate(0.0D, 12.0D / 16.0D, 0.0D);
			CombatBackpackGeoRenderer renderer =
					CombatBackpackGeoRenderer.getForStack(stack);
			if (renderer != null) {
				renderer.renderAttached(
						stack, player, matrices, consumers, light, tickDelta);
			}
		} finally {
			matrices.popPose();
		}
	}
}
