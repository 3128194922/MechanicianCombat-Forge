package com.mechaniciancombat.projectile;

import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Shared validity checks for projectiles owned by server-side tracker maps. */
public final class ProjectileLifecycle {
	public interface Tracker {
		ServerLevel world();

		UUID projectileUuid();

		long expiresAt();
	}

	public static Entity active(Tracker tracker, long now) {
		if (tracker == null || now >= tracker.expiresAt()) {
			return null;
		}
		Entity projectile = tracker.world().getEntity(
				tracker.projectileUuid());
		return projectile != null && projectile.isAlive()
				? projectile : null;
	}

	private ProjectileLifecycle() {
	}
}
