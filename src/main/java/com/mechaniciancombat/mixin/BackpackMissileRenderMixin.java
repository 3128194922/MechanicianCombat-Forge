package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackFireworkData;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.FireworkEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

/**
 * Renders backpack missile-box rockets with the authored {@code 导弹.bbmodel}
 * geometry:
 * <ul>
 *   <li>Group {@code C} (missile body): nose-tip pivot at {@code (0.5, 4, 0)},
 *       aligned directly along the live 3D velocity vector.</li>
 *   <li>Group {@code F} (ignited exhaust plume + trail fin): hidden during
 *       unpowered cold launch ({@code rocket.isSilent()}), shown full-bright
 *       with subtle pulse flicker once the rocket ignites.</li>
 * </ul>
 */
@Mixin(FireworkEntityRenderer.class)
public abstract class BackpackMissileRenderMixin {
	@Unique
	private static final ResourceLocation MECHANICIANCOMBAT$MISSILE_TEXTURE =
			TkGun.id("textures/entity/backpack_missile.png");
	@Unique
	private static final float MECHANICIANCOMBAT$TEX_SIZE = 48.0F;
	@Unique
	private static final float MECHANICIANCOMBAT$PX = 1.0F / 16.0F;
	@Unique
	private static final Map<Integer, Integer> MECHANICIANCOMBAT$LAST_TRAIL_AGE =
			new HashMap<>();

