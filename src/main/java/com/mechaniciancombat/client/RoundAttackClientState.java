package com.mechaniciancombat.client;

import com.mechaniciancombat.client.rig.BowgunRigRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** ATK3 E1-attached ten-frame ground attack effect. */
public final class RoundAttackClientState {
	private static final int LIFETIME_TICKS = 17;
	private static final Map<Integer, Effect> EFFECTS = new HashMap<>();

	public record Effect(int entityId, String ownerAnimation,
						 long startedAt, Vec3 position,
						 boolean followsLocator) {
		public int age(long now) {
			return (int) Math.max(0L, now - startedAt);
		}
	}

	private RoundAttackClientState() {
	}

	public static boolean spawn(Entity entity, Vec3 position,
			String ownerAnimation) {
		Minecraft client = Minecraft.getInstance();
		if (entity == null || position == null || client.level == null) {
			return false;
		}
		EFFECTS.put(entity.getId(), new Effect(
				entity.getId(), ownerAnimation,
				client.level.getGameTime(), position, true));
		return true;
	}

	/** Spawns a world-fixed instance without following the owner's E1 bone. */
	public static boolean spawnFixed(Entity entity, Vec3 position,
			String ownerAnimation) {
		Minecraft client = Minecraft.getInstance();
		if (entity == null || position == null || client.level == null) {
			return false;
		}
		EFFECTS.put(entity.getId(), new Effect(
				entity.getId(), ownerAnimation,
				client.level.getGameTime(), position, false));
		return true;
	}

	public static void tick(Minecraft client) {
		if (EFFECTS.isEmpty() || client.level == null) {
			return;
		}
		long now = client.level.getGameTime();
		EFFECTS.entrySet().removeIf(entry -> {
			Effect effect = entry.getValue();
			return effect.age(now) >= LIFETIME_TICKS;
		});
		for (Map.Entry<Integer, Effect> entry : EFFECTS.entrySet()) {
			if (!entry.getValue().followsLocator()) {
				continue;
			}
			Vec3 position = BowgunRigRenderer.e1Position(
					entry.getKey());
			if (position != null) {
				Effect effect = entry.getValue();
				entry.setValue(new Effect(effect.entityId(),
						effect.ownerAnimation(), effect.startedAt(),
						position, effect.followsLocator()));
			}
		}
	}

	public static List<Effect> effects() {
		return new ArrayList<>(EFFECTS.values());
	}

	public static void clear() {
		EFFECTS.clear();
	}
}
