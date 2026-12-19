package com.mechaniciancombat.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mechaniciancombat.GunAirborneRules;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.rig.PlayerLocomotionRigClient;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.data.gson.AnimationSerializing;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.fml.ModList;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Normal third-person locomotion authored in the player animation BBModel.
 *
 * <p>This is the fallback path; when the hidden GeckoLib rig produced a fresh
 * pose for this frame, {@code PlayerLocomotionPoseBridge} owns the body and
 * this layer stays cleared. The clip loader reads the authored
 * {@code player_animations/player_locomotion.json} directly because
 * PlayerAnimator 1.0.2-rc1 only scans the singular resource directory.</p>
 */
public final class PlayerLocomotionAnimation {
    private static final int LAYER_PRIORITY = 1;
    private static final int LAND_RECOVERY_TICKS = 5;
    private static final ResourceLocation CLIPS =
            TkGun.id("player_animations/player_locomotion.json");
    private static final String IDLE = "player_idle";
    private static final String WALK_FRONT = "player_walk_front";
    private static final String WALK_BACK = "player_walk_back";
    private static final String WALK_LEFT = "player_walk_left";
    private static final String WALK_RIGHT = "player_walk_right";
    private static final String RUN = "player_run";
    private static final String JUMP = "player_jump";
    private static final String FALL = "player_fall";
    private static final String FALL_BACK_IDLE = "player_fall_back_idle";
    private static final Set<String> FULL_BODY =
            Set.of("body", "head", "torso", "rightArm", "leftArm", "rightLeg", "leftLeg");
    private static final Set<String> UPPER_BODY =
            Set.of("head", "torso", "rightArm", "leftArm");
    private static final Set<String> UPPER_BODY_VANILLA =
            Set.of("body", "torso", "rightArm", "leftArm");
    private static final Map<UUID, ModifierLayer<IAnimation>> LAYERS = new HashMap<>();
    private static final Map<UUID, State> STATES = new HashMap<>();

    private static Map<String, KeyframeAnimation> clips;

    private static final class State {
        String clip;
        LocomotionAnimation animation;
        boolean initialized;
        boolean wasAirborne;
        long fallBackUntil;
    }

    public static void register() {
        if (!ModList.get().isLoaded("playeranimator")) {
            return;
        }
        PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register((player, stack) -> {
            ModifierLayer<IAnimation> layer = new ModifierLayer<>();
            stack.addAnimLayer(LAYER_PRIORITY, layer);
            LAYERS.put(player.getUUID(), layer);
            STATES.remove(player.getUUID());
        });
    }

    public static void tick(Minecraft client) {
        if (!ModList.get().isLoaded("playeranimator")) {
            return;
        }
        if (client.level == null) {
            clearAll();
            return;
        }
        for (AbstractClientPlayer player : client.level.players()) {
            apply(player);
        }
    }

    private static void apply(AbstractClientPlayer player) {
        UUID uuid = player.getUUID();
        State state = STATES.computeIfAbsent(uuid, ignored -> new State());
        if (TkGun.holdingGun(player)
                || com.mechaniciancombat.client.SoulAnchorSkillClientState
                        .active(player.getId())) {
            clearState(uuid, state);
            reset(state);
            return;
        }
        if (PlayerLocomotionRigClient.hasActivePose(player)) {
            clearState(uuid, state);
            reset(state);
            return;
        }
        if (!isSupported(player)) {
            clearState(uuid, state);
            reset(state);
            return;
        }

        long now = player.level().getGameTime();
        boolean airborne = GunAirborneRules.isOrdinaryAirborne(player);
        if (state.initialized && state.wasAirborne && !airborne && player.onGround()) {
            state.fallBackUntil = now + LAND_RECOVERY_TICKS;
        }
        state.initialized = true;
        state.wasAirborne = airborne;

        String selected;
        if (airborne) {
            selected = player.getDeltaMovement().y > 0.015D ? JUMP : FALL;
        } else if (now < state.fallBackUntil) {
            selected = FALL_BACK_IDLE;
        } else {
            String movement = TkGunClient.walkAnimation(player.getId());
            selected = switch (movement == null ? "" : movement) {
                case "run" -> RUN;
                case "walk_front" -> WALK_FRONT;
                case "walk_back" -> WALK_BACK;
                case "walk_left" -> WALK_LEFT;
                case "walk_right" -> WALK_RIGHT;
                default -> IDLE;
            };
        }
        boolean upperBodyVanilla = player.swinging || player.isUsingItem();
        int transitionTicks = isGait(state.clip) && isGait(selected)
                ? PlayerAnimationTransitions.QUICK_TICKS
                : PlayerAnimationTransitions.NORMAL_TICKS;
        play(player.getId(), uuid, state, selected, transitionTicks,
                upperBodyVanilla ? UPPER_BODY_VANILLA : Set.of());
    }

