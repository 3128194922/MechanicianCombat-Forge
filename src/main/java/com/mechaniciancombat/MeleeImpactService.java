package com.mechaniciancombat;

import com.mechaniciancombat.net.MeleeImpactPayload;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.List;

/** Immediate knockback and camera feedback for successful melee hits. */
public final class MeleeImpactService {
    public static void apply(ServerPlayer attacker, TkGunServer.PState state, List<Entity> targets, Vec3 forward,
                             int baseTicks, boolean critical, boolean cameraShake) {
        if (attacker.getServer() == null || targets.isEmpty()) return;
        int ticks = Math.min(8, Math.max(1, baseTicks + (critical ? 2 : 0)));
        int[] ids = new int[targets.size()]; int[] effects = new int[targets.size()];
        for (int i=0; i<targets.size(); i++) {
            Entity target = targets.get(i); ids[i] = target.getId();
            effects[i] = attacker.getRandom().nextInt(3);
            Vec3 center = target.getBoundingBox().getCenter();
            Vec3 outward = attacker.getEyePosition().subtract(center); outward = new Vec3(outward.x,0,outward.z);
            if (outward.lengthSqr() < 1.0E-6D) outward = forward.scale(-1);
            outward = outward.normalize();
            Vec3 point = new Vec3(center.x + outward.x * (target.getBbWidth()*.5D+.2D), target.getY()+target.getBbHeight()*.62D, center.z+outward.z*(target.getBbWidth()*.5D+.2D));
            attacker.serverLevel().sendParticles(TkGunParticles.GRAPESHOT_IMPACT, point.x, point.y, point.z, 1,0,0,0,0);
            if (target instanceof LivingEntity living) {
                living.knockback(.35D, forward.x, forward.z);
            }
        }
        TkGunServer.playSound(attacker, TkGun.id("hit"), 2.0F, 2.0F);
        boolean shake = cameraShake || state.meleeCombo == 3 && !state.meleeHoldOver
                || state.meleeHoldOver && state.meleeHoldHits == 3;
        var payload = new MeleeImpactPayload(attacker.getId(), ids, effects, ticks,
                critical, false, shake);
        for (ServerPlayer viewer : attacker.getServer().getPlayerList().getPlayers()) ModNetwork.send(viewer, payload);
    }
    public static void tick(MinecraftServer server) {
        // Kept for call-site compatibility; there is no deferred hitstop state.
    }
    private MeleeImpactService() { }
}
