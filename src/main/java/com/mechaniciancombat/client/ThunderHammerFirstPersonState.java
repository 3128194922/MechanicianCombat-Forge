package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** 雷锤第一人称动画解析；只读服务端状态，不改玩法。 */
public final class ThunderHammerFirstPersonState {
	public record Snapshot(String animation, long revision, double speed) {
	}

	private static volatile Snapshot snapshot = new Snapshot("idle", 0L, 1.0D);
	private static volatile double animationTick;

	public static Snapshot resolve(LocalPlayer player) {
		int id = player.getId();
		GunClientState.Entry gun = GunClientState.get(id);
		SoulAnchorSkillClientState.Entry anchor = SoulAnchorSkillClientState.get(id);
		if (anchor != null && anchor.swordSkill()) {
			String name = SoulAnchorSkillClientState.animationName(id);
			if (name != null) {
				return new Snapshot(name, anchor.revision(), 1.0D);
			}
		}
		long revision = gun == null ? 0L : gun.shotSeq;
		String name;
		if (gun != null && gun.state == TkGun.State.MELEE) {
			int step = Math.max(1, Math.min(4, gun.shotIndex));
			if (gun.thunderHammerExReturning) {
				name = gun.thunderHammerExStage <= 2
						? "GH_ATK_1_back-idle" : "GS_ATK_EX_stage4_back-idle";
			} else if (gun.thunderHammerExHolding) {
				name = TkGun.thunderHammerExEntryAnimation(step);
			} else if (gun.thunderHammerExAttack) {
				name = TkGun.thunderHammerExAttackAnimation(gun.thunderHammerExStage);
			} else {
				name = gun.meleeReturning
						? "GH_ATK_" + step + "_back-idle" : "GH_ATK_" + step;
			}
		} else if (gun != null && gun.state == TkGun.State.SKILL_JUMP) {
			name = player.getDeltaMovement().y > 0.01D ? "jump" : "fall";
		} else if (gun != null && gun.state == TkGun.State.IDLE
				&& TkGunClient.ticks() < gun.kineticSwordLandingIdleUntil) {
			name = "fall_back-idle";
		} else if (!player.onGround()) {
			boolean running = player.isSprinting() || TkGunClient.hasMovementInput(id);
			name = player.getDeltaMovement().y > 0.01D
					? (running ? "GS_run_jump" : "jump")
					: (running ? "GS_run_fall" : "fall");
		} else {
			String walk = TkGunClient.walkAnimation(id);
			boolean moving = TkGunClient.isMoving(id) || TkGunClient.hasMovementInput(id);
			boolean sprintInput = player.isSprinting();
			Minecraft client = Minecraft.getInstance();
			if (player == client.player) {
				sprintInput = sprintInput || client.options.keySprint.isDown();
			}
			boolean running = moving && (sprintInput || "run".equals(walk)
					|| player.getDeltaMovement().horizontalDistance() >= 0.25D);
			if (running) {
				name = "GS_run";
			} else if (walk != null && walk.startsWith("walk_")) {
				name = "GS_" + walk;
			} else {
				name = "idle";
			}
		}
		double speed = name.startsWith("GS_walk_") || "GS_run".equals(name)
				? TkGunClient.walkAnimationSpeed(id) : 1.0D;
		return new Snapshot(name, revision, speed);
	}

	public static void update(Snapshot value) {
		snapshot = value == null ? new Snapshot("idle", 0L, 1.0D) : value;
	}

	public static String animationName() {
		return snapshot.animation();
	}

	public static long revision() {
		return snapshot.revision();
	}

	public static double animationSpeed() {
		return snapshot.speed();
	}

	public static void animationTick(double value) {
		animationTick = Math.max(0.0D, value);
	}

	public static double animationTick() {
		return animationTick;
	}

	private ThunderHammerFirstPersonState() {
	}
}
