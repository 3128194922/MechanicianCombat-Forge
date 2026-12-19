package com.mechaniciancombat.client;

import com.mechaniciancombat.net.ProjectileImpactFxPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Bounded client-side queue for ammo-specific projectile impact flipbooks. */
public final class ProjectileImpactFxClientState {
	private static final int MAX_EFFECTS = 128;
	private static final Deque<Effect> EFFECTS = new ArrayDeque<>();

	public record Effect(ProjectileImpactFxPayload.Kind kind,
						 Vec3 position, long startedAt) {
		public int age(long now) {
			return Math.max(0, (int) (now - startedAt));
		}
	}

	private ProjectileImpactFxClientState() {
	}

	public static void apply(ProjectileImpactFxPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || payload == null) {
			return;
		}
		while (EFFECTS.size() >= MAX_EFFECTS) {
			EFFECTS.removeFirst();
		}
		EFFECTS.addLast(new Effect(payload.kind(),
				new Vec3(payload.x(), payload.y(), payload.z()),
				client.level.getGameTime()));
	}

	public static void tick(Minecraft client) {
		if (EFFECTS.isEmpty()) {
			return;
		}
		if (client.level == null) {
			clear();
			return;
		}
		long now = client.level.getGameTime();
		EFFECTS.removeIf(effect ->
				effect.age(now) >= effect.kind().lifetimeTicks());
	}

	public static List<Effect> effects() {
		return new ArrayList<>(EFFECTS);
	}

	public static void clear() {
		EFFECTS.clear();
	}
}
