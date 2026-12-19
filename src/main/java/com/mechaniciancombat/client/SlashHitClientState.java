package com.mechaniciancombat.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Client mirror for the foreground slash-hit flipbook.
 *
 * <p>Each effect keeps the authored pattern and target-facing surface
 * direction chosen on impact. The renderer projects it over the target entity
 * for five ticks, one authored frame per tick.</p>
 */
public final class SlashHitClientState {
    public static final int PATTERN_COUNT = 3;
    public static final int FRAME_COUNT = 5;
    public static final int LIFETIME_TICKS = FRAME_COUNT;

    public record Effect(int targetEntityId, int pattern, long startedAt,
                         double outwardX, double outwardZ) {
        public int age(long now) {
            return Math.max(0, (int) (now - startedAt));
        }
    }

    private static final List<Effect> EFFECTS = new ArrayList<>();

    private SlashHitClientState() {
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
        EFFECTS.add(new Effect(target.getId(),
                Math.floorMod(pattern, PATTERN_COUNT),
                client.level.getGameTime(), outward.x, outward.z));
    }

    public static Vec3 position(Effect effect, Entity target) {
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
            if (effect.age(now) >= LIFETIME_TICKS) {
                return true;
            }
            Entity target = client.level.getEntity(effect.targetEntityId());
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
