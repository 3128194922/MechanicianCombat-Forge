package com.mechaniciancombat.client;

import com.mechaniciancombat.MortarTrajectory;
import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * Renders the curved mortar trajectory ribbon and looping lock-on landing marker.
 *
 * <ul>
 *   <li>Instead of drawing the entire sky-high parabola, both the launch side
 *       and (when visor-occluded) the landing side stay visible up to roughly
 *       10 blocks above their respective endpoints and fade smoothly to
 *       transparent above that height.</li>
 *   <li>Visor occluded (helmet closed): renders both launch and landing ribbon
 *       segments, the 6-frame looping {@code lock-on} landing target ring, and
 *       the landing arrow.</li>
 *   <li>Visor open (helmet unoccluded): renders only the ascending launch
 *       segment with no landing marker.</li>
 * </ul>
 */
public final class MortarTrajectoryRenderer {
	private static final ResourceLocation TRAJECTORY_TEXTURE =
			TkGun.id("textures/entity/mortar_trajectory.png");
	private static final ResourceLocation TARGET_TEXTURE =
			TkGun.id("textures/entity/mortar_target.png");
	private static final ResourceLocation ARROW_TEXTURE =
			TkGun.id("textures/entity/mortar_arrow.png");
	private static final float RIBBON_HALF_WIDTH = 0.15625F;
	/** Non-transparent arrow columns in 16x16 mortar_trajectory.png span x=0..4. */
	private static final float TRAJECTORY_U_MAX = 5.0F / 16.0F;
	private static final float TARGET_HALF_SIZE = 2.0F;
	/** 6 frames @ 100 ms/frame (= 2 ticks/frame) from lock-on.gif. */
	private static final int TARGET_FRAME_COUNT = 6;
	private static final int TARGET_FRAME_TICKS = 2;
	private static final float UNOCCLUDED_FADE_START = 0.45F;
	/** Height above launch/landing where trajectory ribbon starts fading out. */
	private static final double ENDPOINT_FADE_START_HEIGHT = 10.0D;
	/** Height above launch/landing where trajectory ribbon becomes fully transparent. */
	private static final double ENDPOINT_FADE_END_HEIGHT = 14.0D;
	private static final double SHELL_FADE_INNER_RADIUS = 2.0D;
	private static final double SHELL_FADE_OUTER_RADIUS = 5.0D;
	private static final double ORIGIN_SMOOTH_RATE = 32.0D;
	private static final double TARGET_SMOOTH_RATE = 18.0D;

	private static volatile MortarTrajectory.Result latestResult;
	private static Vec3 smoothedOrigin;
	private static Vec3 smoothedTarget;
	private static long lastSmoothNanos;

	private MortarTrajectoryRenderer() {
	}

	public static MortarTrajectory.Result latestResult() {
		return latestResult;
	}

	public static void clear() {
		latestResult = null;
		smoothedOrigin = null;
		smoothedTarget = null;
		lastSmoothNanos = 0L;
	}

