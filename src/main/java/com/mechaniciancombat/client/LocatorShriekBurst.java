package com.mechaniciancombat.client;

import com.mechaniciancombat.client.rig.BowgunRigRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ShriekParticleOption;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Reproduces the delayed ten-sprite sequence emitted by a sculk shrieker.
 * Each newly spawned ring samples the live locator world position at emit time
 * while already-spawned rings continue rising and expanding in place.
 */
public final class LocatorShriekBurst {
	private static final int PARTICLE_COUNT = 10;
	private static final int FRAME_DELAY_TICKS = 5;
	private static final long DUPLICATE_WINDOW_TICKS = 2;
	private static final ArrayDeque<Burst> BURSTS = new ArrayDeque<>();
	private static final Map<String, Long> LAST_STARTED = new HashMap<>();

	public enum Source {
		GUN,
		SUMMON_ANTENNA
	}

	public static void start(int playerId, Source source, Vec3 origin) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return;
		}
		Entity entity = client.level.getEntity(playerId);
		if (entity == null) {
			return;
		}
		long now = client.level.getGameTime();
		String key = playerId + ":" + source.name();
		Long previous = LAST_STARTED.put(key, now);
		if (previous != null && now - previous < DUPLICATE_WINDOW_TICKS) {
			return;
		}
		Vec3 fallback = origin == null ? fallbackOrigin(entity, source) : origin;
		BURSTS.addLast(new Burst(playerId, source, fallback, now));
	}

	public static void tick(Minecraft client) {
		if (client.level == null || BURSTS.isEmpty()) {
			return;
		}
		long now = client.level.getGameTime();
		Iterator<Burst> iterator = BURSTS.iterator();
		while (iterator.hasNext()) {
			Burst burst = iterator.next();
			long due = burst.startedAt
					+ (long) burst.emitted * FRAME_DELAY_TICKS;
			if (now < due) {
				continue;
			}
			Vec3 spawnPos = resolveLiveOrigin(client, burst);
			// Spawn one sprite now at the live locator. Already-spawned rings
			// keep rising and expanding in place.
			client.level.addParticle(new ShriekParticleOption(0),
					spawnPos.x, spawnPos.y, spawnPos.z,
					0.0D, 0.0D, 0.0D);
			burst.emitted++;
			if (burst.emitted >= PARTICLE_COUNT) {
				iterator.remove();
			}
		}
		if (BURSTS.isEmpty()) {
			LAST_STARTED.clear();
		}
	}

	private static Vec3 resolveLiveOrigin(Minecraft client, Burst burst) {
		Entity entity = client.level == null
				? null : client.level.getEntity(burst.playerId);
		if (entity == null || !entity.isAlive()) {
			return burst.fallbackOrigin;
		}
		Vec3 live = switch (burst.source) {
			case SUMMON_ANTENNA ->
					CombatBackpackGeoRenderer.summonLocatorPosition(burst.playerId);
			case GUN ->
					BowgunRigRenderer.locatorPosition(burst.playerId);
		};
		if (live != null
				&& Double.isFinite(live.x)
				&& Double.isFinite(live.y)
				&& Double.isFinite(live.z)) {
			burst.fallbackOrigin = live;
			return live;
		}
		return fallbackOrigin(entity, burst.source);
	}

	private static Vec3 fallbackOrigin(Entity entity, Source source) {
		if (source == Source.SUMMON_ANTENNA) {
			// Approximate the deployed left-shoulder antenna tip above the player
			// when third-person backpack geometry is not rendered (e.g. first-person).
			float yBodyRot = entity instanceof LivingEntity living
					? living.yBodyRot : entity.getYRot();
			double rad = Math.toRadians(yBodyRot);
			double backX = Math.sin(rad) * 0.18D;
			double backZ = -Math.cos(rad) * 0.18D;
			double leftX = Math.cos(rad) * 0.55D;
			double leftZ = Math.sin(rad) * 0.55D;
			return entity.position().add(backX + leftX, 2.25D, backZ + leftZ);
		}
		return entity.getEyePosition()
				.add(entity.getViewVector(1.0F).scale(1.15D))
				.add(0.0D, -0.12D, 0.0D);
	}

	public static void clearSession() {
		BURSTS.clear();
		LAST_STARTED.clear();
	}

	private static final class Burst {
		private final int playerId;
		private final Source source;
		private Vec3 fallbackOrigin;
		private final long startedAt;
		private int emitted;

		private Burst(int playerId, Source source, Vec3 fallbackOrigin, long startedAt) {
			this.playerId = playerId;
			this.source = source;
			this.fallbackOrigin = fallbackOrigin;
			this.startedAt = startedAt;
		}
	}

	private LocatorShriekBurst() {
	}
}