    private static boolean isSupported(AbstractClientPlayer player) {
        return player.isAlive() && !player.isSpectator()
                && !player.isCrouching() && !player.isPassenger()
                && !player.isFallFlying() && !player.isInWater()
                && !player.isSwimming() && !player.isInLava()
                && !player.onClimbable() && !player.isAutoSpinAttack()
                && !player.isSleeping() && !player.getAbilities().flying
                && !player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
    }

    public static boolean isEnabled() {
        return true;
    }

    public static boolean isRigEnabled() {
        return true;
    }

    private static void play(int entityId, UUID uuid, State state, String clip,
                             int transitionTicks, Set<String> suppressedParts) {
        if (clip.equals(state.clip)) {
            if (state.animation != null) {
                state.animation.setSuppressedParts(suppressedParts);
            }
            return;
        }
        ModifierLayer<IAnimation> layer = layerFor(uuid);
        if (layer == null) {
            return;
        }
        KeyframeAnimation data = clips().get(clip);
        if (data == null) {
            TkGun.LOGGER.warn("[tkgun] Missing player locomotion clip {}", clip);
            if (state.clip != null) {
                PlayerAnimationTransitions.clear(layer, transitionTicks);
                state.clip = null;
                state.animation = null;
            }
            return;
        }
        int startTick = transitionStartTick(entityId, state, clip, data);
        KeyframeAnimationPlayer actual = new KeyframeAnimationPlayer(data, startTick, true);
        actual.setFirstPersonMode(FirstPersonMode.NONE);
        actual.setFirstPersonConfiguration(new FirstPersonConfiguration(false, false, false, false));
        boolean upperOnly = FALL_BACK_IDLE.equals(clip);
        state.animation = new LocomotionAnimation(actual,
                upperOnly ? UPPER_BODY : FULL_BODY, suppressedParts);
        PlayerAnimationTransitions.play(layer, state.animation, transitionTicks);
        state.clip = clip;
    }

    private static int transitionStartTick(int entityId, State state, String nextClip,
                                           KeyframeAnimation nextData) {
        if (!isGait(nextClip)) {
            return 0;
        }
        int nextLength = Math.max(1, nextData.endTick);
        float phase;
        if (isGait(state.clip) && state.animation != null) {
            int previousTick = state.animation.currentTick();
            int previousLength = Math.max(1, state.animation.lengthTicks());
            phase = (float) previousTick / previousLength;
        } else {
            phase = TkGunClient.walkPhase(entityId);
        }
        int startTick = Math.round(Mth.clamp(phase, 0.0F, 0.999999F) * nextLength);
        return Math.min(startTick, nextLength - 1);
    }

    private static boolean isGait(String clip) {
        return WALK_FRONT.equals(clip) || WALK_BACK.equals(clip)
                || WALK_LEFT.equals(clip) || WALK_RIGHT.equals(clip)
                || RUN.equals(clip);
    }

    private static ModifierLayer<IAnimation> layerFor(UUID uuid) {
        ModifierLayer<IAnimation> layer = LAYERS.get(uuid);
        if (layer != null) {
            return layer;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return null;
        }
        for (AbstractClientPlayer player : client.level.players()) {
            if (!player.getUUID().equals(uuid)) {
                continue;
            }
            try {
                layer = new ModifierLayer<>();
                PlayerAnimationAccess.getPlayerAnimLayer(player).addAnimLayer(LAYER_PRIORITY, layer);
                LAYERS.put(uuid, layer);
                return layer;
            } catch (RuntimeException exception) {
                return null;
            }
        }
        return null;
    }

