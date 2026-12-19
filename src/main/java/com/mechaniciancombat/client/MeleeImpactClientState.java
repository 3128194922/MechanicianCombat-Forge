package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.net.CameraShakePayload;
import com.mechaniciancombat.net.MeleeImpactPayload;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import com.mojang.math.Axis;

/** Client feedback for melee impacts: slash effects, camera shake, and heavy-slam hitstop. */
public final class MeleeImpactClientState {
	private static ShakeState cameraShake;
	private static int thunderHammerHitstopTicks;
	private static int lastHammerChargeStage;

	private MeleeImpactClientState() {
	}

	public static void apply(MeleeImpactPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return;
		}
		Entity attacker = client.level.getEntity(payload.attackerId());
		for (int index = 0; index < payload.targetIds().length; index++) {
			Entity target = client.level.getEntity(
					payload.targetIds()[index]);
			int effectId = index < payload.effectIds().length
					? payload.effectIds()[index] : 0;
			boolean killSpark = effectId == com.mechaniciancombat.TkGunParticles.KILL_SPARK_EFFECT_ID;
			if (target == null || (!target.isAlive() && !killSpark)) {
				continue;
			}
			if (effectId >= 0) {
				SlashHitClientState.spawn(attacker, target, effectId);
			}
		}
		if (payload.cameraShake() && client.player != null
				&& client.player.getId() == payload.attackerId()
				&& payload.ticks() > 0) {
			startCameraShake(payload.ticks(), payload.critical());
		}
	}

	public static void apply(CameraShakePayload payload) {
		if (payload.ticks() > 0) {
			startCameraShake(payload.ticks(), payload.critical(),
					payload.intensityScale(), payload.verticalSlam());
		}
		if (payload.hitstopTicks() > 0) {
			thunderHammerHitstopTicks = Math.max(
					thunderHammerHitstopTicks, payload.hitstopTicks());
		}
	}

	public static boolean thunderHammerHitstopActive() {
		return thunderHammerHitstopTicks > 0;
	}

	private static void startCameraShake(int ticks, boolean critical) {
		startCameraShake(ticks, critical, 1.0F, false);
	}

	private static void startCameraShake(int ticks, boolean critical,
			float intensityScale, boolean verticalSlam) {
		float intensity = ticks <= 1 ? 0.3F : ticks <= 3 ? 0.6F : 1.0F;
		if (critical) {
			intensity *= 1.2F;
		}
		intensity *= Math.max(0.0F, intensityScale);
		cameraShake = new ShakeState(ticks + 1, ticks + 1, intensity, verticalSlam);
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || client.player == null) {
			clear();
			return;
		}
		SlashHitClientState.tick();
		if (cameraShake != null && --cameraShake.remainingTicks <= 0) {
			cameraShake = null;
		}
		if (thunderHammerHitstopTicks > 0) {
			thunderHammerHitstopTicks--;
		}
		GunClientState.Entry entry = GunClientState.get(client.player.getId());
		if (entry != null && entry.state == TkGun.State.MELEE
				&& entry.thunderHammerExHolding
				&& TkGun.isThunderHammer(client.player)) {
			int stage = TkGun.thunderHammerExStage(entry.elapsed);
			if (lastHammerChargeStage > 0 && stage > lastHammerChargeStage
					&& cameraShake == null) {
				int joltTicks = stage >= 4 ? 3 : 2;
				float joltScale = switch (stage) {
					case 2 -> 0.22F;
					case 3 -> 0.36F;
					default -> 0.52F;
				};
				startCameraShake(joltTicks, false, joltScale, false);
			}
			lastHammerChargeStage = stage;
		} else {
			lastHammerChargeStage = 0;
		}
	}

	public static void applyCameraShake(PoseStack matrices, float tickDelta) {
		if (cameraShake != null && cameraShake.remainingTicks > 0
				&& cameraShake.totalTicks > 0) {
			float progress = Math.max(0.0F,
					(cameraShake.remainingTicks - tickDelta)
							/ cameraShake.totalTicks);
			float magnitude = cameraShake.intensity * progress;
			float elapsed = cameraShake.totalTicks
					- cameraShake.remainingTicks + tickDelta;
			if (cameraShake.verticalSlam) {
				// Vertical heavy-slam impulse: sharp downward pitch jolt + damped rebound.
				float punchPhase = Math.min(1.0F, elapsed / 2.2F);
				float slamDown = (float) Math.sin(punchPhase * Math.PI)
						* cameraShake.intensity * 2.4F;
				float tremorX = (float) (Math.sin(elapsed * 11.0F) * magnitude * 0.95F);
				float shakeZ = (float) (Math.sin(elapsed * 8.0F) * magnitude * 0.38F);
				matrices.mulPose(Axis.XP.rotationDegrees(slamDown + tremorX));
				matrices.mulPose(Axis.ZP.rotationDegrees(shakeZ));
			} else {
				float shakeX = (float) (Math.sin(elapsed * 7.0F)
						* magnitude * 0.5F);
				float shakeZ = (float) (Math.sin(elapsed * 9.0F) * magnitude);
				matrices.mulPose(Axis.XP.rotationDegrees(shakeX));
				matrices.mulPose(Axis.ZP.rotationDegrees(shakeZ));
			}
		}
		applyThunderHammerChargeTremor(matrices, tickDelta);
	}

	private static void applyThunderHammerChargeTremor(
			PoseStack matrices, float tickDelta) {
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null) {
			return;
		}
		GunClientState.Entry entry = GunClientState.get(client.player.getId());
		if (entry == null || entry.state != TkGun.State.MELEE
				|| !entry.thunderHammerExHolding
				|| !TkGun.isThunderHammer(client.player)) {
			return;
		}
		int stage = TkGun.thunderHammerExStage(entry.elapsed);
		float chargeTicks = entry.elapsed + tickDelta;
		float amp = switch (stage) {
			case 1 -> 0.05F;
			case 2 -> 0.12F;
			case 3 -> 0.22F;
			default -> 0.35F;
		};
		float freq = 13.0F + stage * 3.5F;
		float tremorX = (float) Math.sin(chargeTicks * freq) * amp;
		float tremorZ = (float) Math.cos(chargeTicks * (freq * 1.27F)) * amp * 0.7F;
		matrices.mulPose(Axis.XP.rotationDegrees(tremorX));
		matrices.mulPose(Axis.ZP.rotationDegrees(tremorZ));
	}

	public static void clear() {
		SlashHitClientState.clear();
		cameraShake = null;
		thunderHammerHitstopTicks = 0;
		lastHammerChargeStage = 0;
	}

	private static final class ShakeState {
		private int remainingTicks;
		private final int totalTicks;
		private final float intensity;
		private final boolean verticalSlam;

		private ShakeState(int remainingTicks, int totalTicks,
				float intensity, boolean verticalSlam) {
			this.remainingTicks = remainingTicks;
			this.totalTicks = totalTicks;
			this.intensity = intensity;
			this.verticalSlam = verticalSlam;
		}
	}
}