	/** Computes and caches the current local player's mortar trajectory. */
	public static MortarTrajectory.Result computeForLocalPlayer(
			Minecraft client, float tickDelta) {
		if (client == null || client.player == null || client.level == null) {
			clear();
			return null;
		}
		Player player = client.player;
		if (!TkGun.holdingGun(player)
				|| !TkGun.definition(player).id().equals(TkGun.id("bowgun"))
				|| !GunClientState.isMortarPreviewActive(player.getId())) {
			clear();
			return null;
		}
		Camera camera = client.gameRenderer.getMainCamera();
		Vec3 camPos = camera.getPosition();
		Vec3 camDir = Vec3.directionFromRotation(camera.getXRot(), camera.getYRot());
		Vec3 cameraTarget = MortarTrajectory.findAimTarget(
				client.level, player, camPos, camDir);
		Vec3 rawOrigin = launchOrigin(player, tickDelta);

		// Continuously rotate the camera aim vector around Y by the lag between
		// the 8 deg/tick body yaw and camera yaw (no threshold or parallax snap).
		float yBodyRot = ThunderHammerExAimController.renderYaw(player, tickDelta);
		float deltaYaw = Mth.wrapDegrees(yBodyRot - camera.getYRot());
		double dx = cameraTarget.x - rawOrigin.x;
		double dz = cameraTarget.z - rawOrigin.z;
		double horizDist = Math.hypot(dx, dz);
		if (horizDist < 1.5D) {
			double yawRad = Math.toRadians(yBodyRot);
			dx = -Math.sin(yawRad) * 1.5D;
			dz = Math.cos(yawRad) * 1.5D;
		} else if (Math.abs(deltaYaw) > 1.0E-3F) {
			double rad = Math.toRadians(deltaYaw);
			double cos = Math.cos(rad);
			double sin = Math.sin(rad);
			double rotX = dx * cos - dz * sin;
			double rotZ = dx * sin + dz * cos;
			dx = rotX;
			dz = rotZ;
		}
		Vec3 rawTarget = new Vec3(rawOrigin.x + dx, cameraTarget.y,
				rawOrigin.z + dz);

		// Frame-rate-independent damping removes 20 Hz tick quantization and
		// single-frame terrain-ledge snaps during horizontal panning.
		long nowNanos = System.nanoTime();
		if (smoothedOrigin == null || smoothedTarget == null
				|| lastSmoothNanos == 0L
				|| nowNanos - lastSmoothNanos > 250_000_000L) {
			smoothedOrigin = rawOrigin;
			smoothedTarget = rawTarget;
		} else {
			double dt = Math.max(0.0D,
					Math.min(0.1D, (nowNanos - lastSmoothNanos) * 1.0E-9D));
			double originAlpha = 1.0D - Math.exp(-dt * ORIGIN_SMOOTH_RATE);
			double targetAlpha = 1.0D - Math.exp(-dt * TARGET_SMOOTH_RATE);
			smoothedOrigin = smoothedOrigin.lerp(rawOrigin, originAlpha);
			smoothedTarget = smoothedTarget.lerp(rawTarget, targetAlpha);
		}
		lastSmoothNanos = nowNanos;

		MortarTrajectory.Result result = MortarTrajectory.solve(
				client.level, player, smoothedOrigin, smoothedTarget);
		latestResult = result;
		return result;
	}

