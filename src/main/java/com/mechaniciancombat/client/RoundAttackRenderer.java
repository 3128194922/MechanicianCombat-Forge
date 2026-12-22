package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Horizontal ten-frame ATK3 ground effect attached to E1. */
public final class RoundAttackRenderer {
	private static final int FRAME_COUNT = 11;
	private static final int FRAMES_PER_SECOND = 13;
	private static final float HALF_SIZE = 4.0F;
	private static final RenderType[] LAYERS = new RenderType[FRAME_COUNT];

	static {
		for (int frame = 0; frame < FRAME_COUNT; frame++) {
			LAYERS[frame] = createLayer(
					TkGun.id("textures/particle/round_attack_"
							+ frame + ".png"), frame);
		}
	}

	private RoundAttackRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (context.world() == null
					|| RoundAttackClientState.effects().isEmpty()) {
				return;
			}
			MultiBufferSource consumers = context.consumers();
			PoseStack matrices = context.matrixStack();
			Matrix4f matrix = matrices.last().pose();
			Vec3 camera = context.camera().position();
			long now = context.world().getGameTime();
			for (int frameIndex = 0;
					frameIndex < FRAME_COUNT; frameIndex++) {
				RenderType layer = LAYERS[frameIndex];
				VertexConsumer buffer = consumers.getBuffer(layer);
				boolean drew = false;
				for (RoundAttackClientState.Effect effect
						: RoundAttackClientState.effects()) {
					int frame = Math.min(FRAME_COUNT - 1,
							effect.age(now) * FRAMES_PER_SECOND / 20);
					if (frame != frameIndex) {
						continue;
					}
					drawGroundQuad(matrix, buffer,
							effect.position().subtract(camera));
					drew = true;
				}
				if (drew && consumers
						instanceof MultiBufferSource.BufferSource immediate) {
					immediate.endBatch(layer);
				}
			}
		});
	}

	private static RenderType createLayer(ResourceLocation texture, int frame) {
		return AnchorLockRenderLayers.createDepthTested(texture,
				"mechaniciancombat_round_attack_" + frame);
	}

	private static void drawGroundQuad(Matrix4f matrix,
			VertexConsumer buffer, Vec3 center) {
		float y = (float) center.y + 0.025F;
		vertex(matrix, buffer, (float) center.x - HALF_SIZE, y,
				(float) center.z - HALF_SIZE, 0.0F, 0.0F);
		vertex(matrix, buffer, (float) center.x + HALF_SIZE, y,
				(float) center.z - HALF_SIZE, 1.0F, 0.0F);
		vertex(matrix, buffer, (float) center.x + HALF_SIZE, y,
				(float) center.z + HALF_SIZE, 1.0F, 1.0F);
		vertex(matrix, buffer, (float) center.x - HALF_SIZE, y,
				(float) center.z + HALF_SIZE, 0.0F, 1.0F);
	}

	private static void vertex(Matrix4f matrix, VertexConsumer buffer,
			float x, float y, float z, float u, float v) {
		buffer.vertex(matrix, x, y, z)
				.color(255, 255, 255, 255)
				.uv(u, v)
				.overlayCoords(OverlayTexture.NO_OVERLAY)
				.uv2(LightTexture.FULL_BRIGHT)
				.normal(0.0F, 1.0F, 0.0F)
				.endVertex();
	}
}
