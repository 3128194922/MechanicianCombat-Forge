package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/**
 * Aligns the body with the movement key during decoupled sprint/dash movement.
 *
 * <p>The camera keeps its own yaw. W/A/S/D are converted into a camera-relative
 * world direction, the body continuously steers toward that direction, and the
 * input is then expressed as forward movement.
 */
public final class SprintDirectionCorrection {
	private static final float INPUT_EPSILON = 0.05F;
	/** Normal sprint steering: four times the original dash steering rate. */
	private static final float NORMAL_SPRINT_STEER_DEGREES_PER_TICK = 16.0F;
	/** Post-roll acceleration steering: twice the original dash steering rate. */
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

		LocalPlayer player = client.player;
		int id = player.getId();
		if (GunClientState.slideMovementLocked(id)) {
			return false;
		}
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
		boolean rolling = GunClientState.rolling(id);
		if (!rolling) {
			float currentYaw = player.getYRot();
			float delta = Mth.wrapDegrees(targetYaw - currentYaw);
			float steerRate = GunClientState.dashing(id)
					? DASH_STEER_DEGREES_PER_TICK
					: NORMAL_SPRINT_STEER_DEGREES_PER_TICK;
			float step = Mth.clamp(delta,
					-steerRate, steerRate);
			float steeredYaw = Mth.wrapDegrees(currentYaw + step);
			player.setYRot(steeredYaw);
			player.setYBodyRot(steeredYaw);
		}
		player.setYHeadRot(cameraYaw);

		// Re-express the pressed direction as forward movement in the new body
		// frame. Vanilla normalises diagonal input later, so one unit is enough.
		input.forwardImpulse = 1.0F;
		input.leftImpulse = 0.0F;
		return true;
	}

	/**
	 * Turns the body toward the physical roll direction on the key-press frame.
	 * The camera remains untouched.
	 */
	public static void alignForRoll(Minecraft client, float directionX, float directionZ) {
		if (client == null || client.player == null || client.level == null
				|| !GunCamera.active(client)) {
			return;
		}
		float cameraYaw = movementCameraYaw(client);
		double horizontalSq = directionX * directionX + directionZ * directionZ;
		float targetYaw = horizontalSq < 1.0E-6D
				? cameraYaw
				: Mth.wrapDegrees(
						(float) Math.toDegrees(Math.atan2(-directionX, directionZ)));
		LocalPlayer player = client.player;
		player.setYRot(targetYaw);
		player.setYBodyRot(targetYaw);
		player.setYHeadRot(cameraYaw);
		player.yRotO = targetYaw;
	}

	public static float movementCameraYaw(Minecraft client) {
		if (FallbackShoulderCamera.isFallbackActive(client)) {
			return FallbackShoulderCamera.cameraYaw();
		}
		Float shoulderYaw = ShoulderSurfBridge.shoulderCameraYaw();
		if (shoulderYaw != null) {
			return Mth.wrapDegrees(shoulderYaw);
		}
		return Mth.wrapDegrees(client.gameRenderer.getMainCamera().getYRot());
	}

	private SprintDirectionCorrection() {
	}
}