	private static Vec3 launchOrigin(Player player, float tickDelta) {
		Vec3 playerCenter = player.getPosition(tickDelta).add(0.0D, 1.0D, 0.0D);
		Vec3 aim = com.mechaniciancombat.client.rig.BowgunRigRenderer
				.aimPosition(player.getId());
		if (aim == null) {
			aim = TkGunClient.aimWorldPos();
		}
		if (aim != null && aim.distanceToSqr(playerCenter) <= 9.0D) {
			return aim;
		}
		Vec3 muzzle = TkGunClient.muzzleWorldPos();
		if (muzzle != null && muzzle.distanceToSqr(playerCenter) <= 9.0D) {
			return muzzle;
		}
		double yawRad = Math.toRadians(
				ThunderHammerExAimController.renderYaw(player, tickDelta));
		return player.getPosition(tickDelta).add(-Math.sin(yawRad) * 0.65D, 1.35D,
				Math.cos(yawRad) * 0.65D);
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			Minecraft client = Minecraft.getInstance();
			if (client.options.hideGui || context.world() == null
					|| client.player == null) {
				latestResult = null;
				return;
			}
			float tickDelta = context.tickCounter().getGameTimeDeltaPartialTick(false);
			MortarTrajectory.Result result = computeForLocalPlayer(client, tickDelta);
			if (result == null || result.points().size() < 2) {
				return;
			}
			boolean visorOccluded = HelmetClientState.isVisorOccluded(client.player);
			MultiBufferSource consumers = context.consumers();
			PoseStack matrices = context.matrixStack();
			WorldRenderContext.CameraView camera = context.camera();
			Vec3 camPos = camera.position();
			long worldTime = context.world().getGameTime();

			matrices.pushPose();
			Matrix4f matrix = matrices.last().pose();
			List<Vec3> flyingShells = activeMortarShellPositions(
					client, tickDelta);
			drawTrajectoryRibbon(matrix, consumers, result.points(), camPos,
					visorOccluded, flyingShells);
			if (visorOccluded && result.hitSurface()) {
				drawTargetRing(matrix, consumers, result.hitPos(),
						result.hitNormal(), camPos, worldTime);
				drawLandingArrow(matrix, consumers, result.hitPos(),
						camera, camPos, worldTime, tickDelta);
			}
			matrices.popPose();
		});
	}

	private static List<Vec3> activeMortarShellPositions(Minecraft client,
														  float tickDelta) {
		if (client.level == null || client.player == null) {
			return List.of();
		}
		List<com.mechaniciancombat.entity.BulletEntity> shells =
				client.level.getEntitiesOfClass(
						com.mechaniciancombat.entity.BulletEntity.class,
						client.player.getBoundingBox().inflate(80.0D),
						b -> b.isAlive()
								&& b.bulletStyle()
										== com.mechaniciancombat.entity.BulletEntity.STYLE_MORTAR_SHELL);
		if (shells.isEmpty()) {
			return List.of();
		}
		List<Vec3> positions = new java.util.ArrayList<>(shells.size());
		for (com.mechaniciancombat.entity.BulletEntity shell : shells) {
			positions.add(shell.getPosition(tickDelta));
		}
		return positions;
	}

	private static float shellProximityFade(Vec3 point, List<Vec3> shells) {
		if (shells.isEmpty()) {
			return 1.0F;
		}
		double minDist = Double.MAX_VALUE;
		for (Vec3 shellPos : shells) {
			double d = point.distanceTo(shellPos);
			if (d < minDist) {
				minDist = d;
			}
		}
		if (minDist <= SHELL_FADE_INNER_RADIUS) {
			return 0.0F;
		}
		if (minDist >= SHELL_FADE_OUTER_RADIUS) {
			return 1.0F;
		}
		return (float) ((minDist - SHELL_FADE_INNER_RADIUS)
				/ (SHELL_FADE_OUTER_RADIUS - SHELL_FADE_INNER_RADIUS));
	}

	private static int findApexIndex(List<Vec3> points) {
		int apex = 0;
		double maxY = points.get(0).y;
		for (int i = 1; i < points.size(); i++) {
			double y = points.get(i).y;
			if (y >= maxY) {
				maxY = y;
				apex = i;
			} else {
				break;
			}
		}
		return Math.max(1, Math.min(points.size() - 1, apex));
	}

	private static float unoccludedAlphaFactor(float progress) {
		if (progress <= UNOCCLUDED_FADE_START) {
			return 1.0F;
		}
		float fade = (progress - UNOCCLUDED_FADE_START)
				/ (1.0F - UNOCCLUDED_FADE_START);
		return Mth.clamp(1.0F - fade, 0.0F, 1.0F);
	}

	private static float heightFadeFactor(double heightAboveAnchor) {
		if (heightAboveAnchor <= ENDPOINT_FADE_START_HEIGHT) {
			return 1.0F;
		}
		if (heightAboveAnchor >= ENDPOINT_FADE_END_HEIGHT) {
			return 0.0F;
		}
		return (float) ((ENDPOINT_FADE_END_HEIGHT - heightAboveAnchor)
				/ (ENDPOINT_FADE_END_HEIGHT - ENDPOINT_FADE_START_HEIGHT));
	}

	private static float vertexEndpointAlpha(int vertexIndex,
											 List<Vec3> points,
											 int apexIndex,
											 double originY,
											 double endY,
											 boolean fullArc,
											 boolean smoothLowApexCliff,
											 float unoccludedProgress) {
		Vec3 point = points.get(vertexIndex);
		if (vertexIndex <= apexIndex) {
			float alpha = heightFadeFactor(point.y - originY);
			if (!fullArc) {
				alpha = Math.min(alpha, unoccludedAlphaFactor(unoccludedProgress));
			} else if (smoothLowApexCliff) {
				float apexTaper = Mth.clamp(
						(apexIndex - vertexIndex) / 4.0F, 0.0F, 1.0F);
				alpha = Math.min(alpha, apexTaper);
			}
			return alpha;
		}
		if (!fullArc) {
			return 0.0F;
		}
		return heightFadeFactor(point.y - endY);
	}

	private static void drawTrajectoryRibbon(Matrix4f matrix,
											 MultiBufferSource consumers,
											 List<Vec3> points,
											 Vec3 camPos,
											 boolean fullArc,
											 List<Vec3> flyingShells) {
		RenderType layer = RenderType.entityTranslucent(TRAJECTORY_TEXTURE);
		VertexConsumer buffer = consumers.getBuffer(layer);
		int apexIndex = findApexIndex(points);
		int endIndex = fullArc ? points.size() - 1 : apexIndex;
		double originY = points.get(0).y;
		double endY = points.get(points.size() - 1).y;
		double apexY = points.get(apexIndex).y;
		boolean smoothLowApexCliff = fullArc
				&& (apexY - originY) < ENDPOINT_FADE_END_HEIGHT
				&& (apexY - endY) > ENDPOINT_FADE_END_HEIGHT;
		double totalAscentDist = 0.0D;
		if (!fullArc) {
			for (int i = 0; i < apexIndex; i++) {
				totalAscentDist += points.get(i).distanceTo(points.get(i + 1));
			}
			totalAscentDist = Math.max(1.0E-3D, totalAscentDist);
		}
		float scroll = -(float) ((System.nanoTime() % 1_000_000_000L) / 1.0E9D);
		float distanceAccum = 0.0F;
		for (int i = 0; i < endIndex; i++) {
			Vec3 a = points.get(i);
			Vec3 b = points.get(i + 1);
			Vec3 seg = b.subtract(a);
			double segLen = seg.length();
			if (segLen < 1.0E-4D) {
				continue;
			}
			Vec3 mid = a.add(b).scale(0.5D);
			Vec3 toCam = camPos.subtract(mid);
			Vec3 side = seg.cross(toCam);
			if (side.lengthSqr() < 1.0E-6D) {
				side = new Vec3(1.0D, 0.0D, 0.0D);
			} else {
				side = side.normalize().scale(RIBBON_HALF_WIDTH);
			}
			float dist0 = distanceAccum;
			float v0 = dist0 * 0.5F + scroll;
			distanceAccum += (float) segLen;
			float dist1 = distanceAccum;
			float v1 = dist1 * 0.5F + scroll;

			float prog0 = fullArc ? 0.0F : (float) (dist0 / totalAscentDist);
			float prog1 = fullArc ? 0.0F : (float) (dist1 / totalAscentDist);
			float f0 = vertexEndpointAlpha(i, points, apexIndex, originY, endY,
					fullArc, smoothLowApexCliff, prog0);
			float f1 = vertexEndpointAlpha(i + 1, points, apexIndex, originY, endY,
					fullArc, smoothLowApexCliff, prog1);
			f0 *= shellProximityFade(a, flyingShells);
			f1 *= shellProximityFade(b, flyingShells);
			int alpha0 = Math.round(220.0F * f0);
			int alpha1 = Math.round(220.0F * f1);
			if (alpha0 <= 1 && alpha1 <= 1) {
				continue;
			}

			Vec3 aL = a.subtract(side).subtract(camPos);
			Vec3 aR = a.add(side).subtract(camPos);
			Vec3 bR = b.add(side).subtract(camPos);
			Vec3 bL = b.subtract(side).subtract(camPos);

			emitGradientQuad(matrix, buffer, aL, aR, bR, bL,
					0.0F, v0, TRAJECTORY_U_MAX, v1, alpha0, alpha1);
			emitGradientQuad(matrix, buffer, bL, bR, aR, aL,
					0.0F, v1, TRAJECTORY_U_MAX, v0, alpha1, alpha0);
		}
	}

	private static void drawTargetRing(Matrix4f matrix,
									   MultiBufferSource consumers,
									   Vec3 hitPos, Vec3 normal,
									   Vec3 camPos, long worldTime) {
		RenderType layer = RenderType.entityTranslucent(TARGET_TEXTURE);
		VertexConsumer buffer = consumers.getBuffer(layer);
		int frame = (int) ((worldTime / TARGET_FRAME_TICKS) % TARGET_FRAME_COUNT);
		float v0 = frame / (float) TARGET_FRAME_COUNT;
		float v1 = (frame + 1) / (float) TARGET_FRAME_COUNT;

		Vec3 n = normal.lengthSqr() < 1.0E-4D
				? new Vec3(0.0D, 1.0D, 0.0D) : normal.normalize();
		Vec3 ref = Math.abs(n.y) > 0.9D
				? new Vec3(1.0D, 0.0D, 0.0D) : new Vec3(0.0D, 1.0D, 0.0D);
		Vec3 tangentA = n.cross(ref).normalize().scale(TARGET_HALF_SIZE);
		Vec3 tangentB = n.cross(tangentA).normalize().scale(TARGET_HALF_SIZE);
		Vec3 center = hitPos.add(n.scale(0.05D)).subtract(camPos);

		Vec3 p0 = center.subtract(tangentA).subtract(tangentB);
		Vec3 p1 = center.add(tangentA).subtract(tangentB);
		Vec3 p2 = center.add(tangentA).add(tangentB);
		Vec3 p3 = center.subtract(tangentA).add(tangentB);
		emitQuad(matrix, buffer, p0, p1, p2, p3, 0.0F, v0, 1.0F, v1, 240);
		emitQuad(matrix, buffer, p3, p2, p1, p0, 0.0F, v1, 1.0F, v0, 240);
	}

	private static void drawLandingArrow(Matrix4f matrix,
										 MultiBufferSource consumers,
										 Vec3 hitPos,
										 WorldRenderContext.CameraView camera,
										 Vec3 camPos, long worldTime,
										 float tickDelta) {
		RenderType layer = RenderType.entityTranslucent(ARROW_TEXTURE);
		VertexConsumer buffer = consumers.getBuffer(layer);
		float bob = Mth.sin((worldTime + tickDelta) * 0.25F) * 0.18F;
		Vec3 center = hitPos.add(0.0D, 1.15D + bob, 0.0D).subtract(camPos);
		Vector3f right = camera.getRotation().transform(new Vector3f(0.45F, 0.0F, 0.0F));
		Vector3f up = new Vec3(0.0D, 0.45D, 0.0D).toVector3f();
		Vec3 p0 = center.add(-right.x - up.x, -right.y - up.y, -right.z - up.z);
		Vec3 p1 = center.add(right.x - up.x, right.y - up.y, right.z - up.z);
		Vec3 p2 = center.add(right.x + up.x, right.y + up.y, right.z + up.z);
		Vec3 p3 = center.add(-right.x + up.x, -right.y + up.y, -right.z + up.z);
		emitQuad(matrix, buffer, p0, p1, p2, p3, 0.0F, 1.0F, 1.0F, 0.0F, 240);
		emitQuad(matrix, buffer, p3, p2, p1, p0, 0.0F, 0.0F, 1.0F, 1.0F, 240);
	}

	private static void emitQuad(Matrix4f matrix, VertexConsumer buffer,
								 Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
								 float u0, float v0, float u1, float v1,
								 int alpha) {
		emitGradientQuad(matrix, buffer, p0, p1, p2, p3,
				u0, v0, u1, v1, alpha, alpha);
	}

	private static void emitGradientQuad(Matrix4f matrix, VertexConsumer buffer,
										 Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3,
										 float u0, float v0, float u1, float v1,
										 int alphaStart, int alphaEnd) {
		putVertex(matrix, buffer, p0, u0, v0, alphaStart);
		putVertex(matrix, buffer, p1, u1, v0, alphaStart);
		putVertex(matrix, buffer, p2, u1, v1, alphaEnd);
		putVertex(matrix, buffer, p3, u0, v1, alphaEnd);
	}

	private static void putVertex(Matrix4f matrix, VertexConsumer buffer,
								  Vec3 p, float u, float v, int alpha) {
		buffer.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
				.color(255, 255, 255, alpha)
				.uv(u, v)
				.overlayCoords(OverlayTexture.NO_OVERLAY)
				.uv2(LightTexture.FULL_BRIGHT)
				.normal(0.0F, 1.0F, 0.0F)
				.endVertex();
	}
}
