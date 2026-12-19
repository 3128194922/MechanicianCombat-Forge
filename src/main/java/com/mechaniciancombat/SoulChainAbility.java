package com.mechaniciancombat;

import com.mechaniciancombat.item.ArmorPartItem;
import com.mechaniciancombat.item.ArmorUpgradeData;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** C3 soul-chain damage propagation, movement bind, and visual event dispatch. */
public final class SoulChainAbility {
	private static final double LINK_DIAMETER = 10.0D;
	private static final double LINK_RADIUS = LINK_DIAMETER * 0.5D;
	private static final double LINK_CHANCE = 0.40D;
	private static final float SECONDARY_DAMAGE = 0.70F;
	private static final float TERTIARY_DAMAGE = 0.50F;
	private static final float MINIMUM_DAMAGE_FACTOR = 0.50F;
	private static final float PAIN_LINK_MINIMUM_FACTOR = 0.30F;
	private static final int NORMAL_MAX_TARGETS = 3;
	private static final int PAIN_LINK_MAX_TARGETS = 5;
	private static final int MARKED_MAX_TARGETS = 6;
	private static final int BASE_EFFECT_TICKS = 30;
	private static final int SOUL_BIND_HOLD_TICKS = 60;
	private static final int SOUL_BIND_FADE_TICKS = 20;
	private static final int SOUL_BIND_EFFECT_TICKS =
			SOUL_BIND_HOLD_TICKS + SOUL_BIND_FADE_TICKS;
	private static final int SOUL_BIND_DURATION_TICKS = 60;
	private static final double SOUL_BIND_SPEED_PENALTY = -0.80D;
	private static final UUID SOUL_BIND_MODIFIER_ID =
			com.mechaniciancombat.util.AttributeIds.uuid(
					TkGun.id("soul_bind_slow"));
	private static final Map<UUID, BoundTarget> BOUND_TARGETS = new HashMap<>();
	private static boolean resolving;

	private record BoundTarget(ServerLevel world, UUID entityId, long expiresAt) {
	}

