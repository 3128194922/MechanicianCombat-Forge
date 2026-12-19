package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.effect.MobEffects;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Runs the hidden normal locomotion rig without replacing the vanilla body. */
public final class PlayerLocomotionRigClient {
    private static EntityRendererProvider.Context context;
    private static final Map<UUID, RigBundle> RIGS = new HashMap<>();

    private record RigBundle(AbstractClientPlayer player,
                             PlayerLocomotionRig animatable,
                             PlayerLocomotionRigRenderer renderer) {
    }

    public static void setContext(EntityRendererProvider.Context value) {
        context = value;
    }

    public static void renderIfActive(AbstractClientPlayer player, float yaw, float tickDelta,
                                      PoseStack matrices, MultiBufferSource consumers, int light) {
        if (!shouldEvaluate(player)) {
            return;
        }
        RigBundle bundle = RIGS.get(player.getUUID());
        if (bundle == null || bundle.player() != player) {
            PlayerLocomotionRig animatable = new PlayerLocomotionRig(player);
            bundle = new RigBundle(player, animatable,
                    new PlayerLocomotionRigRenderer(context, animatable));
            RIGS.put(player.getUUID(), bundle);
        }
        EntityRenderer<AbstractClientPlayer> renderer = bundle.renderer();
        renderer.render(player, yaw, tickDelta, matrices, consumers, light);
    }

    public static boolean shouldEvaluate(AbstractClientPlayer player) {
        return context != null && player != null && player.isAlive()
                && !player.isSpectator() && !player.isCrouching()
                && !player.isPassenger() && !player.isFallFlying()
                && !player.isInWater() && !player.isSwimming()
                && !player.isInLava() && !player.onClimbable()
                && !player.isAutoSpinAttack() && !player.isSleeping()
                && !player.getAbilities().flying
                && !player.hasEffect(MobEffects.LEVITATION)
                && !TkGun.holdingGun(player)
                && !SoulAnchorSkillClientState.active(player.getId());
    }

    public static boolean hasActivePose(AbstractClientPlayer player) {
        return player != null && !TkGun.holdingGun(player)
                && !SoulAnchorSkillClientState.active(player.getId())
                && PlayerLocomotionPoseBridge.hasFreshPose(player.getId());
    }

    public static void clear() {
        RIGS.clear();
    }

    private PlayerLocomotionRigClient() {
    }
}
