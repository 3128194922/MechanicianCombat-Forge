package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.net.GunRollPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.util.Mth;

/**
 * Upstream r1421 camera-relative steering: body yaw steers toward the WASD
 * direction at a bounded rate while the camera keeps its own yaw.
 */
public final class SprintDirectionCorrection {
	private static final float INPUT_EPSILON = 0.05F;
	private static final float NORMAL_SPRINT_STEER_DEGREES_PER_TICK = 16.0F;
	private static final float DASH_STEER_DEGREES_PER_TICK = 8.0F;

	public static boolean correct(Minecraft client, KeyboardInput input) {
		if (client == null || client.player == null || client.level == null
				|| client.screen != null
				|| !GunCamera.active(client)
				|| WarBannerSkillClientState.isActive(client.player.getId())
				|| !ShoulderCouplingState.usesCameraRelativeSteering(client)
				|| GunCamera.aiming(client)
				|| !TkGun.holdingGun(client.player)) {
			return false;
		}
		int id = client.player.getId();
		if (GunClientState.focusish(id)) {
			return false;
		}
		GunClientState.Entry state = GunClientState.get(id);
		if (state != null && switch (state.state) {
			case MELEE, SLIDE, SLIDE_READY, OVERHEAT, OVER, INSPECT,
					SKILL_JUMP, FALL_ATTACK, FALL_ATTACK_RECOVERY -> true;
			default -> false;
		}) {
			return false;
		}
		float forward = input.forwardImpulse;
		float sideways = input.leftImpulse;
		if (Math.abs(forward) < INPUT_EPSILON && Math.abs(sideways) < INPUT_EPSILON) {
			return false;
		}
		float cameraYaw = movementCameraYaw(client);
		float targetYaw = Mth.wrapDegrees(
				(float) (cameraYaw - Math.toDegrees(Math.atan2(sideways, forward))));
		if (!GunClientState.rolling(id)) {
			float currentYaw = client.player.getYRot();
			float delta = Mth.wrapDegrees(targetYaw - currentYaw);
			float steerRate = GunClientState.dashing(id)
					? DASH_STEER_DEGREES_PER_TICK
					: NORMAL_SPRINT_STEER_DEGREES_PER_TICK;
			float steeredYaw = Mth.wrapDegrees(currentYaw
					+ Mth.clamp(delta, -steerRate, steerRate));
			client.player.setYRot(steeredYaw);
			client.player.setYBodyRot(steeredYaw);
		}
		client.player.setYHeadRot(cameraYaw);
		input.forwardImpulse = 1.0F;
		input.leftImpulse = 0.0F;
		return true;
	}

	public static void alignForRoll(Minecraft client, float directionX, float directionZ) {
		if (client == null || client.player == null || client.level == null
				|| !GunCamera.active(client)) {
			return;
		}
		float cameraYaw = movementCameraYaw(client);
		double horizontalSq = directionX * directionX + directionZ * directionZ;
		float targetYaw = horizontalSq < 1.0E-6D ? cameraYaw
				: Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-directionX, directionZ)));
		client.player.setYRot(targetYaw);
		client.player.setYBodyRot(targetYaw);
		client.player.setYHeadRot(cameraYaw);
		client.player.yRotO = targetYaw;
	}

	public static void alignForRoll(Minecraft client, GunRollPayload payload) {
		double yaw = Math.toRadians(payload.yaw());
		double forwardX = -Math.sin(yaw);
		double forwardZ = Math.cos(yaw);
		double leftX = Math.cos(yaw);
		double leftZ = Math.sin(yaw);
		float dx = (float) (forwardX * payload.forward() + leftX * payload.left());
		float dz = (float) (forwardZ * payload.forward() + leftZ * payload.left());
		alignForRoll(client, dx, dz);
	}

	public static void prepareCombatRoll(Minecraft client) {
	}

	public static float movementCameraYaw(Minecraft client) {
		if (FallbackShoulderCamera.isFallbackActive(client)) {
			return FallbackShoulderCamera.cameraYaw();
		}
		return Mth.wrapDegrees(client.gameRenderer.getMainCamera().getYRot());
	}

	private SprintDirectionCorrection() {
	}
}