	@Inject(
			method = "render(Lnet/minecraft/world/entity/projectile/FireworkRocketEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"),
			cancellable = true)
	private void mechaniciancombat$renderMissileBoxRocket(
			FireworkRocketEntity rocket, float yaw, float tickDelta,
			PoseStack matrices, MultiBufferSource consumers, int light,
			CallbackInfo ci) {
		if (!BackpackFireworkData.usesMissileVisual(rocket.getItem())) {
			return;
		}

		Vec3 vel = rocket.getDeltaMovement();
		Vector3f dir;
		if (vel.lengthSqr() > 1.0E-6D) {
			Vec3 n = vel.normalize();
			dir = new Vector3f((float) n.x, (float) n.y, (float) n.z);
		} else {
			float radYaw = (float) Math.toRadians(
					Mth.rotLerp(tickDelta, rocket.yRotO, rocket.getYRot()));
			float radPitch = (float) Math.toRadians(
					Mth.lerp(tickDelta, rocket.xRotO, rocket.getXRot()));
			float cosP = Mth.cos(radPitch);
			dir = new Vector3f(
					-Mth.sin(radYaw) * cosP,
					-Mth.sin(radPitch),
					Mth.cos(radYaw) * cosP);
		}
		if (dir.lengthSquared() < 1.0E-6F) {
			dir.set(0.0F, 1.0F, 0.0F);
		} else {
			dir.normalize();
		}

		Quaternionf orient;
		if (dir.y < -0.9999F) {
			orient = new Quaternionf().rotationX((float) Math.PI);
		} else {
			orient = new Quaternionf().rotationTo(new Vector3f(0.0F, 1.0F, 0.0F), dir);
		}

		matrices.pushPose();
		try {
			// Pivot at missile nose tip (group C origin = (0.5, 4, 0) in 导弹.bbmodel).
			matrices.translate(0.0F, 0.12F, 0.0F);
			matrices.mulPose(orient);

			VertexConsumer consumer = consumers.getBuffer(
					RenderType.entityCutoutNoCull(MECHANICIANCOMBAT$MISSILE_TEXTURE));

			// Group C: missile body (from=(0,0,-1) to=(1,4,1) relative to nose (0.5,4,0))
			mechaniciancombat$drawBodyC(matrices, consumer, light);

			// Group F: exhaust plume + trail fin (visible only after ignition!)
			if (!rocket.isSilent()) {
				float tickCount = rocket.tickCount + tickDelta;
				float flicker = 0.90F + 0.16F * Mth.sin(tickCount * 1.9F);
				matrices.pushPose();
				// Anchor flicker scale at nozzle base y = -4 px (group F origin (0.5,0,0))
				matrices.translate(0.0F, -4.0F * MECHANICIANCOMBAT$PX, 0.0F);
				matrices.scale(1.0F, flicker, 1.0F);
				matrices.translate(0.0F, 4.0F * MECHANICIANCOMBAT$PX, 0.0F);
				mechaniciancombat$drawEffectF(matrices, consumer,
						LightTexture.FULL_BRIGHT);
				matrices.popPose();
			}
		} finally {
			matrices.popPose();
		}
		mechaniciancombat$spawnClientTrail(rocket, dir);
		ci.cancel();
	}

	@Unique
	private static void mechaniciancombat$spawnClientTrail(
			FireworkRocketEntity rocket, Vector3f dir) {
		int id = rocket.getId();
		int tickCount = rocket.tickCount;
		Integer prevAge = MECHANICIANCOMBAT$LAST_TRAIL_AGE.get(id);
		if (prevAge != null && prevAge == tickCount) {
			return;
		}
		if (MECHANICIANCOMBAT$LAST_TRAIL_AGE.size() > 64) {
			MECHANICIANCOMBAT$LAST_TRAIL_AGE.clear();
		}
		MECHANICIANCOMBAT$LAST_TRAIL_AGE.put(id, tickCount);
		var world = rocket.level();
		if (world == null) {
			return;
		}
		if (rocket.isSilent() || tickCount < 3) {
			return;
		}
		double tailDist = 0.45D;
		double tx = rocket.getX() - dir.x * tailDist;
		double ty = rocket.getY() + 0.12D - dir.y * tailDist;
		double tz = rocket.getZ() - dir.z * tailDist;
		net.minecraft.client.Minecraft client =
				net.minecraft.client.Minecraft.getInstance();
		if (client != null && client.gameRenderer != null
				&& client.gameRenderer.getMainCamera() != null) {
			Vec3 camPos = client.gameRenderer.getMainCamera().getPosition();
			if (camPos.distanceToSqr(tx, ty, tz) < 3.5D * 3.5D) {
				return;
			}
		}
		// Throttled rocket flame (10 Hz) & light smoke (5 Hz) trail to keep vision clear.
		if ((tickCount % 2) == 0) {
			world.addParticle(ParticleTypes.FLAME,
					tx, ty, tz,
					-dir.x * 0.05D, -dir.y * 0.05D, -dir.z * 0.05D);
		}
		if ((tickCount % 4) == 0) {
			world.addParticle(ParticleTypes.SMOKE,
					tx, ty, tz,
					-dir.x * 0.03D, -dir.y * 0.03D + 0.01D, -dir.z * 0.03D);
		}
	}

	@Unique
	private static void mechaniciancombat$drawBodyC(
			PoseStack matrices, VertexConsumer buf, int light) {
		float x0 = -0.5F * MECHANICIANCOMBAT$PX;
		float x1 = 0.5F * MECHANICIANCOMBAT$PX;
		float y0 = -4.0F * MECHANICIANCOMBAT$PX;
		float y1 = 0.0F;
		float z0 = -1.0F * MECHANICIANCOMBAT$PX;
		float z1 = 1.0F * MECHANICIANCOMBAT$PX;
		// Exact UVs from 导弹.bbmodel group 'C' (48x48 atlas)
		mechaniciancombat$north(matrices, buf, x0, x1, y0, y1, z0, 5, 24, 6, 28, light);
		mechaniciancombat$south(matrices, buf, x0, x1, y0, y1, z1, 6, 24, 7, 28, light);
		mechaniciancombat$east(matrices, buf, x1, y0, y1, z0, z1, 7, 24, 5, 28, light);
		mechaniciancombat$west(matrices, buf, x0, y0, y1, z0, z1, 5, 24, 7, 28, light);
		mechaniciancombat$up(matrices, buf, x0, x1, y1, z0, z1, 6, 26, 7, 24, false, light);
		mechaniciancombat$down(matrices, buf, x0, x1, y0, z0, z1, 5, 25, 6, 27, false, light);
	}

	@Unique
	private static void mechaniciancombat$drawEffectF(
			PoseStack matrices, VertexConsumer buf, int light) {
		// Cube 1: nozzle core from=(0,-3,-1.5) to=(1,0,1.5) -> rel nose: x=[-0.5,0.5], y=[-7,-4], z=[-1.5,1.5]
		float x0 = -0.5F * MECHANICIANCOMBAT$PX;
		float x1 = 0.5F * MECHANICIANCOMBAT$PX;
		float y0 = -7.0F * MECHANICIANCOMBAT$PX;
		float y1 = -4.0F * MECHANICIANCOMBAT$PX;
		float z0 = -1.5F * MECHANICIANCOMBAT$PX;
		float z1 = 1.5F * MECHANICIANCOMBAT$PX;
		mechaniciancombat$north(matrices, buf, x0, x1, y0, y1, z0, 17, 20, 16, 23, light);
		mechaniciancombat$south(matrices, buf, x0, x1, y0, y1, z1, 17, 20, 16, 23, light);
		mechaniciancombat$east(matrices, buf, x1, y0, y1, z0, z1, 19, 20, 16, 23, light);
		mechaniciancombat$west(matrices, buf, x0, y0, y1, z0, z1, 19, 20, 16, 23, light);
		mechaniciancombat$up(matrices, buf, x0, x1, y1, z0, z1, 16, 21, 19, 20, true, light);
		mechaniciancombat$down(matrices, buf, x0, x1, y0, z0, z1, 16, 24, 19, 23, true, light);

		// Cube 2: exhaust plume plane from=(0.5,-9,-1.5) to=(0.5,-3,1.5) -> rel nose: x=0, y=[-13,-7], z=[-1.5,1.5]
		float ty0 = -13.0F * MECHANICIANCOMBAT$PX;
		float ty1 = -7.0F * MECHANICIANCOMBAT$PX;
		mechaniciancombat$west(matrices, buf, 0.0F, ty0, ty1, z0, z1, 19, 24, 16, 30, light);
	}

	@Unique
	private static void mechaniciancombat$north(PoseStack ms, VertexConsumer b,
			float x0, float x1, float y0, float y1, float z,
			float u0, float v0, float u1, float v1, int light) {
		mechaniciancombat$quad(ms, b,
				x1, y1, z, u0, v0,
				x0, y1, z, u1, v0,
				x0, y0, z, u1, v1,
				x1, y0, z, u0, v1,
				0, 0, -1, light);
	}

	@Unique
	private static void mechaniciancombat$south(PoseStack ms, VertexConsumer b,
			float x0, float x1, float y0, float y1, float z,
			float u0, float v0, float u1, float v1, int light) {
		mechaniciancombat$quad(ms, b,
				x0, y1, z, u0, v0,
				x1, y1, z, u1, v0,
				x1, y0, z, u1, v1,
				x0, y0, z, u0, v1,
				0, 0, 1, light);
	}

	@Unique
	private static void mechaniciancombat$east(PoseStack ms, VertexConsumer b,
			float x, float y0, float y1, float z0, float z1,
			float u0, float v0, float u1, float v1, int light) {
		mechaniciancombat$quad(ms, b,
				x, y1, z1, u0, v0,
				x, y1, z0, u1, v0,
				x, y0, z0, u1, v1,
				x, y0, z1, u0, v1,
				1, 0, 0, light);
	}

	@Unique
	private static void mechaniciancombat$west(PoseStack ms, VertexConsumer b,
			float x, float y0, float y1, float z0, float z1,
			float u0, float v0, float u1, float v1, int light) {
		mechaniciancombat$quad(ms, b,
				x, y1, z0, u0, v0,
				x, y1, z1, u1, v0,
				x, y0, z1, u1, v1,
				x, y0, z0, u0, v1,
				-1, 0, 0, light);
	}

	@Unique
	private static void mechaniciancombat$up(PoseStack ms, VertexConsumer b,
			float x0, float x1, float y, float z0, float z1,
			float u0, float v0, float u1, float v1, boolean rot90, int light) {
		if (rot90) {
			mechaniciancombat$quad(ms, b,
					x0, y, z0, u0, v1,
					x1, y, z0, u0, v0,
					x1, y, z1, u1, v0,
					x0, y, z1, u1, v1,
					0, 1, 0, light);
		} else {
			mechaniciancombat$quad(ms, b,
					x0, y, z0, u0, v0,
					x1, y, z0, u1, v0,
					x1, y, z1, u1, v1,
					x0, y, z1, u0, v1,
					0, 1, 0, light);
		}
	}

	@Unique
	private static void mechaniciancombat$down(PoseStack ms, VertexConsumer b,
			float x0, float x1, float y, float z0, float z1,
			float u0, float v0, float u1, float v1, boolean rot90, int light) {
		if (rot90) {
			mechaniciancombat$quad(ms, b,
					x0, y, z1, u0, v1,
					x1, y, z1, u0, v0,
					x1, y, z0, u1, v0,
					x0, y, z0, u1, v1,
					0, -1, 0, light);
		} else {
			mechaniciancombat$quad(ms, b,
					x0, y, z1, u0, v0,
					x1, y, z1, u1, v0,
					x1, y, z0, u1, v1,
					x0, y, z0, u0, v1,
					0, -1, 0, light);
		}
	}

	@Unique
	private static void mechaniciancombat$quad(PoseStack ms, VertexConsumer b,
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float x3, float y3, float z3, float u3, float v3,
			float nx, float ny, float nz, int light) {
		PoseStack.Pose entry = ms.last();
		Matrix4f mat = entry.pose();
		float inv = 1.0F / MECHANICIANCOMBAT$TEX_SIZE;
		b.vertex(mat, x0, y0, z0).color(255, 255, 255, 255)
				.uv(u0 * inv, v0 * inv)
				.overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
				.normal(entry.normal(), nx, ny, nz).endVertex();
		b.vertex(mat, x1, y1, z1).color(255, 255, 255, 255)
				.uv(u1 * inv, v1 * inv)
				.overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
				.normal(entry.normal(), nx, ny, nz).endVertex();
		b.vertex(mat, x2, y2, z2).color(255, 255, 255, 255)
				.uv(u2 * inv, v2 * inv)
				.overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
				.normal(entry.normal(), nx, ny, nz).endVertex();
		b.vertex(mat, x3, y3, z3).color(255, 255, 255, 255)
				.uv(u3 * inv, v3 * inv)
				.overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
				.normal(entry.normal(), nx, ny, nz).endVertex();
	}
}
