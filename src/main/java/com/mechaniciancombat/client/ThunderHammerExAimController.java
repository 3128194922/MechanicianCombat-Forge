package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;

/**
 * Limits yaw speed during every melee attack action. The camera remains
 * decoupled while the body and authored hit volumes follow at 6 degrees/tick.
 */
public final class ThunderHammerExAimController {
	private enum Phase {
		NONE,
		TURNING,
		FROZEN
	}

	private static boolean tracked;
	private static float previousYaw;
	private static float currentYaw;
	private static int inputTick = Integer.MIN_VALUE;
	private static float inputAnchorYaw;

	public static void tick(Minecraft client) {
		if (client.player == null) {
			reset();
			return;
		}
		GunClientState.Entry entry =
				GunClientState.get(client.player.getId());
		Phase phase = phase(client.player, entry);
		if (phase == Phase.NONE) {
			reset();
			return;
		}
		boolean justStarted = !tracked;
		if (justStarted) {
			currentYaw = phase == Phase.FROZEN
					? client.player.yRotO : client.player.getYRot();
			previousYaw = currentYaw;
			tracked = true;
		} else {
			previousYaw = currentYaw;
		}
		if (phase == Phase.TURNING && !justStarted) {
			float desiredYaw = cameraYaw(client);
			currentYaw = TkGun.turnTowardsYaw(currentYaw, desiredYaw,
					turnSpeed(entry));
		}
		client.player.yRotO = previousYaw;
		client.player.yBodyRotO = previousYaw;
		client.player.yHeadRotO = previousYaw;
		client.player.setYRot(currentYaw);
		client.player.setYBodyRot(currentYaw);
		client.player.setYHeadRot(currentYaw);
	}

	/**
	 * Mouse look on the local player can change yaw immediately, while the
	 * melee controller only ran once at the end of a tick. Clamp the result of
	 * every look change so a single tick can never consume more than the shared
	 * 6-degree budget.
	 */
	public static void clampAfterLookChange(LocalPlayer player) {
		GunClientState.Entry entry = GunClientState.get(player.getId());
		Phase phase = phase(player, entry);
		if (phase == Phase.NONE) {
			return;
		}
		if (phase == Phase.FROZEN) {
			if (!tracked) {
				currentYaw = player.yRotO;
				previousYaw = currentYaw;
				tracked = true;
			}
			player.setYRot(currentYaw);
			player.setYBodyRot(currentYaw);
			player.setYHeadRot(currentYaw);
			return;
		}
		if (inputTick != player.tickCount) {
			inputTick = player.tickCount;
			inputAnchorYaw = tracked ? currentYaw : player.yRotO;
		}
		float limited = TkGun.turnTowardsYaw(inputAnchorYaw,
				player.getYRot(), turnSpeed(entry));
		player.setYRot(limited);
		player.setYBodyRot(limited);
		player.setYHeadRot(limited);
	}

	/** Interpolated heading for F3+B debug volumes. */
	public static float renderYaw(Player player, float tickDelta) {
		if (!tracked) {
			return Mth.rotLerp(tickDelta, player.yRotO, player.getYRot());
		}
		float delta = Mth.wrapDegrees(currentYaw - previousYaw);
		return Mth.wrapDegrees(previousYaw + delta * tickDelta);
	}

	public static void reset() {
		tracked = false;
		previousYaw = 0.0F;
		currentYaw = 0.0F;
		inputTick = Integer.MIN_VALUE;
		inputAnchorYaw = 0.0F;
	}

	private static Phase phase(Player player, GunClientState.Entry entry) {
		if (entry == null) {
			return Phase.NONE;
		}
		if (entry.thunderHammerExHolding
				&& !entry.thunderHammerExAttack
				&& !entry.thunderHammerExReturning) {
			return Phase.TURNING;
		}
		if (entry.thunderHammerExAttack
				&& !entry.thunderHammerExReturning) {
			return Phase.FROZEN;
		}
		if (entry.state.isMortar() && entry.state != TkGun.State.MORTAR_OVER) {
			return Phase.TURNING;
		}
		if (entry.state == TkGun.State.MELEE
				&& !entry.meleeReturning
				&& !entry.thunderHammerExReturning) {
			return Phase.TURNING;
		}
		if (entry.state == TkGun.State.FALL_ATTACK
				&& player != null
				&& TkGun.isBasicCombatWeapon(player)) {
			return Phase.TURNING;
		}
		return Phase.NONE;
	}

	private static float turnSpeed(GunClientState.Entry entry) {
		if (entry != null && entry.state.isMortar()) {
			return TkGun.MORTAR_TURN_DEG_PER_TICK;
		}
		if (entry != null && entry.state == TkGun.State.FALL_ATTACK) {
			return TkGun.FALL_ATTACK_UNBOOSTED_TURN_DEG_PER_TICK;
		}
		return TkGun.MELEE_ATTACK_TURN_DEG_PER_TICK;
	}

	private static float cameraYaw(Minecraft client) {
		Float shoulder = ShoulderSurfBridge.shoulderCameraYaw();
		return shoulder != null ? shoulder
				: client.gameRenderer.getMainCamera().getYRot();
	}

	private ThunderHammerExAimController() {
	}
}
