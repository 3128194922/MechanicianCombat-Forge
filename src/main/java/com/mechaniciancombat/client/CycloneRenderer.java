package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Y-yaw-only cyclone billboards. The back copy is depth-tested against the
 * player; the front copy deliberately renders over the player.
 */
public final class CycloneRenderer {
	private static final float SIZE = 8.0F;
	private static final RenderType[] FRONT_LAYERS =
			new RenderType[CycloneClientState.FRAME_COUNT];
	private static final RenderType[] BACK_LAYERS =
			new RenderType[CycloneClientState.FRAME_COUNT];

	static {
		for (int frame = 0; frame < CycloneClientState.FRAME_COUNT; frame++) {
			FRONT_LAYERS[frame] = AnchorLockRenderLayers.create(
					TkGun.id("textures/particle/cyclone_front_" + frame + ".png"),
					"mechaniciancombat_cyclone_front_" + frame);
			BACK_LAYERS[frame] = AnchorLockRenderLayers.createDepthTested(
					TkGun.id("textures/particle/cyclone_back_" + frame + ".png"),
					"mechaniciancombat_cyclone_back_" + frame);
		}
	}

	private CycloneRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (context.world() == null
					|| CycloneClientState.effects().isEmpty()) {
				return;
			}
			MultiBufferSource consumers = context.consumers();
			PoseStack matrices = context.matrixStack();
			Matrix4f matrix = matrices.last().pose();
			Vec3 camera = context.camera().position();
			long now = context.world().getGameTime();
			for (int frame = 0; frame < CycloneClientState.FRAME_COUNT; frame++) {
				drawFrame(consumers, matrix, camera, now, frame, false);
				drawFrame(consumers, matrix, camera, now, frame, true);
			}
		});
	}

	private static void drawFrame(MultiBufferSource consumers,
			Matrix4f matrix, Vec3 camera, long now, int frame,
			boolean front) {
		RenderType layer = (front ? FRONT_LAYERS : BACK_LAYERS)[frame];
		VertexConsumer buffer = consumers.getBuffer(layer);
		boolean drew = false;
		for (CycloneClientState.Effect effect
				: CycloneClientState.effects()) {
			int effectFrame = Math.min(CycloneClientState.FRAME_COUNT - 1,
					effect.age(now) / CycloneClientState.FRAME_STEP_TICKS);
			if (effectFrame != frame) {
				continue;
			}
			drawBillboard(matrix, buffer,
					effect.position().subtract(camera));
			drew = true;
		}
		if (drew && consumers instanceof MultiBufferSource.BufferSource immediate) {
			immediate.endBatch(layer);
		}
	}

	/**
	 * Upright camera-facing billboard. Only its horizontal direction follows
	 * the camera; pitch and roll are deliberately excluded.
	 */
	private static void drawBillboard(Matrix4f matrix, VertexConsumer buffer,
			Vec3 center) {
		Vec3 towardCamera = new Vec3(-center.x, 0.0D, -center.z);
		Vec3 right;
		if (towardCamera.lengthSqr() < 1.0E-8D) {
			right = new Vec3(1.0D, 0.0D, 0.0D);
		} else {
			towardCamera = towardCamera.normalize();
			right = new Vec3(-towardCamera.z, 0.0D, towardCamera.x);
		}
		float half = SIZE * 0.5F;
		Vec3 x = right.scale(half);
		Vec3 y = new Vec3(0.0D, half, 0.0D);
		Vec3 bottomLeft = center.subtract(x).subtract(y);
		Vec3 bottomRight = center.add(x).subtract(y);
		Vec3 topRight = center.add(x).add(y);
		Vec3 topLeft = center.subtract(x).add(y);
		vertex(matrix, buffer, bottomLeft, 0.0F, 1.0F);
		vertex(matrix, buffer, bottomRight, 1.0F, 1.0F);
		vertex(matrix, buffer, topRight, 1.0F, 0.0F);
		vertex(matrix, buffer, topLeft, 0.0F, 0.0F);
	}

	private static void vertex(Matrix4f matrix, VertexConsumer buffer,
			Vec3 point, float u, float v) {
		buffer.vertex(matrix, (float) point.x, (float) point.y,
						(float) point.z)
				.color(255, 255, 255, 255)
				.uv(u, v)
				.overlayCoords(OverlayTexture.NO_OVERLAY)
				.uv2(LightTexture.FULL_BRIGHT)
				.normal(0.0F, 1.0F, 0.0F)
				.endVertex();
	}
}
