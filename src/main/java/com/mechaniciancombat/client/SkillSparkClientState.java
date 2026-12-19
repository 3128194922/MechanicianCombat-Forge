package com.mechaniciancombat.client;

import com.mechaniciancombat.client.rig.BowgunRigClient;
import com.mechaniciancombat.client.rig.BowgunRigRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Foreground-rendered Veritas skill spark state. */
public final class SkillSparkClientState {
	public static final int LIFETIME_TICKS = 10;

	public record Effect(int entityId, String locator,
						 String ownerAnimation, long startedAt,
						 Vec3 position) {
		public int age(long now) {
			return (int) Math.max(0L, now - startedAt);
		}

		public int framesPerSecond() {
			return ownerAnimation != null
					&& ownerAnimation.startsWith("GS_") ? 36 : 18;
		}
	}

	private static final Map<Integer, Effect> EFFECTS = new HashMap<>();

	private SkillSparkClientState() {
	}

	public static boolean spawn(Entity entity, Vec3 position,
			String locator, String ownerAnimation) {
		Minecraft client = Minecraft.getInstance();
		if (entity == null || position == null || client.level == null) {
			return false;
		}
		EFFECTS.put(entity.getId(), new Effect(
				entity.getId(), locator == null ? "aim" : locator,
				ownerAnimation, client.level.getGameTime(), position));
		return true;
	}

	public static void tick(Minecraft client) {
		if (EFFECTS.isEmpty() || client.level == null) {
			return;
		}
		long now = client.level.getGameTime();
		EFFECTS.entrySet().removeIf(entry -> {
			Effect effect = entry.getValue();
			if (effect.age(now) >= LIFETIME_TICKS) {
				return true;
			}
			String active = BowgunRigClient.activeAnimation(
					effect.entityId());
			return effect.ownerAnimation() != null
					&& effect.age(now) >= 2
					&& !effect.ownerAnimation().equals(active);
		});
		for (Map.Entry<Integer, Effect> entry : EFFECTS.entrySet()) {
			Effect effect = entry.getValue();
			Vec3 locator = switch (effect.locator()) {
				case "aim" -> BowgunRigRenderer.aimPosition(effect.entityId());
				case "effects" -> BowgunRigRenderer.effectsPosition(
						effect.entityId());
				default -> BowgunRigRenderer.locatorPosition(
						effect.entityId());
			};
			if (locator != null) {
				entry.setValue(new Effect(effect.entityId(),
						effect.locator(), effect.ownerAnimation(),
						effect.startedAt(), locator));
			}
		}
	}

	public static List<Effect> effects() {
		return new ArrayList<>(EFFECTS.values());
	}

	public static void clearForEntity(int entityId) {
		EFFECTS.remove(entityId);
	}

	public static void clear() {
		EFFECTS.clear();
	}
}