	private SoulChainAbility() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register(
				SoulChainAbility::afterDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) ->
				BOUND_TARGETS.remove(entity.getUUID()));
		ServerTickEvents.END_SERVER_TICK.register(
				SoulChainAbility::tickBoundTargets);
		ServerLifecycleEvents.SERVER_STOPPED.register(
				server -> BOUND_TARGETS.clear());
	}

	private static void afterDamage(LivingEntity target, DamageSource source,
									float baseDamage, float damageTaken,
									boolean blocked) {
		if (resolving || blocked || damageTaken <= 0.0F
				|| !(source.getEntity() instanceof ServerPlayer player)) {
			return;
		}
		boolean marked = SoulAnchorMarks.isMarked(target);
		if (!ArmorUpgradeData.hasSuitPart(player, ArmorPartItem.Kind.C3)
				|| !marked
						&& player.getRandom().nextDouble() >= LINK_CHANCE) {
			return;
		}
		executeChain(player, target, damageTaken, marked, false);
	}

	/**
	 * Triggered by Soul Vortex when re-hooking an already-marked entity:
	 * forces maximum chain links regardless of RNG and returns all linked targets
	 * (including {@code primaryTarget}) for simultaneous pull.
	 */
	public static List<LivingEntity> triggerVortexMaxChain(
			ServerPlayer player, LivingEntity primaryTarget) {
		if (player == null || primaryTarget == null
				|| !primaryTarget.isAlive()
				|| !ArmorUpgradeData.hasSuitPart(player, ArmorPartItem.Kind.C3)) {
			return primaryTarget == null ? List.of() : List.of(primaryTarget);
		}
		float baseDamage = Math.max(2.0F, (float) player.getAttributeValue(
				Attributes.ATTACK_DAMAGE));
		List<LivingEntity> linked = executeChain(
				player, primaryTarget, baseDamage, true, true);
		return linked.isEmpty() ? List.of(primaryTarget) : linked;
	}

	private static List<LivingEntity> executeChain(ServerPlayer player,
												   LivingEntity target,
												   float baseDamage,
												   boolean marked,
												   boolean forceMax) {
		if (!(target.level() instanceof ServerLevel world)) {
			return List.of();
		}
		boolean painLink = ArmorUpgradeData.hasBinderPainLink(player);
		boolean soulBind = ArmorUpgradeData.hasBinderSoulBind(player);
		double radius = (marked || forceMax) ? LINK_RADIUS * 2.0D : LINK_RADIUS;
		int maxTargets = forceMax
				? Math.max(MARKED_MAX_TARGETS, PAIN_LINK_MAX_TARGETS)
				: marked
						? MARKED_MAX_TARGETS
						: painLink ? PAIN_LINK_MAX_TARGETS : NORMAL_MAX_TARGETS;
		List<LivingEntity> targets = new ArrayList<>(maxTargets);
		List<java.util.UUID> excluded = new ArrayList<>(maxTargets + 1);
		targets.add(target);
		excluded.add(target.getUUID());
		excluded.add(player.getUUID());
		LivingEntity current = target;
		while (targets.size() < maxTargets) {
			LivingEntity next = nearest(world, current, player,
					excluded, radius);
			if (next == null) {
				break;
			}
			targets.add(next);
			excluded.add(next.getUUID());
			current = next;
		}
		if (targets.size() < 2) {
			if (soulBind && forceMax) {
				applySoulBind(target, world.getGameTime() + SOUL_BIND_DURATION_TICKS);
			}
			return targets;
		}

		resolving = true;
		try {
			for (int index = 1; index < targets.size(); index++) {
				float factor;
				if (painLink) {
					factor = Math.max(PAIN_LINK_MINIMUM_FACTOR,
							0.70F - 0.10F * (index - 1));
				} else if (marked) {
					factor = Math.max(MINIMUM_DAMAGE_FACTOR,
							0.70F - 0.10F * (index - 1));
				} else {
					factor = index == 1 ? SECONDARY_DAMAGE : TERTIARY_DAMAGE;
				}
				targets.get(index).hurt(
						player.damageSources().playerAttack(player),
						baseDamage * factor);
			}
		} finally {
			resolving = false;
		}

		if (soulBind) {
			long bindUntil = world.getGameTime() + SOUL_BIND_DURATION_TICKS;
			for (LivingEntity linked : targets) {
				if (linked.isAlive()) {
					applySoulBind(linked, bindUntil);
				}
			}
		}

		int effectTicks = soulBind ? SOUL_BIND_EFFECT_TICKS : BASE_EFFECT_TICKS;
		List<com.mechaniciancombat.net.SoulChainPayload.ChainNode> points =
				new ArrayList<>(targets.size());
		for (LivingEntity linked : targets) {
			Vec3 point = effectPoint(linked);
			points.add(new com.mechaniciancombat.net.SoulChainPayload.ChainNode(
					linked.getId(), point.x, point.y, point.z));
		}
		com.mechaniciancombat.net.SoulChainPayload payload =
				new com.mechaniciancombat.net.SoulChainPayload(
						List.copyOf(points), effectTicks);
		for (ServerPlayer viewer : world.getServer().getPlayerList().getPlayers()) {
			if (viewer.distanceToSqr(target.position())
					<= 64.0D * 64.0D) {
				ModNetwork.send(viewer, payload);
			}
		}
		return targets;
	}

	private static void applySoulBind(LivingEntity target, long expiresAt) {
		if (target == null || !target.isAlive()
				|| !(target.level() instanceof ServerLevel world)) {
			return;
		}
		BOUND_TARGETS.put(target.getUUID(),
				new BoundTarget(world, target.getUUID(), expiresAt));
		target.addEffect(new MobEffectInstance(
				MobEffects.MOVEMENT_SLOWDOWN, SOUL_BIND_DURATION_TICKS, 3,
				true, true, true));
		syncBindSpeedModifier(target, true);
	}

	private static void tickBoundTargets(MinecraftServer server) {
		if (BOUND_TARGETS.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, BoundTarget>> iterator =
				BOUND_TARGETS.entrySet().iterator();
		while (iterator.hasNext()) {
			BoundTarget entry = iterator.next().getValue();
			Entity entity = entry.world().getEntity(entry.entityId());
			if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
				iterator.remove();
				continue;
			}
			long now = entry.world().getGameTime();
			if (now >= entry.expiresAt()) {
				syncBindSpeedModifier(living, false);
				iterator.remove();
				continue;
			}
			syncBindSpeedModifier(living, true);
			Vec3 velocity = living.getDeltaMovement();
			double horizSq = velocity.x * velocity.x + velocity.z * velocity.z;
			if (horizSq > 0.0025D) {
				living.setDeltaMovement(velocity.x * 0.35D, velocity.y,
						velocity.z * 0.35D);
				living.hurtMarked = true;
			}
		}
	}

	private static void syncBindSpeedModifier(LivingEntity entity,
			boolean bound) {
		AttributeInstance attr = entity.getAttribute(
				Attributes.MOVEMENT_SPEED);
		if (attr == null) {
			return;
		}
		boolean has = attr.getModifier(SOUL_BIND_MODIFIER_ID) != null;
		if (bound && !has) {
			attr.addTransientModifier(new AttributeModifier(
					SOUL_BIND_MODIFIER_ID, "soul_bind_slow",
					SOUL_BIND_SPEED_PENALTY,
					AttributeModifier.Operation.MULTIPLY_TOTAL));
		} else if (!bound && has) {
			attr.removeModifier(SOUL_BIND_MODIFIER_ID);
		}
	}

	private static LivingEntity nearest(ServerLevel world, LivingEntity center,
										ServerPlayer owner,
										List<java.util.UUID> excluded,
										double radius) {
		Vec3 position = center.position();
		AABB bounds = new AABB(
				position.x - radius,
				position.y - radius,
				position.z - radius,
				position.x + radius,
				position.y + radius,
				position.z + radius);
		return world.getEntitiesOfClass(LivingEntity.class, bounds, entity ->
						entity != owner
								&& entity.isAlive()
								&& entity.isPickable()
								&& entity.distanceToSqr(position)
										<= radius * radius
								&& !excluded.contains(entity.getUUID())
								&& CombatTargeting.isTargetable(entity))
				.stream()
				.min(Comparator.comparingDouble(entity ->
						entity.distanceToSqr(position)))
				.orElse(null);
	}

	private static Vec3 effectPoint(Entity entity) {
		return new Vec3(entity.getX(),
				entity.getY() + entity.getBbHeight() * 0.55D,
				entity.getZ());
	}
}
