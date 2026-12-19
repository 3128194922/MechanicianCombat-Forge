package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/**
 * Built-in shoulder camera used only when ShoulderSurfing is absent.
 *
 * <p>The camera owns a separate yaw/pitch pair. Mouse deltas update those
 * angles instead of the player's rotation, while {@link GunCamera} decides
 * when the body should follow the camera or track the crosshair.
 */
public final class FallbackShoulderCamera {
	private static final boolean SHOULDER_SURFING_INSTALLED =
			ModList.get().isLoaded("shouldersurfing");
	private static final double DEFAULT_DISTANCE = 4.6D;
	private static final double DEFAULT_SIDE = 1.505D;
	private static final double DEFAULT_HEIGHT = 0.33D;
	private static final double AIM_DISTANCE = 3.75D;
	private static final double AIM_SIDE = 1.345D;
	private static final double AIM_HEIGHT = 0.27D;
	private static final double ACTION_DISTANCE = 4.95D;
	private static final double ACTION_SIDE = 1.405D;
	private static final double ACTION_HEIGHT = 0.47D;
	private static final double TRANSITION_SECONDS = 0.10D;
	private static final double COLLISION_MARGIN = 0.15D;

	private static boolean active;
	private static boolean initialized;
	private static boolean stationMode;
	private static float cameraYaw;
	private static float cameraPitch;
	private static double distance = DEFAULT_DISTANCE;
	private static double side = DEFAULT_SIDE;
	private static double height = DEFAULT_HEIGHT;

	public record Pose(Vec3 position, float yaw, float pitch) {
	}

	public static boolean isFallbackActive(Minecraft client) {
		return active && isEligible(client);
	}

	public static boolean usesFallback(Minecraft client) {
		return isCameraEligible(client);
	}

	private static boolean isCameraEligible(Minecraft client) {
		return stationMode && isStationEligible(client)
				|| !SHOULDER_SURFING_INSTALLED && isEligible(client);
	}

	private static boolean isStationEligible(Minecraft client) {
		return client != null
				&& client.player != null
				&& !client.player.isSpectator()
				&& ArmorDressingClientState.holdsCameraSession(
						client.player.getId())
				&& client.options.getCameraType()
						== CameraType.THIRD_PERSON_BACK;
	}

	private static boolean isEligible(Minecraft client) {
		return client != null
				&& client.player != null
				&& !client.player.isSpectator()
				&& !stationMode
				&& !ArmorDressingClientState.locksInput(
						client.player.getId())
				&& TkGun.holdingGun(client.player)
				&& client.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
	}

	public static void enterStation(Minecraft client) {
		if (client == null || client.player == null
				|| client.gameRenderer == null || stationMode) {
			return;
		}
		stationMode = true;
		active = true;
		initialized = true;
		cameraYaw = client.gameRenderer.getMainCamera().getYRot();
		cameraPitch = client.gameRenderer.getMainCamera().getXRot();
		distance = DEFAULT_DISTANCE;
		side = DEFAULT_SIDE;
		height = DEFAULT_HEIGHT;
	}

	public static void tickStation(Minecraft client) {
		if (stationMode) {
			tick(client);
		}
	}

	public static void leaveStation(Minecraft client) {
		if (!stationMode) {
			return;
		}
		stationMode = false;
		leave(client);
	}