    private static void clearState(UUID uuid, State state) {
        ModifierLayer<IAnimation> layer = LAYERS.get(uuid);
        if (layer != null && state.clip != null) {
            PlayerAnimationTransitions.clear(layer, PlayerAnimationTransitions.QUICK_TICKS);
        }
        state.clip = null;
        state.animation = null;
    }

    private static void reset(State state) {
        state.initialized = false;
        state.wasAirborne = false;
        state.fallBackUntil = 0L;
    }

    public static void clear(UUID uuid) {
        State state = STATES.remove(uuid);
        ModifierLayer<IAnimation> layer = LAYERS.remove(uuid);
        if (layer != null) {
            layer.setAnimation(null);
        }
        if (state != null) {
            state.clip = null;
            state.animation = null;
        }
    }

    public static void clearAll() {
        for (ModifierLayer<IAnimation> layer : LAYERS.values()) {
            layer.setAnimation(null);
        }
        LAYERS.clear();
        STATES.clear();
    }

    private static synchronized Map<String, KeyframeAnimation> clips() {
        if (clips != null) {
            return clips;
        }
        Map<String, KeyframeAnimation> loaded = new HashMap<>();
        try (InputStream stream = Minecraft.getInstance().getResourceManager()
                .getResource(CLIPS).orElseThrow().open()) {
            List<String> names = new ArrayList<>();
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject animations = JsonParser.parseReader(reader).getAsJsonObject()
                        .getAsJsonObject("animations");
                names.addAll(animations.keySet());
            }
            try (InputStream second = Minecraft.getInstance().getResourceManager()
                    .getResource(CLIPS).orElseThrow().open()) {
                List<KeyframeAnimation> data = AnimationSerializing.deserializeAnimation(second);
                for (int i = 0; i < Math.min(names.size(), data.size()); i++) {
                    loaded.put(names.get(i), data.get(i));
                }
            }
        } catch (Exception exception) {
            TkGun.LOGGER.warn("[tkgun] Failed to load player locomotion clips {}", CLIPS, exception);
        }
        clips = Map.copyOf(loaded);
        return clips;
    }

    private static final class LocomotionAnimation implements IAnimation {
        private final KeyframeAnimationPlayer animation;
        private final Set<String> allowedParts;
        private volatile Set<String> suppressedParts;
        private boolean running = true;

        private LocomotionAnimation(KeyframeAnimationPlayer animation,
                                    Set<String> allowedParts, Set<String> suppressedParts) {
            this.animation = animation;
            this.allowedParts = allowedParts;
            this.suppressedParts = Set.copyOf(suppressedParts);
        }

        private void setSuppressedParts(Set<String> parts) {
            suppressedParts = Set.copyOf(parts);
        }

        @Override
        public void tick() {
            if (running && animation.isActive()) {
                animation.tick();
            } else {
                running = false;
            }
        }

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public Vec3f get3DTransform(String part, TransformType type, float tickDelta, Vec3f fallback) {
            if (!allowedParts.contains(part)) {
                return fallback;
            }
            if ("head".equals(part)) {
                return type == TransformType.POSITION
                        ? animation.get3DTransform(part, type, tickDelta, fallback)
                        : fallback;
            }
            if (suppressedParts.contains(part)) {
                return fallback;
            }
            return animation.get3DTransform(part, type, tickDelta, fallback);
        }

        @Override
        public void setupAnim(float tickDelta) {
            animation.setupAnim(tickDelta);
        }

        private int currentTick() {
            return animation.getCurrentTick();
        }

        private int lengthTicks() {
            return animation.getData().endTick;
        }

        @Override
        public FirstPersonMode getFirstPersonMode(float tickDelta) {
            return FirstPersonMode.NONE;
        }

        @Override
        public FirstPersonConfiguration getFirstPersonConfiguration(float tickDelta) {
            return new FirstPersonConfiguration(false, false, false, false);
        }
    }

    private PlayerLocomotionAnimation() {
    }
}
