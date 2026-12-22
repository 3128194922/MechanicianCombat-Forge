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
import org.joml.Vector3f;

/** Camera-facing foreground rendering for the authored skill-spark flipbook. */
public final class SkillSparkForegroundRenderer {
	private static final int FRAME_COUNT = 5;
	private static final float SIZE = 3.0F;
	private static final RenderType[] LAYERS = new RenderType[FRAME_COUNT];

	static {
		for (int frame = 0; frame < FRAME_COUNT; frame++) {
			LAYERS[frame] = createLayer(
					TkGun.id("textures/particle/skill_spark_" + frame + ".png"),
					frame);
		}
	}

	private SkillSparkForegroundRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (context.world() == null
					|| SkillSparkClientState.effects().isEmpty()) {
				return;
			}
			MultiBufferSource consumers = context.consumers();
			PoseStack matrices = context.matrixStack();
			Matrix4f matrix = matrices.last().pose();
			Vec3 camera = context.camera().position();
			Vector3f right = context.camera().getRotation()
					.transform(new Vector3f(1.0F, 0.0F, 0.0F));
			Vector3f up = context.camera().getRotation()
					.transform(new Vector3f(0.0F, 1.0F, 0.0F));
			long now = context.world().getGameTime();
			for (int frameIndex = 0;
					frameIndex < FRAME_COUNT; frameIndex++) {
				RenderType layer = LAYERS[frameIndex];
				VertexConsumer buffer = consumers.getBuffer(layer);
				boolean drew = false;
				for (SkillSparkClientState.Effect effect
						: SkillSparkClientState.effects()) {
					int frame = Math.min(FRAME_COUNT - 1,
							effect.age(now)
									* effect.framesPerSecond() / 20);
					if (frame != frameIndex) {
						continue;
					}
					drawBillboard(matrix, buffer,
							effect.position().subtract(camera),
							right, up, SIZE);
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
		return AnchorLockRenderLayers.create(texture,
				"mechaniciancombat_skill_spark_" + frame);
	}

	private static void drawBillboard(Matrix4f matrix, VertexConsumer buffer,
			Vec3 center, Vector3f right, Vector3f up, float size) {
		float half = size * 0.5F;
		Vector3f left = new Vector3f(right).mul(-half);
		Vector3f rightSide = new Vector3f(right).mul(half);
		Vector3f below = new Vector3f(up).mul(-half);
		Vector3f top = new Vector3f(up).mul(half);
		Vec3 bottomLeft = center.add(left.x + below.x,
				left.y + below.y, left.z + below.z);
		Vec3 bottomRight = center.add(rightSide.x + below.x,
				rightSide.y + below.y, rightSide.z + below.z);
		Vec3 topRight = center.add(rightSide.x + top.x,
				rightSide.y + top.y, rightSide.z + top.z);
		Vec3 topLeft = center.add(left.x + top.x,
				left.y + top.y, left.z + top.z);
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
