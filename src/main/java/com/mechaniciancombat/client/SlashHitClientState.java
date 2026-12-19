package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGunParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Client mirror for the foreground slash-hit and melee-kill-spark flipbooks.
 *
 * <p>Patterns {@code 0..2} are the five-frame {@code slash_hit_1..3} effects;
 * pattern {@code 3} ({@link #KILL_SPARK_PATTERN}) is the four-frame
 * {@code kill_spark} effect played at 20 FPS (50 ms/frame) when an entity is
 * killed by melee damage.</p>
 */
public final class SlashHitClientState {
	public static final int SLASH_PATTERN_COUNT = 3;
	public static final int KILL_SPARK_PATTERN = TkGunParticles.KILL_SPARK_EFFECT_ID;
	public static final int PATTERN_COUNT = 4;
	public static final int FRAME_COUNT = 5;
	public static final int KILL_SPARK_FRAME_COUNT = 4;
	public static final int LIFETIME_TICKS = FRAME_COUNT;

	public record Effect(int targetEntityId, int pattern, long startedAt,
						 double outwardX, double outwardZ,
						 double fallbackX, double fallbackY, double fallbackZ) {
		public int age(long now) {
			return Math.max(0, (int) (now - startedAt));
		}

		public boolean isKillSpark() {
			return pattern == KILL_SPARK_PATTERN;
		}

		public int maxFrames() {
			return frameCount(pattern);
		}

		public Vec3 fallbackPos() {
			return new Vec3(fallbackX, fallbackY, fallbackZ);
		}
	}

	private static final List<Effect> EFFECTS = new ArrayList<>();

	private SlashHitClientState() {
	}

	public static int frameCount(int pattern) {
		return pattern == KILL_SPARK_PATTERN ? KILL_SPARK_FRAME_COUNT : FRAME_COUNT;
	}

	public static void spawn(Entity attacker, Entity target, int pattern) {
		Minecraft client = Minecraft.getInstance();
		if (target == null || client.level == null) {
			return;
		}
		Vec3 center = target.getBoundingBox().getCenter();
		Vec3 outward = attacker == null ? Vec3.ZERO
				: attacker.getEyePosition().subtract(center);
		outward = new Vec3(outward.x, 0.0D, outward.z);
		if (outward.lengthSqr() < 1.0E-6D) {
			double yaw = Math.toRadians(target.getYRot());
			outward = new Vec3(Math.sin(yaw), 0.0D, -Math.cos(yaw));
		}
		outward = outward.normalize();
		double surfaceOffset = target.getBbWidth() * 0.5D + 0.2D;
		double fx = target.getX() + outward.x * surfaceOffset;
		double fy = target.getY() + target.getBbHeight() * 0.62D;
		double fz = target.getZ() + outward.z * surfaceOffset;
		int resolvedPattern = pattern == KILL_SPARK_PATTERN
				? KILL_SPARK_PATTERN
				: Math.floorMod(pattern, SLASH_PATTERN_COUNT);
		EFFECTS.add(new Effect(target.getId(), resolvedPattern,
				client.level.getGameTime(), outward.x, outward.z, fx, fy, fz));
	}

	public static Vec3 position(Effect effect, Entity target) {
		if (target == null) {
			return effect.fallbackPos();
		}
		double surfaceOffset = target.getBbWidth() * 0.5D + 0.2D;
		return new Vec3(
				target.getX() + effect.outwardX() * surfaceOffset,
				target.getY() + target.getBbHeight() * 0.62D,
				target.getZ() + effect.outwardZ() * surfaceOffset);
	}

	public static void tick() {
		Minecraft client = Minecraft.getInstance();
		if (EFFECTS.isEmpty()) {
			return;
		}
		if (client.level == null) {
			clear();
			return;
		}
		long now = client.level.getGameTime();
		EFFECTS.removeIf(effect -> {
			if (effect.age(now) >= effect.maxFrames()) {
				return true;
			}
			if (effect.isKillSpark()) {
				return false;
			}
			Entity target = client.level.getEntity(
					effect.targetEntityId());
			return target == null || !target.isAlive();
		});
	}

	public static List<Effect> effects() {
		return new ArrayList<>(EFFECTS);
	}

	public static void clear() {
		EFFECTS.clear();
	}
}
