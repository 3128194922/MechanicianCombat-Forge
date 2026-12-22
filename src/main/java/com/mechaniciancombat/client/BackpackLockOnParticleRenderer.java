package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Six-frame backpack lock marker, holding its final frame until unlock. */
public final class BackpackLockOnParticleRenderer {
	private static final int FRAME_COUNT = 6;
	private static final int TICKS_PER_FRAME = 2;
	private static final float SIZE = 4.0F;
	private static final RenderType[] LAYERS = new RenderType[FRAME_COUNT];
	private static final Map<Integer, Long> STARTED_AT = new HashMap<>();

	static {
		for (int frame = 0; frame < FRAME_COUNT; frame++) {
			LAYERS[frame] = AnchorLockRenderLayers.create(
					TkGun.id("textures/particle/backpack_lock_on_"
							+ frame + ".png"),
					"mechaniciancombat_backpack_lock_on_" + frame);
		}
	}

	private BackpackLockOnParticleRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			Minecraft client = Minecraft.getInstance();
			if (context.world() == null || client.player == null) {
				STARTED_AT.clear();
				return;
			}
			List<Integer> targetIds = HelmetClientState.isVisorOccluded(client.player)
					? CombatBackpackClientState.lockOnTargetEntityIds()
					: CombatBackpackClientState.summonAntennaTargetEntityIds();
			long now = context.world().getGameTime();
			Set<Integer> live = new HashSet<>(targetIds);
			STARTED_AT.keySet().removeIf(id -> !live.contains(id));
			if (targetIds.isEmpty()) {
				return;
			}
			for (int targetId : targetIds) {
				STARTED_AT.putIfAbsent(targetId, now);
			}
			MultiBufferSource consumers = context.consumers();
			Matrix4f matrix = context.matrixStack().last().pose();
			Vec3 camera = context.camera().position();
			Vector3f right = context.camera().getRotation()
					.transform(new Vector3f(1.0F, 0.0F, 0.0F));
			Vector3f up = context.camera().getRotation()
					.transform(new Vector3f(0.0F, 1.0F, 0.0F));
			for (int frame = 0; frame < FRAME_COUNT; frame++) {
				RenderType layer = LAYERS[frame];
				VertexConsumer buffer = consumers.getBuffer(layer);
				boolean drew = false;
				for (int targetId : targetIds) {
					Entity target = context.world().getEntity(targetId);
					if (target == null || !target.isAlive()) {
						continue;
					}
					long age = Math.max(0L, now - STARTED_AT.get(targetId));
					int targetFrame = Math.min(FRAME_COUNT - 1,
							(int) (age / TICKS_PER_FRAME));
					if (targetFrame != frame) {
						continue;
					}
					Vec3 center = target.getBoundingBox().getCenter()
							.subtract(camera);
					drawBillboard(matrix, buffer, center, right, up);
					drew = true;
				}
				if (drew && consumers
						instanceof MultiBufferSource.BufferSource immediate) {
					immediate.endBatch(layer);
				}
			}
		});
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

	public static void clear() {
		STARTED_AT.clear();
	}
}
