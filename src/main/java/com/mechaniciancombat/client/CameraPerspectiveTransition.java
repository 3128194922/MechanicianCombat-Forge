package com.mechaniciancombat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Smooths forced first/third-person changes around gun equip and unequip.
 *
 * <p>The vanilla perspective enum still changes immediately so entity and item
 * visibility stay authoritative. This controller only blends the resulting
 * camera pose from the last visible frame towards the new camera target.
 */
public final class CameraPerspectiveTransition {
	private static final double EQUIP_SECONDS = 0.28D;
	private static final double UNEQUIP_SECONDS = 0.24D;
	private static final double STATION_ACTIVATE_SECONDS = 0.32D;
	private static final double STATION_SETTLE_SECONDS = 0.2D;

	private static boolean active;
	private static long startedAtNanos;
	private static long durationNanos;
	private static Vec3 fromPosition = Vec3.ZERO;
	private static float fromYaw;
	private static float fromPitch;
	private static double fromFov;
	private static double progress;
	private static String activeReason;

	public record Pose(Vec3 position, float yaw, float pitch) {
	}

	public static void beginEquip(Minecraft client) {
		begin(client, EQUIP_SECONDS, "equip");
	}

	public static void beginUnequip(Minecraft client) {
		begin(client, UNEQUIP_SECONDS, "unequip");
	}

	public static void beginStationActivate(Minecraft client) {
		begin(client, STATION_ACTIVATE_SECONDS, "station-activate");
	}

	/**
	 * Softens the one-to-two tick passenger/collision correction when the
	 * dressing clip hands the already-seated player to the active station.
	 */
	public static void beginStationSettle(Minecraft client) {
		begin(client, STATION_SETTLE_SECONDS, "station-settle");
	}

	private static void begin(Minecraft client, double seconds,
			String reason) {
		if (client == null || client.gameRenderer == null) {
			return;
		}
		if (active && reason.equals(activeReason)) {
			return;
		}
		Camera camera = client.gameRenderer.getMainCamera();
		fromPosition = camera.getPosition();
		fromYaw = camera.getYRot();
		fromPitch = camera.getXRot();
		fromFov = GunCamera.renderedFovDegrees();
		startedAtNanos = System.nanoTime();
		durationNanos = Math.max(1L,
				Math.round(seconds * 1_000_000_000.0D));
		progress = 0.0D;
		active = true;
		activeReason = reason;
		com.mechaniciancombat.TkGun.LOGGER.info(
				"[mechaniciancombat] camera perspective transition {} started duration={}ms",
				reason, Math.round(seconds * 1000.0D));
	}

	/**
	 * Returns an interpolated pose, or {@code null} when the final target pose
	 * should be used unchanged.
	 */
	public static Pose apply(Vec3 targetPosition, float targetYaw,
			float targetPitch) {
		if (!active) {
			return null;
		}
		double raw = (System.nanoTime() - startedAtNanos)
				/ (double) durationNanos;
		if (!Double.isFinite(raw) || raw >= 1.0D) {
			active = false;
			progress = 1.0D;
			return null;
		}
		double t = Mth.clamp(raw, 0.0D, 1.0D);
		// Smoothstep removes the visible velocity pop at both endpoints while
		// retaining a compact 0.24-0.28 second travel time.
		progress = t * t * (3.0D - 2.0D * t);
		float yaw = fromYaw + Mth.wrapDegrees(targetYaw - fromYaw)
				* (float) progress;
		float pitch = fromPitch + (targetPitch - fromPitch)
				* (float) progress;
		Vec3 position = new Vec3(
				Mth.lerp(progress, fromPosition.x, targetPosition.x),
				Mth.lerp(progress, fromPosition.y, targetPosition.y),
				Mth.lerp(progress, fromPosition.z, targetPosition.z));
		return new Pose(position, Mth.wrapDegrees(yaw), pitch);
	}

	public static double blendFov(double targetFov) {
		if (!active) {
			return targetFov;
		}
		return fromFov + (targetFov - fromFov) * progress;
	}

	public static void reset() {
		active = false;
		activeReason = null;
		progress = 1.0D;
		durationNanos = 0L;
	}

	public static boolean active() {
		return active;
	}

	private CameraPerspectiveTransition() {
	}
}
