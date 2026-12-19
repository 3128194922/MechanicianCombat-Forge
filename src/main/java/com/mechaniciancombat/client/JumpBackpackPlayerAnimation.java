package com.mechaniciancombat.client;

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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** Native PlayerAnimator playback for the player jump backpack poses. */
public final class JumpBackpackPlayerAnimation {
	private static final int LAYER_PRIORITY = 25;
	private static final ResourceLocation JUMP_ANIMATION =
			TkGun.id("backpack_air_jump");
	private static final ResourceLocation FALLING_ANIMATION =
			TkGun.id("backpack_air_falling");
	/**
	 * Keyed by concrete player entity instance so a newly respawned client
	 * player never inherits a stale layer or active-clip entry from its
	 * previous (dead) entity sharing the same UUID.
	 */
	private static final Map<AbstractClientPlayer, ModifierLayer<IAnimation>> LAYERS =
			new WeakHashMap<>();
	private static final Map<AbstractClientPlayer, ResourceLocation> ACTIVE =
			new WeakHashMap<>();

	public static void register() {
		PlayerAnimationAccess.REGISTER_ANIMATION_EVENT.register((player, stack) -> {
			ModifierLayer<IAnimation> layer = new ModifierLayer<>();
			stack.addAnimLayer(LAYER_PRIORITY, layer);
			LAYERS.put(player, layer);
			ACTIVE.remove(player);
		});
	}

	public static void apply(AbstractClientPlayer player,
			JumpBackpackClientState.Phase phase) {
		if (player == null) {
			return;
		}
		if (!player.isAlive()) {
			clear(player);
			return;
		}
		ResourceLocation clip = switch (phase) {
			case READY_TO_FLY, FLYING ->
					JumpBackpackClientState.isFlyingBackward(player.getId())
							? FALLING_ANIMATION : JUMP_ANIMATION;
			case FALLING, HOVERING -> FALLING_ANIMATION;
			default -> null;
		};
		if (clip == null) {
			if (ACTIVE.remove(player) != null) {
				PlayerAnimationTransitions.clear(
						LAYERS.get(player),
						PlayerAnimationTransitions.QUICK_TICKS);
			}
			return;
		}
		if (clip.equals(ACTIVE.get(player))) {
			return;
		}
		ModifierLayer<IAnimation> layer = layerFor(player);
		if (layer == null) {
			TkGun.LOGGER.warn("[mechaniciancombat] PlayerAnimator layer unavailable for {}", player.getUUID());
			return;
		}
		KeyframeAnimation data = PlayerAnimationCompat.get(clip);
		if (data == null) {
			TkGun.LOGGER.warn("[mechaniciancombat] Missing PlayerAnimator animation {}", clip);
			return;
		}
		PlayerAnimationTransitions.play(layer,
				new HoldAnimation(player.getId(), clip,
						new KeyframeAnimationPlayer(data)),
				PlayerAnimationTransitions.QUICK_TICKS);
		ACTIVE.put(player, clip);
		TkGun.LOGGER.info("[mechaniciancombat] PlayerAnimator play {} for {}", clip, player.getUUID());
	}

	private static ModifierLayer<IAnimation> layerFor(
			AbstractClientPlayer player) {
		ModifierLayer<IAnimation> layer = LAYERS.get(player);
		if (layer != null) {
			return layer;
		}
		try {
			layer = new ModifierLayer<>();
			PlayerAnimationAccess.getPlayerAnimLayer(player)
					.addAnimLayer(LAYER_PRIORITY, layer);
			LAYERS.put(player, layer);
			return layer;
		} catch (RuntimeException exception) {
			return null;
		}
	}

	public static void clear(AbstractClientPlayer player) {
		if (player == null) {
			return;
		}
		ModifierLayer<IAnimation> layer = LAYERS.get(player);
		if (ACTIVE.remove(player) != null) {
			PlayerAnimationTransitions.clear(
					layer, PlayerAnimationTransitions.QUICK_TICKS);
		}
	}

	public static void clear(UUID uuid) {
		if (uuid == null) {
			return;
		}
		for (Map.Entry<AbstractClientPlayer, ModifierLayer<IAnimation>> entry
				: new HashSet<>(LAYERS.entrySet())) {
			AbstractClientPlayer player = entry.getKey();
			if (player != null && uuid.equals(player.getUUID())
					&& ACTIVE.remove(player) != null) {
				PlayerAnimationTransitions.clear(
						entry.getValue(), PlayerAnimationTransitions.QUICK_TICKS);
			}
		}
	}

	public static void clearAll() {
		// Only stop active animations without dropping LAYERS: on respawn,
		// REGISTER_ANIMATION_EVENT runs on the new ClientPlayerEntity before
		// TkGunClient's world-change clearSessionState runs, so clearing LAYERS
		// would discard the newly registered layer. WeakHashMap reclaims old
		// player instances automatically.
		for (ModifierLayer<IAnimation> layer : LAYERS.values()) {
			if (layer != null) {
				layer.setAnimation(null);
			}
		}
		ACTIVE.clear();
	}

	/**
	 * Keeps the final authored frame active after a one-shot clip reaches its
	 * end. PlayerAnimator's normal one-shot player deactivates at that point.
	 */
	private static final class HoldAnimation implements IAnimation {
		private final int playerId;
		private final ResourceLocation clip;
		private final KeyframeAnimationPlayer animation;
		private final Set<String> loggedParts = new HashSet<>();
		private boolean running = true;
		private int ageTicks;

		private HoldAnimation(int playerId, ResourceLocation clip,
				KeyframeAnimationPlayer animation) {
			this.playerId = playerId;
			this.clip = clip;
			this.animation = animation;
		}

		@Override
		public void tick() {
			if (running && animation.isActive()) {
				animation.tick();
				ageTicks++;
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
			Vec3f value = animation.get3DTransform(part, type, tickDelta, fallback);
			if ("body".equals(part) && type == TransformType.ROTATION) {
				float pitchOffset = JumpBackpackClientState.bodyPitchTiltRad(playerId);
				float rollOffset = JumpBackpackClientState.bodyRollTiltRad(playerId);
				if (Math.abs(pitchOffset) > 1.0E-4F || Math.abs(rollOffset) > 1.0E-4F) {
					value = new Vec3f(
							value.getX() + pitchOffset,
							value.getY(),
							value.getZ() + rollOffset);
				}
			}
			String diagnosticPart = part + ":" + type + ":" + ageTicks;
			if (Set.of("body", "torso", "leftArm", "rightArm",
					"head", "leftLeg", "rightLeg").contains(part)
					&& (ageTicks == 0 || ageTicks == 3 || ageTicks == 5)
					&& loggedParts.add(diagnosticPart)) {
				TkGun.LOGGER.info(
						"[mechaniciancombat] jump pose transform clip={} tick={} part={} type={} "
								+ "fallback=({},{},{}) result=({},{},{})",
						clip, ageTicks, part, type,
						fallback.getX(), fallback.getY(), fallback.getZ(),
						value.getX(), value.getY(), value.getZ());
			}
			return value;
		}

		@Override
		public void setupAnim(float tickDelta) {
			animation.setupAnim(tickDelta);
		}

		@Override
		public FirstPersonMode getFirstPersonMode(float tickDelta) {
			return animation.getFirstPersonMode(tickDelta);
		}

		@Override
		public FirstPersonConfiguration getFirstPersonConfiguration(float tickDelta) {
			return animation.getFirstPersonConfiguration(tickDelta);
		}
	}

	private JumpBackpackPlayerAnimation() {
	}
}