	public static void tick(Minecraft client) {
		if (stationMode && !isStationEligible(client)) {
			leave(client);
			return;
		}
		if (!usesFallback(client)) {
			if (active) {
				leave(client);
			}
			return;
		}
		if (!initialized) {
			cameraYaw = client.player.getYRot();
			cameraPitch = client.player.getXRot();
			distance = DEFAULT_DISTANCE;
			side = DEFAULT_SIDE;
			height = DEFAULT_HEIGHT;
			initialized = true;
		}
		active = true;

		double targetDistance = DEFAULT_DISTANCE;
		double targetSide = DEFAULT_SIDE;
		double targetHeight = DEFAULT_HEIGHT;
		if (!stationMode) {
			boolean aiming = GunCamera.aiming(client);
			boolean focusing = GunClientState.focusish(
					client.player.getId());
			GunClientState.Entry state =
					GunClientState.get(client.player.getId());
			boolean action = state != null && state.state.isDodgeMotion();
			if (action) {
				targetDistance = ACTION_DISTANCE;
				targetSide = ACTION_SIDE;
				targetHeight = ACTION_HEIGHT;
			} else if (aiming || focusing) {
				targetDistance = AIM_DISTANCE;
				targetSide = AIM_SIDE;
				targetHeight = AIM_HEIGHT;
			}
		}

		double frameDelta = Math.min(0.25D,
				Math.max(0.0D, client.getDeltaFrameTime() / 20.0D));
		double blend = 1.0D - Math.exp(-frameDelta / TRANSITION_SECONDS);
		distance += (targetDistance - distance) * blend;
		side += (targetSide - side) * blend;
		height += (targetHeight - height) * blend;
	}

	/** Applies mouse deltas to the fallback camera and prevents vanilla body rotation. */
	public static boolean turn(LocalPlayer player, double deltaX, double deltaY) {
		Minecraft client = Minecraft.getInstance();
		if (!active || !initialized || client.player != player
				|| !isCameraEligible(client)) {
			return false;
		}
		cameraYaw = Mth.wrapDegrees(
				cameraYaw + (float) deltaX * 0.15F);
		cameraPitch = Mth.clamp(
				cameraPitch + (float) deltaY * 0.15F, -90.0F, 90.0F);
		if (stationMode) {
			return true;
		}
		player.setYHeadRot(cameraYaw);
		player.setXRot(cameraPitch);
		if (ShoulderCouplingState.shouldCoupleCamera(client)) {
			player.setYRot(cameraYaw);
			player.setYBodyRot(cameraYaw);
		}
		return true;
	}

	public static Pose computePose(BlockGetter view, Entity focusedEntity,
			float tickDelta) {
		if (!active || !initialized || !(focusedEntity instanceof LocalPlayer player)) {
			return null;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player != player || !isCameraEligible(client)) {
			return null;
		}

		Vec3 look = Vec3.directionFromRotation(cameraPitch, cameraYaw);
		double yawRadians = Math.toRadians(cameraYaw);
		Vec3 right = new Vec3(-Math.cos(yawRadians), 0.0D, -Math.sin(yawRadians));
		Vec3 interpolated = player.getPosition(tickDelta);
		Vec3 eye = interpolated.add(0.0D, player.getEyeHeight(), 0.0D);
		Vec3 desired = eye
				.subtract(look.scale(distance))
				.add(right.scale(side))
				.add(0.0D, height, 0.0D);

		Vec3 delta = desired.subtract(eye);
		double desiredDistance = delta.length();
		if (desiredDistance > 1.0E-5D) {
			BlockHitResult hit = view.clip(new ClipContext(
					eye, desired, ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, player));
			if (hit.getType() != HitResult.Type.MISS) {
				double safeDistance = Math.max(0.0D,
						eye.distanceTo(hit.getLocation()) - COLLISION_MARGIN);
				desired = eye.add(delta.normalize().scale(safeDistance));
			}
		}

		return new Pose(desired, cameraYaw, cameraPitch);
	}

	public static void leave(Minecraft client) {
		if (active && initialized && client.player != null
				&& !ArmorDressingClientState.holdsCameraSession(
						client.player.getId())) {
			client.player.setYRot(cameraYaw);
			client.player.setXRot(cameraPitch);
			client.player.setYHeadRot(cameraYaw);
			client.player.setYBodyRot(cameraYaw);
			client.player.yRotO = cameraYaw;
			client.player.xRotO = cameraPitch;
		}
		active = false;
		initialized = false;
		stationMode = false;
	}

	public static float cameraYaw() {
		return cameraYaw;
	}

	public static float cameraPitch() {
		return cameraPitch;
	}

	private FallbackShoulderCamera() {
	}
}
