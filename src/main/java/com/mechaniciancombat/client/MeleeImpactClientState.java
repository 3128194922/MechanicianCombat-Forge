package com.mechaniciancombat.client;

import com.mechaniciancombat.net.MeleeImpactPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Client-side slash feedback and camera shake. */
public final class MeleeImpactClientState {
    public record Freeze(int remaining, int total, double x, double y, double z, float yaw, float pitch,
                         float headYaw, float bodyYaw, double shakeX, double shakeZ) {
        public double shake(float partial) {
            if (total <= 0) return 0;
            float elapsed = total - remaining + partial;
            float fade = Math.max(0, (remaining - partial) / total);
            return Math.sin(elapsed * 5) * fade;
        }
        Freeze next() { return new Freeze(remaining-1,total,x,y,z,yaw,pitch,headYaw,bodyYaw,shakeX,shakeZ); }
    }
    private static int shakeRemaining, shakeTotal;
    private static float shakeIntensity;
    public static void apply(MeleeImpactPayload payload) {
        if (payload.ticks() <= 0) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        Entity attacker = client.level.getEntity(payload.attackerId());
        for (int index = 0; index < payload.targetIds().length; index++) {
            int id = payload.targetIds()[index];
            Entity target = client.level.getEntity(id); if (target == null) continue;
            int effectId = index < payload.effectIds().length ? payload.effectIds()[index] : 0;
            SlashHitClientState.spawn(attacker, target, effectId);
        }
        if (payload.cameraShake() && client.player != null && client.player.getId() == payload.attackerId()) {
            shakeTotal = payload.ticks()+1; shakeRemaining = shakeTotal;
            shakeIntensity = (payload.ticks() <= 1 ? .3F : payload.ticks() <= 3 ? .6F : 1F) * (payload.critical() ? 1.2F : 1F);
        }
    }
    public static boolean freezesAnimation(int id) { return false; }
    public static Freeze frozenTarget(int id) { return null; }
    public static void applyCameraShake(PoseStack pose, float partial) {
        if (shakeRemaining <= 0 || shakeTotal <= 0) return;
        float progress = Math.max(0, (shakeRemaining-partial)/shakeTotal);
        float elapsed = shakeTotal-shakeRemaining+partial, magnitude = shakeIntensity*progress;
        pose.mulPose(Axis.XP.rotationDegrees((float)Math.sin(elapsed*7)*magnitude*.5F));
        pose.mulPose(Axis.ZP.rotationDegrees((float)Math.sin(elapsed*9)*magnitude));
    }
    public static void tick() {
        if (Minecraft.getInstance().level == null) {
            shakeRemaining=0;
            SlashHitClientState.clear();
            return;
        }
        SlashHitClientState.tick();
        if (shakeRemaining > 0) shakeRemaining--;
    }
    private MeleeImpactClientState() { }
}
