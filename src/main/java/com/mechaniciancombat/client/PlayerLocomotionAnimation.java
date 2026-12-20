package com.mechaniciancombat.client;

import com.mechaniciancombat.GunAirborneRules;
import com.mechaniciancombat.TkGun;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonConfiguration;
import dev.kosmx.playerAnim.api.firstPerson.FirstPersonMode;
import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.util.Vec3f;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Normal third-person locomotion authored in the player animation BBModel.
 *
 * <p>The layer deliberately has a lower priority than gun, skill and backpack
 * layers. It only emits the head position channel, so the head follows the
 * authored torso while its rotation remains vanilla.
 */
public final class PlayerLocomotionAnimation {
	private static final int LAYER_PRIORITY = 1;
	private static final int PREVIEW_LAYER_PRIORITY = 12000;
	private static final int LAND_RECOVERY_TICKS = 5;
	private static final ResourceLocation IDLE =
			TkGun.id("player_idle");
	private static final ResourceLocation WALK_FRONT =
			TkGun.id("player_walk_front");
	private static final ResourceLocation WALK_BACK =
			TkGun.id("player_walk_back");
	private static final ResourceLocation WALK_LEFT =
			TkGun.id("player_walk_left");
	private static final ResourceLocation WALK_RIGHT =
			TkGun.id("player_walk_right");
	private static final ResourceLocation RUN =
			TkGun.id("player_run");
	private static final ResourceLocation JUMP =
			TkGun.id("player_jump");
	private static final ResourceLocation FALL =
			TkGun.id("player_fall");
	private static final ResourceLocation FALL_BACK_IDLE =
			TkGun.id("player_fall_back_idle");
	private static final Set<String> UPPER_BODY =
			Set.of("head", "torso", "rightArm", "leftArm");
	private static final Set<String> FULL_BODY =
			Set.of("body", "head", "torso", "rightArm", "leftArm",
					"rightLeg", "leftLeg");
	private static final Set<String> UPPER_BODY_VANILLA =
			Set.of("body", "torso", "rightArm", "leftArm");
	private static final Map<UUID, ModifierLayer<IAnimation>> LAYERS =
			new HashMap<>();
	private static final Map<UUID, ModifierLayer<IAnimation>>
			PREVIEW_LAYERS = new HashMap<>();
	private static final Map<UUID, State> STATES = new HashMap<>();
	private static final Set<UUID> FIXED_IDLE_PREVIEWS = new HashSet<>();
	private static int fixedPreviewEntityId = -1;

	private static final class State {
		ResourceLocation clip;
		LocomotionAnimation animation;
		boolean initialized;
		boolean wasAirborne;
		long fallBackUntil;
	}

	public static void register() {
		PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register((player, stack) -> {
			ModifierLayer<IAnimation> layer = new ModifierLayer<>();
			stack.addAnimLayer(LAYER_PRIORITY, layer);
			ModifierLayer<IAnimation> previewLayer = new ModifierLayer<>();
			stack.addAnimLayer(PREVIEW_LAYER_PRIORITY, previewLayer);
			LAYERS.put(player.getUUID(), layer);
			PREVIEW_LAYERS.put(player.getUUID(), previewLayer);
			STATES.remove(player.getUUID());
			FIXED_IDLE_PREVIEWS.remove(player.getUUID());
		});
	}

	public static void tick(Minecraft client) {
		if (client.level == null) {
			clearAll();
			return;
		}
		for (AbstractClientPlayer player : client.level.players()) {
			if (isFixedIdlePreview(player.getId())) {
				ensureFixedIdlePreview(player);
				continue;
			}
			apply(player);
		}
	}

