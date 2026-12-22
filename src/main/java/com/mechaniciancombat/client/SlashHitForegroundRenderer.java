package com.mechaniciancombat.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/** Foreground 3x3-block slash-hit & kill-spark renderer (48x48 px @ 16 px/block). */
public final class SlashHitForegroundRenderer {
	private static final float PIXELS_PER_BLOCK = 16.0F;
	private static final float SIZE = 48.0F / PIXELS_PER_BLOCK;
	private static final RenderType[][] DEPTH_LAYERS =
			new RenderType[SlashHitClientState.PATTERN_COUNT]
					[SlashHitClientState.FRAME_COUNT];
	private static final RenderType[][] STENCIL_LAYERS =
			new RenderType[SlashHitClientState.PATTERN_COUNT]
					[SlashHitClientState.FRAME_COUNT];
	private static final RenderType TARGET_MASK =
			AnchorLockRenderLayers.createStencilMask(
					"mechaniciancombat_slash_hit_target_mask");

	static {
		for (int pattern = 0;
				pattern < SlashHitClientState.PATTERN_COUNT; pattern++) {
			int frames = SlashHitClientState.frameCount(pattern);
			boolean killSpark = pattern == SlashHitClientState.KILL_SPARK_PATTERN;
			for (int frame = 0; frame < frames; frame++) {
				String texPath = killSpark
						? "textures/particle/kill_spark_" + frame + ".png"
						: "textures/particle/slash_hit_" + (pattern + 1)
								+ "_" + frame + ".png";
				String nameSuffix = killSpark
						? "kill_spark_" + frame
						: (pattern + 1) + "_" + frame;
				DEPTH_LAYERS[pattern][frame] =
						AnchorLockRenderLayers.createDepthTested(
						TkGun.id(texPath),
						"mechaniciancombat_slash_hit_depth_"
								+ nameSuffix);
				STENCIL_LAYERS[pattern][frame] =
						AnchorLockRenderLayers.create(
						TkGun.id(texPath),
						"mechaniciancombat_slash_hit_"
								+ nameSuffix);
			}
		}
	}

	private record PreparedEffect(SlashHitClientState.Effect effect,
								  Entity target, int frame,
								  int stencilValue) {
	}

