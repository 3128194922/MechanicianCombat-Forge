package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.client.PlayerLocomotionAnimation;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraftforge.fml.ModList;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Supplies the hidden GeckoLib locomotion pose to PlayerAnimator using the
 * same body/chest/head/arm pivot composition as the gun and sword bridge.
 */
public final class PlayerLocomotionPoseBridge implements IAnimation {
    private static final int LAYER_PRIORITY = 2;
    private static final Set<String> CHANNELS = Set.of(
            "body.rotation", "body.position",
            "chest.rotation", "chest.position",
            "head.position",
            "arm_left.rotation", "arm_left.position",
            "arm_right.rotation", "arm_right.position",
            "leg_left.rotation", "leg_left.position",
            "leg_right.rotation", "leg_right.position");
    private static final Map<UUID, PoseSnapshot> POSES = new HashMap<>();

    private final AbstractClientPlayer player;

    private PlayerLocomotionPoseBridge(AbstractClientPlayer player) {
        this.player = player;
    }

    public static void register() {
        if (!ModList.get().isLoaded("playeranimator")) {
            return;
        }
        PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register(
                (player, stack) -> stack.addAnimLayer(LAYER_PRIORITY,
                        new PlayerLocomotionPoseBridge(player)));
    }

    public static void capture(int playerId,
                               Map<String, BowgunPlayerAnimatorPose.BonePose> bones,
                               float tickDelta) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        AbstractClientPlayer player = client.level.players().stream()
                .filter(candidate -> candidate.getId() == playerId)
                .findFirst().orElse(null);
        if (player == null) {
            return;
        }
        Map<String, BowgunPlayerAnimatorPose.BonePose> smoothed =
                PlayerLocomotionSmoother.smooth(player, bones, tickDelta);
        POSES.put(player.getUUID(), new PoseSnapshot(
                Map.copyOf(smoothed), client.level.getGameTime()));
    }

    public static boolean hasFreshPose(UUID uuid) {
        Minecraft client = Minecraft.getInstance();
        PoseSnapshot snapshot = POSES.get(uuid);
        return client.level != null && snapshot != null
                && client.level.getGameTime() - snapshot.gameTime() <= 2L;
    }

    public static boolean hasFreshPose(int playerId) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return false;
        }
        AbstractClientPlayer player = client.level.players().stream()
                .filter(candidate -> candidate.getId() == playerId)
                .findFirst().orElse(null);
        return player != null && hasFreshPose(player.getUUID());
    }

    @Override
    public boolean isActive() {
        boolean active = player.isAlive()
                && PlayerLocomotionRigClient.shouldEvaluate(player)
                && hasFreshPose(player.getUUID());
        if (!active) {
            PlayerLocomotionSmoother.clearNormal(player.getUUID());
        }
        return active;
    }

    @Override
    public Vec3f get3DTransform(String part, TransformType type,
                                float tickDelta, Vec3f fallback) {
        if (!isActive()) {
            return fallback;
        }
        if ("head".equals(part) && type == TransformType.ROTATION) {
            // Keep the exact vanilla look direction; the authored pose only
            // contributes the head's position on the chest.
            return fallback;
        }
        if ((player.swinging || player.isUsingItem())
                && ("torso".equals(part) || "leftArm".equals(part)
                || "rightArm".equals(part))) {
            return fallback;
        }
        String[] path = switch (part) {
            case "torso" -> new String[]{"body", "chest"};
            case "head" -> new String[]{"body", "chest", "head"};
            case "leftArm" -> new String[]{"body", "chest", "arm_left"};
            case "rightArm" -> new String[]{"body", "chest", "arm_right"};
            case "leftLeg" -> new String[]{"body", "leg_left"};
            case "rightLeg" -> new String[]{"body", "leg_right"};
            default -> null;
        };
        if (path == null) {
            return fallback;
        }
        PoseSnapshot snapshot = POSES.get(player.getUUID());
        if (snapshot == null) {
            return fallback;
        }
        return BowgunPlayerAnimatorPose.transform(
                path, snapshot.bones(), CHANNELS, type, fallback);
    }

    @Override
    public void setupAnim(float tickDelta) {
        // The GeckoLib rig evaluates against the current render partial tick.
    }

    public static void clear() {
        POSES.clear();
        PlayerLocomotionSmoother.clear();
        PlayerLocomotionAnimation.clearAll();
    }

    private record PoseSnapshot(
            Map<String, BowgunPlayerAnimatorPose.BonePose> bones,
            long gameTime) {
    }
}
