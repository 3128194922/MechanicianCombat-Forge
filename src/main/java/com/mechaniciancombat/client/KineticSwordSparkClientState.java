package com.mechaniciancombat.client;

import com.mechaniciancombat.client.rig.BowgunRigRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kinetic Sword-only spark state.
 *
 * <p>The authored five-frame GIF is projected over 0.15 seconds. Locator
 * selection stays shared with the sword rig so the spark follows the authored
 * effect marker while facing the camera.</p>
 */
public final class KineticSwordSparkClientState {
    public static final int FRAME_COUNT = 5;
    public static final int LIFETIME_TICKS = 3;

    public record Effect(int entityId, long startedAt, Vec3 fallback) {
        public int age(long now) {
            return Math.max(0, (int) (now - startedAt));
        }
    }

    private static final Map<Integer, Effect> EFFECTS = new HashMap<>();

    private KineticSwordSparkClientState() {
    }

    public static boolean spawn(Entity entity, Vec3 position) {
        Minecraft client = Minecraft.getInstance();
        if (entity == null || position == null || client.level == null) {
            return false;
        }
        EFFECTS.put(entity.getId(), new Effect(
                entity.getId(), client.level.getGameTime(), position));
        return true;
    }

    public static Vec3 position(Effect effect) {
        Vec3 locator = BowgunRigRenderer.effectsPosition(effect.entityId());
        if (locator == null) {
            locator = BowgunRigRenderer.locatorPosition(effect.entityId());
        }
        return locator == null ? effect.fallback() : locator;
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
        EFFECTS.entrySet().removeIf(entry ->
                entry.getValue().age(now) >= LIFETIME_TICKS
                        || client.level.getEntity(entry.getKey()) == null);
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