	private SlashHitForegroundRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(
				SlashHitForegroundRenderer::render);
	}

	private static void render(WorldRenderContext context) {
		if (context.world() == null) {
			return;
		}
		List<SlashHitClientState.Effect> effects =
				SlashHitClientState.effects();
		if (effects.isEmpty()) {
			return;
		}
		long now = context.world().getGameTime();
		List<PreparedEffect> prepared = new ArrayList<>();
		for (SlashHitClientState.Effect effect : effects) {
			int frame = effect.age(now);
			if (frame >= effect.maxFrames()
					|| prepared.size() >= 255) {
				continue;
			}
			Entity target = context.world().getEntity(
					effect.targetEntityId());
			if (!effect.isKillSpark() && (target == null || !target.isAlive())) {
				continue;
			}
			prepared.add(new PreparedEffect(effect, target, frame,
					prepared.size() + 1));
		}
		if (prepared.isEmpty()) {
			return;
		}

		MultiBufferSource consumers = context.consumers();
		Matrix4f matrix = context.matrixStack().last().pose();
		Vec3 camera = context.camera().position();
		Vector3f right = context.camera().getRotation()
				.transform(new Vector3f(1.0F, 0.0F, 0.0F));
		Vector3f up = context.camera().getRotation()
				.transform(new Vector3f(0.0F, 1.0F, 0.0F));

		boolean stencil = SlashHitStencilBuffer.begin(
				Minecraft.getInstance().getMainRenderTarget());
		try {
			if (stencil) {
				writeTargetMasks(consumers, matrix, camera, prepared);
			}
			for (PreparedEffect effect : prepared) {
				drawEffect(consumers, matrix, camera, right, up,
						effect, stencil);
			}
		} finally {
			if (stencil) {
				SlashHitStencilBuffer.end();
			}
		}
	}

	private static void writeTargetMasks(MultiBufferSource consumers,
			Matrix4f matrix, Vec3 camera,
			List<PreparedEffect> effects) {
		GlStateManager._stencilMask(0xFF);
		GlStateManager._stencilOp(GL11.GL_KEEP, GL11.GL_KEEP,
				GL11.GL_REPLACE);
		for (PreparedEffect effect : effects) {
			if (effect.target() == null) {
				continue;
			}
			GlStateManager._stencilFunc(GL11.GL_ALWAYS,
					effect.stencilValue(), 0xFF);
			VertexConsumer buffer = consumers.getBuffer(TARGET_MASK);
			drawMaskBox(buffer, matrix, camera,
					effect.target().getBoundingBox());
			if (consumers
					instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch(TARGET_MASK);
			}
		}
		GlStateManager._stencilMask(0x00);
		GlStateManager._stencilOp(GL11.GL_KEEP, GL11.GL_KEEP,
				GL11.GL_KEEP);
	}

	private static void drawEffect(MultiBufferSource consumers,
			Matrix4f matrix, Vec3 camera, Vector3f right, Vector3f up,
			PreparedEffect effect, boolean stencil) {
		SlashHitClientState.Effect state = effect.effect();
		boolean useStencil = stencil && effect.target() != null;
		if (useStencil) {
			GlStateManager._stencilFunc(GL11.GL_NOTEQUAL,
					effect.stencilValue(), 0xFF);
		}
		drawEffectLayer(consumers, matrix, camera, right, up, effect,
				DEPTH_LAYERS[state.pattern()][effect.frame()]);
		if (useStencil) {
			GlStateManager._stencilFunc(GL11.GL_EQUAL,
					effect.stencilValue(), 0xFF);
			drawEffectLayer(consumers, matrix, camera, right, up, effect,
					STENCIL_LAYERS[state.pattern()][effect.frame()]);
		}
	}

	private static void drawEffectLayer(MultiBufferSource consumers,
			Matrix4f matrix, Vec3 camera, Vector3f right, Vector3f up,
			PreparedEffect effect, RenderType layer) {
		VertexConsumer buffer = consumers.getBuffer(layer);
		drawBillboard(matrix, buffer,
				SlashHitClientState.position(effect.effect(), effect.target())
						.subtract(camera),
				right, up);
		if (consumers instanceof MultiBufferSource.BufferSource immediate) {
			immediate.endBatch(layer);
		}
	}

	private static void drawMaskBox(VertexConsumer buffer, Matrix4f matrix,
			Vec3 camera, AABB box) {
		float minX = (float) (box.minX - camera.x);
		float minY = (float) (box.minY - camera.y);
		float minZ = (float) (box.minZ - camera.z);
		float maxX = (float) (box.maxX - camera.x);
		float maxY = (float) (box.maxY - camera.y);
		float maxZ = (float) (box.maxZ - camera.z);
		maskQuad(buffer, matrix, minX, minY, minZ, maxX, minY, minZ,
				maxX, minY, maxZ, minX, minY, maxZ);
		maskQuad(buffer, matrix, minX, maxY, minZ, minX, maxY, maxZ,
				maxX, maxY, maxZ, maxX, maxY, minZ);
		maskQuad(buffer, matrix, minX, minY, minZ, minX, maxY, minZ,
				maxX, maxY, minZ, maxX, minY, minZ);
		maskQuad(buffer, matrix, minX, minY, maxZ, maxX, minY, maxZ,
				maxX, maxY, maxZ, minX, maxY, maxZ);
		maskQuad(buffer, matrix, minX, minY, minZ, minX, minY, maxZ,
				minX, maxY, maxZ, minX, maxY, minZ);
		maskQuad(buffer, matrix, maxX, minY, minZ, maxX, maxY, minZ,
				maxX, maxY, maxZ, maxX, minY, maxZ);
	}

	private static void maskQuad(VertexConsumer buffer, Matrix4f matrix,
			float x0, float y0, float z0, float x1, float y1, float z1,
			float x2, float y2, float z2, float x3, float y3, float z3) {
		maskVertex(buffer, matrix, x0, y0, z0);
		maskVertex(buffer, matrix, x1, y1, z1);
		maskVertex(buffer, matrix, x2, y2, z2);
		maskVertex(buffer, matrix, x3, y3, z3);
	}

	private static void maskVertex(VertexConsumer buffer, Matrix4f matrix,
			float x, float y, float z) {
		buffer.vertex(matrix, x, y, z).color(255, 255, 255, 255).endVertex();
	}

	private static void drawBillboard(Matrix4f matrix, VertexConsumer buffer,
			Vec3 center, Vector3f right, Vector3f up) {
		float half = SIZE * 0.5F;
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