	public static void beginFixedIdlePreview(int entityId) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null
				|| !(client.level.getEntity(entityId)
						instanceof AbstractClientPlayer player)) {
			return;
		}
		fixedPreviewEntityId = entityId;
		ensureFixedIdlePreview(player);
	}

	public static void endFixedIdlePreview(int entityId) {
		if (fixedPreviewEntityId != entityId) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player != null
				&& client.player.getId() == entityId) {
			ModifierLayer<IAnimation> layer = PREVIEW_LAYERS.get(
					client.player.getUUID());
			if (layer != null) {
				layer.setAnimation(null);
			}
			FIXED_IDLE_PREVIEWS.remove(client.player.getUUID());
		}
		fixedPreviewEntityId = -1;
	}

	public static boolean isFixedIdlePreview(int entityId) {
		return fixedPreviewEntityId >= 0
				&& fixedPreviewEntityId == entityId;
	}

	private static void ensureFixedIdlePreview(
			AbstractClientPlayer player) {
		UUID uuid = player.getUUID();
		if (!FIXED_IDLE_PREVIEWS.add(uuid)) {
			return;
		}
		ModifierLayer<IAnimation> layer = previewLayerFor(player);
		KeyframeAnimation data = PlayerAnimationCompat.get(IDLE);
		if (layer == null || data == null) {
			FIXED_IDLE_PREVIEWS.remove(uuid);
			return;
		}
		KeyframeAnimationPlayer animation =
				new KeyframeAnimationPlayer(data, 0, true);
		animation.setFirstPersonMode(FirstPersonMode.NONE);
		animation.setFirstPersonConfiguration(
				new FirstPersonConfiguration(false, false, false, false));
		layer.setAnimation(new FixedFirstFrame(animation));
	}

	private static void apply(AbstractClientPlayer player) {
		UUID uuid = player.getUUID();
		State state = STATES.computeIfAbsent(uuid, ignored -> new State());
		if (!com.mechaniciancombat.client.rig.PlayerLocomotionRigClient
				.isLocomotionTarget(player)) {
			disableImmediately(uuid, state);
			return;
		}
		if (TkGun.holdingGun(player)
				|| com.mechaniciancombat.client.SoulAnchorSkillClientState
						.active(player.getId())) {
			// The weapon pose bridge now owns the complete visible body.
			// A generic locomotion fallback would still be injected into the
			// arm POSITION channel and leak its walk transitions into the hand.
			disableImmediately(uuid, state);
			return;
		}
		if (com.mechaniciancombat.client.rig.PlayerLocomotionRigClient
				.hasActivePose(player)) {
			clearState(uuid, state);
			state.initialized = false;
			state.wasAirborne = false;
			state.fallBackUntil = 0L;
			return;
		}
		if (!isSupported(player)) {
			clearState(uuid, state);
			state.initialized = false;
			state.wasAirborne = false;
			state.fallBackUntil = 0L;
			return;
		}

		long now = player.level().getGameTime();
		boolean airborne = GunAirborneRules.isOrdinaryAirborne(player);
		if (state.initialized && state.wasAirborne && !airborne
				&& player.onGround()) {
			state.fallBackUntil = now + LAND_RECOVERY_TICKS;
		}
		state.initialized = true;
		state.wasAirborne = airborne;

		ResourceLocation selected;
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
		boolean upperBodyVanilla = player.swinging
				|| player.isUsingItem();
		int transitionTicks = isGait(state.clip) && isGait(selected)
				? PlayerAnimationTransitions.QUICK_TICKS
				: PlayerAnimationTransitions.NORMAL_TICKS;
		play(player.getId(), uuid, state, selected,
				transitionTicks,
				upperBodyVanilla ? UPPER_BODY_VANILLA : Set.of());
	}

	/**
	 * States not represented by the authored locomotion set intentionally clear
	 * the layer. PlayerAnimator then leaves every limb to vanilla/other layers.
	 */
	private static boolean isSupported(AbstractClientPlayer player) {
		return player.isAlive() && !player.isSpectator()
				&& !player.isShiftKeyDown() && !player.isPassenger()
				&& !player.isFallFlying() && !player.isInWater()
				&& !player.isSwimming() && !player.isInLava()
				&& !player.onClimbable() && !player.isAutoSpinAttack()
				&& !player.isSleeping() && !player.getAbilities().flying
				&& !player.hasEffect(
						net.minecraft.world.effect.MobEffects.LEVITATION);
	}

	private static void play(int entityId, UUID uuid, State state,
			ResourceLocation clip, int transitionTicks,
			Set<String> suppressedParts) {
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
		KeyframeAnimation data = PlayerAnimationCompat.get(clip);
		if (data == null) {
			TkGun.LOGGER.warn(
					"[mechaniciancombat] Missing player locomotion clip {}",
					clip);
			if (state.clip != null) {
				PlayerAnimationTransitions.clear(
						layer, transitionTicks);
				state.clip = null;
				state.animation = null;
			}
			return;
		}
		int startTick = transitionStartTick(
				entityId, state, clip, data);
		KeyframeAnimationPlayer actual = new KeyframeAnimationPlayer(
				data, startTick, true);
		actual.setFirstPersonMode(FirstPersonMode.NONE);
		actual.setFirstPersonConfiguration(
				new FirstPersonConfiguration(false, false, false, false));
		boolean upperOnly = FALL_BACK_IDLE.equals(clip);
		state.animation = new LocomotionAnimation(actual,
				upperOnly ? UPPER_BODY : FULL_BODY, suppressedParts);
		PlayerAnimationTransitions.play(
				layer, state.animation, transitionTicks);
		state.clip = clip;
	}

	private static int transitionStartTick(int entityId, State state,
			ResourceLocation nextClip, KeyframeAnimation nextData) {
		if (!isGait(nextClip)) {
			return 0;
		}
		int nextLength = Math.max(1, nextData.endTick);
		float phase;
		if (isGait(state.clip) && state.animation != null) {
			int previousTick = state.animation.currentTick();
			int previousLength = Math.max(
					1, state.animation.lengthTicks());
			phase = (float) previousTick / previousLength;
		} else {
			phase = TkGunClient.walkPhase(entityId);
		}
		int startTick = Math.round(
				Mth.clamp(phase, 0.0F, 0.999999F) * nextLength);
		return Math.min(startTick, nextLength - 1);
	}

	private static boolean isGait(ResourceLocation clip) {
		return WALK_FRONT.equals(clip)
				|| WALK_BACK.equals(clip)
				|| WALK_LEFT.equals(clip)
				|| WALK_RIGHT.equals(clip)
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
				PlayerAnimationAccess.getPlayerAnimLayer(player)
						.addAnimLayer(LAYER_PRIORITY, layer);
				LAYERS.put(uuid, layer);
				return layer;
			} catch (RuntimeException exception) {
				return null;
			}
		}
		return null;
	}

	private static ModifierLayer<IAnimation> previewLayerFor(
			AbstractClientPlayer player) {
		ModifierLayer<IAnimation> layer =
				PREVIEW_LAYERS.get(player.getUUID());
		if (layer != null) {
			return layer;
		}
		try {
			layer = new ModifierLayer<>();
			PlayerAnimationAccess.getPlayerAnimLayer(player)
					.addAnimLayer(PREVIEW_LAYER_PRIORITY, layer);
			PREVIEW_LAYERS.put(player.getUUID(), layer);
			return layer;
		} catch (RuntimeException exception) {
			return null;
		}
	}

	private static void clearState(UUID uuid, State state) {
		ModifierLayer<IAnimation> layer = LAYERS.get(uuid);
		if (layer != null && state.clip != null) {
			PlayerAnimationTransitions.clear(
					layer, PlayerAnimationTransitions.QUICK_TICKS);
		}
		state.clip = null;
		state.animation = null;
	}

	private static void disableImmediately(UUID uuid, State state) {
		ModifierLayer<IAnimation> layer = LAYERS.get(uuid);
		if (layer != null) {
			layer.setAnimation(null);
		}
		state.clip = null;
		state.animation = null;
		state.initialized = false;
		state.wasAirborne = false;
		state.fallBackUntil = 0L;
	}

	public static void clear(UUID uuid) {
		State state = STATES.remove(uuid);
		ModifierLayer<IAnimation> layer = LAYERS.remove(uuid);
		ModifierLayer<IAnimation> previewLayer =
				PREVIEW_LAYERS.remove(uuid);
		if (layer != null) {
			layer.setAnimation(null);
		}
		if (previewLayer != null) {
			previewLayer.setAnimation(null);
		}
		FIXED_IDLE_PREVIEWS.remove(uuid);
		if (state != null) {
			state.clip = null;
			state.animation = null;
		}
	}

	public static void clearAll() {
		for (ModifierLayer<IAnimation> layer : LAYERS.values()) {
			layer.setAnimation(null);
		}
		for (ModifierLayer<IAnimation> layer : PREVIEW_LAYERS.values()) {
			layer.setAnimation(null);
		}
		LAYERS.clear();
		PREVIEW_LAYERS.clear();
		STATES.clear();
		FIXED_IDLE_PREVIEWS.clear();
		fixedPreviewEntityId = -1;
	}

	private static final class FixedFirstFrame implements IAnimation {
		private final IAnimation animation;

		private FixedFirstFrame(IAnimation animation) {
			this.animation = animation;
		}

		@Override
		public void tick() {
			// Keep the authored zero-time pose exactly fixed for the preview.
		}

		@Override
		public boolean isActive() {
			return true;
		}

		@Override
		public Vec3f get3DTransform(String part, TransformType type,
				float tickDelta, Vec3f fallback) {
			return animation.get3DTransform(part, type, 0.0F, fallback);
		}

		@Override
		public void setupAnim(float tickDelta) {
			animation.setupAnim(0.0F);
		}

		@Override
		public FirstPersonMode getFirstPersonMode(float tickDelta) {
			return FirstPersonMode.NONE;
		}

		@Override
		public FirstPersonConfiguration getFirstPersonConfiguration(
				float tickDelta) {
			return new FirstPersonConfiguration(false, false, false, false);
		}
	}

	private static final class LocomotionAnimation implements IAnimation {
		private final IAnimation animation;
		private final Set<String> allowedParts;
		private volatile Set<String> suppressedParts;
		private boolean running = true;

		private LocomotionAnimation(IAnimation animation,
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
		public Vec3f get3DTransform(String part, TransformType type,
				float tickDelta, Vec3f fallback) {
			if (!allowedParts.contains(part)) {
				return fallback;
			}
			if ("head".equals(part)) {
				return type == TransformType.POSITION
						? animation.get3DTransform(part, type, tickDelta,
								fallback)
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
			return animation instanceof KeyframeAnimationPlayer player
					? player.getCurrentTick() : 0;
		}

		private int lengthTicks() {
			return animation instanceof KeyframeAnimationPlayer player
					? player.getData().endTick : 1;
		}

		@Override
		public FirstPersonMode getFirstPersonMode(float tickDelta) {
			return FirstPersonMode.NONE;
		}

		@Override
		public FirstPersonConfiguration getFirstPersonConfiguration(
				float tickDelta) {
			return new FirstPersonConfiguration(false, false, false, false);
		}
	}

	private PlayerLocomotionAnimation() {
	}
}
