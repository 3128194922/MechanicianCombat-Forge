package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.net.ProjectileImpactFxPayload;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Camera-facing world billboards for the ammo-specific projectile impacts.
 * Rendering here avoids the short particle packet distance without changing
 * generic near-range flame, smoke, critical or spark particles.
 */
public final class ProjectileImpactFxRenderer {
	private static final RenderType[][] LAYERS;

	static {
		ProjectileImpactFxPayload.Kind[] kinds =
				ProjectileImpactFxPayload.Kind.values();
		LAYERS = new RenderType[kinds.length][];
		for (ProjectileImpactFxPayload.Kind kind : kinds) {
			RenderType[] frames = new RenderType[kind.frameCount()];
			for (int frame = 0; frame < frames.length; frame++) {
				ResourceLocation texture = TkGun.id(
						"textures/particle/" + kind.textureBase()
								+ "_" + frame + ".png");
				frames[frame] = AnchorLockRenderLayers.createDepthTested(
						texture, "mechaniciancombat_projectile_impact_"
								+ kind.textureBase() + "_" + frame);
			}
			LAYERS[kind.id()] = frames;
		}
	}

	private ProjectileImpactFxRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(
				ProjectileImpactFxRenderer::render);
	}

	private static void render(
			WorldRenderContext context) {
		if (context.world() == null
				|| ProjectileImpactFxClientState.effects().isEmpty()) {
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

		for (ProjectileImpactFxClientState.Effect effect
				: ProjectileImpactFxClientState.effects()) {
			int age = effect.age(now);
			if (age >= effect.kind().lifetimeTicks()) {
				continue;
			}
			int frame = Math.min(effect.kind().frameCount() - 1,
					age * effect.kind().frameCount()
							/ effect.kind().lifetimeTicks());
			float progress = Mth.clamp(
					(float) age / effect.kind().lifetimeTicks(),
					0.0F, 1.0F);
			int alpha = Math.round(255.0F
					* Math.max(0.0F, 1.0F - progress * progress));
			RenderType layer = LAYERS[effect.kind().id()][frame];
			VertexConsumer buffer = consumers.getBuffer(layer);
			drawBillboard(matrix, buffer,
					effect.position().subtract(camera),
					right, up,
					effect.kind().halfSize() * 2.0F, alpha);
			if (consumers
					instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch(layer);
			}
		}
	}

	private static void drawBillboard(Matrix4f matrix, VertexConsumer buffer,
			Vec3 center, Vector3f right, Vector3f up, float size, int alpha) {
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
		vertex(matrix, buffer, bottomLeft, 0.0F, 1.0F, alpha);
		vertex(matrix, buffer, bottomRight, 1.0F, 1.0F, alpha);
		vertex(matrix, buffer, topRight, 1.0F, 0.0F, alpha);
		vertex(matrix, buffer, topLeft, 0.0F, 0.0F, alpha);
	}

	private static void vertex(Matrix4f matrix, VertexConsumer buffer,
			Vec3 point, float u, float v, int alpha) {
		buffer.vertex(matrix, (float) point.x, (float) point.y,
						(float) point.z)
				.color(255, 255, 255, alpha)
				.uv(u, v)
				.overlayCoords(OverlayTexture.NO_OVERLAY)
				.uv2(LightTexture.FULL_BRIGHT)
				.normal(0.0F, 1.0F, 0.0F)
				.endVertex();
	}
}
