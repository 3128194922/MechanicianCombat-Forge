package com.mechaniciancombat;

import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.BackpackAmmoData;
import com.mechaniciancombat.item.BackpackLauncherRules;
import com.mechaniciancombat.mixin.TridentEntityAccessor;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Manages vanilla tridents deployed by the Gunner shoulder auto-turret as
 * persistent floating drones:
 * <ul>
 *   <li>{@link Phase#ORBIT}: continuously orbits the owner while turret is active
 *       (including during depleted charge cooldown).</li>
 *   <li>{@link Phase#STRIKE}: high-speed homing dash that damages the locked target
 *       and slashes blocking hostiles along the single strike path.</li>
 *   <li>{@link Phase#LOITER}: hovers/circles near the target after impact instead of
 *       returning to the backpack, ready for the next strike window.</li>
 *   <li>{@link Phase#RETURN}: recalls smoothly to the owner and returns the exact
 *       trident stack to backpack storage (or inventory) on deactivate, unequip,
 *       disconnect, or low-durability protection ({@code <= 1} remaining).</li>
 * </ul>
 */
public final class FloatingTridentService {
	public static final String FLOATING_TRIDENT_TAG =
			"mechaniciancombat_floating_trident";

	private enum Phase {
		ORBIT,
		STRIKE,
		LOITER,
		RETURN
	}

	private static final double ORBIT_RADIUS = 3.6D;
	private static final double ORBIT_ANGULAR_SPEED = Math.toRadians(3.5D);
	private static final double ORBIT_BOB_AMPLITUDE = 0.12D;
	private static final double LOITER_RADIUS = 2.4D;
	private static final double LOITER_ANGULAR_SPEED = Math.toRadians(5.0D);
	private static final double STRIKE_BASE_SPEED = 2.5D;
	private static final double STRIKE_TURN_RADIANS = 0.34D;
	private static final long STRIKE_MAX_TICKS = 24L;
	private static final long MIN_LOITER_TICKS = 8L;
	private static final long MIN_CHAIN_LOITER_TICKS = 4L;
	private static final long LOITER_GRACE_TICKS = 30L;
	private static final double CHAIN_CLOSE_DISTANCE_SQ = 6.0D * 6.0D;
	private static final long RETURN_MAX_TICKS = 20L;
	private static final double RETURN_SNAP_DISTANCE_SQ = 1.5D * 1.5D;
	private static final float BASE_TRIDENT_DAMAGE = 8.0F;

	private static final class FloatingState {
		final UUID ownerUuid;
		ServerLevel world;
		UUID entityUuid;
		final ItemStack tridentStack;
		Phase phase = Phase.ORBIT;
		double orbitAngle;
		int targetEntityId = -1;
		long strikeStartedAt;
		long loiterUntil;
		long loiterGraceUntil;
		long returnStartedAt;
		Vec3 loiterAnchor = Vec3.ZERO;
		Vec3 lastPos = Vec3.ZERO;
		final Set<UUID> hitThisStrike = new HashSet<>();
		boolean struckAnyThisStrike;
		boolean reachedTarget;

		FloatingState(UUID ownerUuid, ServerLevel world, ItemStack tridentStack) {
			this.ownerUuid = ownerUuid;
			this.world = world;
			this.tridentStack = tridentStack;
		}
	}

	private static final Map<UUID, FloatingState> ACTIVE = new HashMap<>();

	private FloatingTridentService() {
	}

	public static boolean isFloatingTrident(Entity entity) {
		return entity != null
				&& entity.getTags().contains(FLOATING_TRIDENT_TAG);
	}

	public static boolean hasActive(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		FloatingState state = ACTIVE.get(player.getUUID());
		return state != null && state.phase != Phase.RETURN;
	}

	public static boolean isDeployedOrReturning(ServerPlayer player) {
		return player != null && ACTIVE.containsKey(player.getUUID());
	}

	/**
	 * Returns true if the trident has more than 1 durability remaining
	 * (or is unbreakable/non-damageable).
	 */
	public static boolean hasSafeDurability(ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return false;
		}
		if (!stack.isDamageableItem()) {
			return true;
		}
		return stack.getMaxDamage() - stack.getDamageValue() > 1;
	}

	/**
	 * Ensures a vanilla trident from the shoulder ammo slot is deployed into
	 * floating orbit while the auto-turret is active.
	 */
	public static boolean ensureDeployed(ServerPlayer player, Vec3 spawnPos) {
		if (player == null || !player.isAlive()) {
			return false;
		}
		FloatingState existing = ACTIVE.get(player.getUUID());
		if (existing != null) {
			if (existing.phase == Phase.RETURN) {
				if (!hasSafeDurability(existing.tridentStack)) {
					return false;
				}
				existing.phase = Phase.ORBIT;
				existing.targetEntityId = -1;
			}
			return true;
		}
		ItemStack stored = BackpackAmmoData.stored(player);
		if (!BackpackLauncherRules.isTridentLike(stored)) {
			return false;
		}
		if (!hasSafeDurability(stored)) {
			return false;
		}
		ItemStack borrowed = stored.copyWithCount(1);
		if (!BackpackAmmoData.consumeOne(player)) {
			return false;
		}
		ServerLevel world = player.serverLevel();
		FloatingState state = new FloatingState(player.getUUID(), world, borrowed);
		state.orbitAngle = Math.toRadians(player.yBodyRot) + Math.PI * 0.5D;
		Vec3 initialPos = spawnPos != null ? spawnPos : orbitPosition(player, state.orbitAngle);
		if (!spawnTridentEntity(player, state, initialPos)) {
			// Failed to spawn: immediately return borrowed item so nothing is lost.
			returnStackToPlayer(player, borrowed);
			return false;
		}
		ACTIVE.put(player.getUUID(), state);
		world.playSound(null, initialPos.x, initialPos.y, initialPos.z,
				SoundEvents.TRIDENT_THROW,
				SoundSource.PLAYERS, 0.85F, 1.15F);
		return true;
	}

	/**
	 * Attempts to launch a strike at {@code target} from {@code ORBIT} or ready
	 * {@code LOITER}. Returns true only when a new strike is actually started.
	 */
	public static boolean tryStartStrike(ServerPlayer player,
			LivingEntity target, long now) {
		if (player == null || target == null || !target.isAlive()) {
			return false;
		}
		FloatingState state = ACTIVE.get(player.getUUID());
		if (state == null || state.phase == Phase.RETURN
				|| state.phase == Phase.STRIKE) {
			return false;
		}
		if (state.phase == Phase.LOITER && now < state.loiterUntil) {
			return false;
		}
		if (!hasSafeDurability(state.tridentStack)) {
			beginReturn(player, true);
			return false;
		}
		ThrownTrident entity = resolveOrRespawnEntity(player, state);
		if (entity == null) {
			return false;
		}
		Vec3 from = entity.position();
		Vec3 aim = target.getBoundingBox().getCenter().subtract(from);
		if (aim.lengthSqr() < 1.0E-6D) {
			aim = player.getLookAngle();
		} else {
			aim = aim.normalize();
		}
		double speed = STRIKE_BASE_SPEED * loyaltySpeedScale(state.world, state.tridentStack);
		state.phase = Phase.STRIKE;
		state.targetEntityId = target.getId();
		state.strikeStartedAt = now;
		state.lastPos = from;
		state.hitThisStrike.clear();
		state.struckAnyThisStrike = false;
		state.reachedTarget = false;
		entity.setSilent(false);
		double horiz = aim.horizontalDistance();
		float strikeYaw = (float) (Mth.atan2(aim.x, aim.z) * (180.0D / Math.PI));
		float strikePitch = (float) (Mth.atan2(aim.y, horiz) * (180.0D / Math.PI));
		entity.setYRot(strikeYaw);
		entity.setXRot(strikePitch);
		entity.yRotO = strikeYaw;
		entity.xRotO = strikePitch;
		entity.setDeltaMovement(aim.scale(speed));
		entity.hurtMarked = true;
		state.world.playSound(null, from.x, from.y, from.z,
				SoundEvents.TRIDENT_THROW,
				SoundSource.PLAYERS, 0.9F, 1.25F);
		return true;
	}

	/**
	 * Shifts a loitering trident's orbit anchor directly onto the radar's newly
	 * acquired target so killing low-HP mobs in a group chains seamlessly without
	 * flying back to the player between strikes.
	 */
	public static void syncActiveTarget(ServerPlayer player,
			LivingEntity target, long now) {
		if (player == null || target == null || !target.isAlive()
				|| !isWithinLoiterRange(player, target)) {
			return;
		}
		FloatingState state = ACTIVE.get(player.getUUID());
		if (state == null || state.phase != Phase.LOITER) {
			return;
		}
		Entity currentEntity = state.targetEntityId >= 0
				? state.world.getEntity(state.targetEntityId) : null;
		boolean currentAlive = currentEntity instanceof LivingEntity living
				&& living.isAlive() && !living.isSpectator()
				&& CombatTargeting.isTargetable(living);
		if (!currentAlive || state.targetEntityId != target.getId()) {
			state.targetEntityId = target.getId();
			Vec3 newCenter = target.getBoundingBox().getCenter();
			state.loiterAnchor = newCenter;
			state.loiterGraceUntil = now + LOITER_GRACE_TICKS;
			if (state.lastPos != null
					&& state.lastPos.distanceToSqr(newCenter) <= CHAIN_CLOSE_DISTANCE_SQ) {
				state.loiterUntil = Math.min(state.loiterUntil, now + MIN_CHAIN_LOITER_TICKS);
			}
		}
	}

	/**
	 * Pulls the trident back to player orbit during depleted cooldown (Option A).
	 */
	public static void enterCooldownOrbit(ServerPlayer player) {
		if (player == null) {
			return;
		}
		FloatingState state = ACTIVE.get(player.getUUID());
		if (state == null) {
			return;
		}
		if (state.phase == Phase.LOITER) {
			state.phase = Phase.ORBIT;
			state.targetEntityId = -1;
		}
	}

	/** Begins smooth flight back to the owner and returns the trident to storage. */
	public static void beginReturn(ServerPlayer player) {
		beginReturn(player, false);
	}

	private static void beginReturn(ServerPlayer player, boolean lowDurabilityNotice) {
		if (player == null) {
			return;
		}
		FloatingState state = ACTIVE.get(player.getUUID());
		if (state == null || state.phase == Phase.RETURN) {
			return;
		}
		state.phase = Phase.RETURN;
		state.targetEntityId = -1;
		state.returnStartedAt = player.serverLevel().getGameTime();
		if (state.world != null && state.entityUuid != null) {
			Entity found = state.world.getEntity(state.entityUuid);
			if (found instanceof ThrownTrident trident && trident.isAlive()) {
				trident.setSilent(false);
				state.lastPos = trident.position();
			}
		}
		if (lowDurabilityNotice) {
			player.displayClientMessage(
					Component.literal("§e[肩炮] 三叉戟耐久不足，已自动收回保护"),
					true);
		}
	}

	/** Immediately discards entity and restores the trident stack to the player. */
	public static void forceReturnNow(ServerPlayer player) {
		if (player == null) {
			return;
		}
		FloatingState state = ACTIVE.remove(player.getUUID());
		if (state == null) {
			return;
		}
		discardEntity(state);
		returnStackToPlayer(player, state.tridentStack);
	}

	/** Server-stop safeguard: returns every deployed trident before shutdown. */
	public static void forceReturnAll(MinecraftServer server) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		for (FloatingState state : ACTIVE.values()) {
			discardEntity(state);
			if (server != null) {
				ServerPlayer owner = server.getPlayerList()
						.getPlayer(state.ownerUuid);
				if (owner != null) {
					returnStackToPlayer(owner, state.tridentStack);
				}
			}
		}
		ACTIVE.clear();
	}

	/** Advances all floating tridents each server tick. */
	public static void tick(MinecraftServer server) {
		if (server == null || ACTIVE.isEmpty()) {
			return;
		}
		Iterator<Map.Entry<UUID, FloatingState>> it = ACTIVE.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<UUID, FloatingState> entry = it.next();
			FloatingState state = entry.getValue();
			ServerPlayer player = server.getPlayerList()
					.getPlayer(state.ownerUuid);
			if (player == null || player.isRemoved()) {
				discardEntity(state);
				it.remove();
				continue;
			}
			if (!player.isAlive()) {
				discardEntity(state);
				it.remove();
				returnStackToPlayer(player, state.tridentStack);
				continue;
			}
			ServerLevel playerWorld = player.serverLevel();
			long now = playerWorld.getGameTime();

			// Handle cross-dimension travel cleanly.
			if (state.world != playerWorld) {
				discardEntity(state);
				state.world = playerWorld;
				state.entityUuid = null;
				if (state.phase == Phase.RETURN) {
					it.remove();
					returnStackToPlayer(player, state.tridentStack);
					continue;
				}
				state.phase = Phase.ORBIT;
				state.targetEntityId = -1;
				if (!spawnTridentEntity(player, state, orbitPosition(player, state.orbitAngle))) {
					it.remove();
					returnStackToPlayer(player, state.tridentStack);
					continue;
				}
			}

			ThrownTrident trident = resolveOrRespawnEntity(player, state);
			if (trident == null) {
				it.remove();
				returnStackToPlayer(player, state.tridentStack);
				continue;
			}

			// Keep vanilla trident pickup/collision disabled every tick.
			trident.setNoPhysics(true);
			trident.setNoGravity(true);
			trident.pickup = AbstractArrow.Pickup.DISALLOWED;
			((TridentEntityAccessor) (Object) trident).mechaniciancombat$setDealtDamage(false);
			boolean verticalIdle = state.phase == Phase.ORBIT;
			if (trident.isSilent() != verticalIdle) {
				trident.setSilent(verticalIdle);
			}

			switch (state.phase) {
				case ORBIT -> tickOrbit(player, state, trident);
				case STRIKE -> tickStrike(player, state, trident, now);
				case LOITER -> tickLoiter(player, state, trident, now);
				case RETURN -> {
					if (tickReturn(player, state, trident, now)) {
						discardEntity(state);
						it.remove();
						returnStackToPlayer(player, state.tridentStack);
					}
				}
			}
		}
	}

	private static void tickOrbit(ServerPlayer player,
			FloatingState state, ThrownTrident trident) {
		double scale = loyaltySpeedScale(state.world, state.tridentStack);
		state.orbitAngle = (state.orbitAngle + ORBIT_ANGULAR_SPEED * scale)
				% (Math.PI * 2.0D);
		Vec3 desired = orbitPosition(player, state.orbitAngle);
		Vec3 current = trident.position();
		if (current.distanceToSqr(desired) > 24.0D * 24.0D) {
			trident.moveTo(desired.x, desired.y, desired.z,
					trident.getYRot(), trident.getXRot());
			trident.setDeltaMovement(Vec3.ZERO);
			trident.hurtMarked = true;
			state.lastPos = desired;
			return;
		}
		Vec3 move = desired.subtract(current).scale(0.55D);
		double len = move.length();
		if (len > 2.2D) {
			move = move.scale(2.2D / len);
		}
		trident.setDeltaMovement(move);
		trident.hurtMarked = true;
		state.lastPos = current;
	}

	private static void tickStrike(ServerPlayer player,
			FloatingState state, ThrownTrident trident, long now) {
		Vec3 from = state.lastPos;
		Vec3 to = trident.position();
		if (from.distanceToSqr(to) < 1.0E-6D) {
			from = to.subtract(trident.getDeltaMovement());
		}

		// Sweep path and damage blocking hostiles + locked target (once each per strike).
		AABB search = new AABB(from, to).inflate(0.85D);
		for (LivingEntity candidate : state.world.getEntitiesOfClass(
				LivingEntity.class, search,
				e -> e != player && e.isAlive() && !e.isSpectator()
						&& e.isPickable() && e.isAttackable()
						&& CombatTargeting.isTargetable(e)
						&& !CombatTargeting.isFriendlyTo(e, player)
						&& !state.hitThisStrike.contains(e.getUUID()))) {
			AABB expanded = candidate.getBoundingBox().inflate(0.35D);
			boolean hit = expanded.contains(from)
					|| expanded.contains(to)
					|| expanded.clip(from, to).isPresent();
			if (!hit) {
				continue;
			}
			state.hitThisStrike.add(candidate.getUUID());
			if (applyStrikeDamage(state.world, player, trident, state, candidate)) {
				state.struckAnyThisStrike = true;
			}
			if (candidate.getId() == state.targetEntityId) {
				state.reachedTarget = true;
			}
		}

		Entity targetEntity = state.targetEntityId >= 0
				? state.world.getEntity(state.targetEntityId) : null;
		LivingEntity target = targetEntity instanceof LivingEntity living
				&& living.isAlive() && !living.isSpectator()
				&& CombatTargeting.isTargetable(living) ? living : null;

		boolean timedOut = now - state.strikeStartedAt >= STRIKE_MAX_TICKS;
		if (state.reachedTarget || timedOut || target == null) {
			finishStrike(player, state, target, trident, now);
			state.lastPos = to;
			return;
		}

		// Homing steer toward target center.
		double scale = loyaltySpeedScale(state.world, state.tridentStack);
		double speed = STRIKE_BASE_SPEED * scale;
		Vec3 vel = trident.getDeltaMovement();
		Vec3 currentDir = vel.lengthSqr() > 1.0E-6D
				? vel.normalize()
				: target.getBoundingBox().getCenter().subtract(to).normalize();
		Vec3 desiredDir = target.getBoundingBox().getCenter().subtract(to);
		if (desiredDir.lengthSqr() > 1.0E-6D) {
			desiredDir = desiredDir.normalize();
			Vec3 steered = rotateTowards(currentDir, desiredDir,
					STRIKE_TURN_RADIANS * scale);
			trident.setDeltaMovement(steered.scale(speed));
			trident.hurtMarked = true;
		}
		state.lastPos = to;
	}

	private static void finishStrike(ServerPlayer player,
			FloatingState state, LivingEntity target, ThrownTrident trident, long now) {
		if (state.struckAnyThisStrike && !player.getAbilities().instabuild) {
			consumeOneDurabilitySafely(state.world, state.tridentStack);
			if (!hasSafeDurability(state.tridentStack)) {
				beginReturn(player, true);
				return;
			}
		}
		// Dampen post-impact velocity so killing a mob does not overshoot far away.
		trident.setDeltaMovement(trident.getDeltaMovement().scale(0.35D));
		trident.hurtMarked = true;
		boolean targetAlive = target != null && target.isAlive()
				&& isWithinLoiterRange(player, target);
		Vec3 anchor = targetAlive
				? target.getBoundingBox().getCenter()
				: (target != null ? target.getBoundingBox().getCenter() : trident.position());
		if (isPositionWithinLoiterRange(player, anchor)) {
			state.phase = Phase.LOITER;
			state.loiterAnchor = anchor;
			state.loiterGraceUntil = now + LOITER_GRACE_TICKS;
			if (!targetAlive) {
				state.targetEntityId = -1;
			}
			long interval = ArmorUpgradeData.gunnerFireIntervalTicks(player);
			state.loiterUntil = now + Math.max(MIN_LOITER_TICKS, interval - 2L);
			Vec3 rel = trident.position().subtract(anchor);
			if (rel.horizontalDistanceSqr() > 1.0E-4D) {
				state.orbitAngle = Math.atan2(rel.z, rel.x);
			}
		} else {
			state.phase = Phase.ORBIT;
			state.targetEntityId = -1;
		}
	}

	private static void tickLoiter(ServerPlayer player,
			FloatingState state, ThrownTrident trident, long now) {
		Entity targetEntity = state.targetEntityId >= 0
				? state.world.getEntity(state.targetEntityId) : null;
		LivingEntity target = targetEntity instanceof LivingEntity living
				&& living.isAlive() && !living.isSpectator()
				&& CombatTargeting.isTargetable(living) ? living : null;
		if (target != null && isWithinLoiterRange(player, target)) {
			state.loiterAnchor = target.getBoundingBox().getCenter();
			state.loiterGraceUntil = now + LOITER_GRACE_TICKS;
		} else {
			state.targetEntityId = -1;
			if (now >= state.loiterGraceUntil
					|| !isPositionWithinLoiterRange(player, state.loiterAnchor)) {
				state.phase = Phase.ORBIT;
				tickOrbit(player, state, trident);
				return;
			}
		}
		double scale = loyaltySpeedScale(state.world, state.tridentStack);
		state.orbitAngle = (state.orbitAngle + LOITER_ANGULAR_SPEED * scale)
				% (Math.PI * 2.0D);
		Vec3 center = state.loiterAnchor.add(0.0D, 0.35D, 0.0D);
		double bob = Math.sin(state.orbitAngle * 2.0D) * 0.14D;
		Vec3 desired = new Vec3(
				center.x + Math.cos(state.orbitAngle) * LOITER_RADIUS,
				center.y + bob,
				center.z + Math.sin(state.orbitAngle) * LOITER_RADIUS);
		Vec3 current = trident.position();
		Vec3 move = desired.subtract(current).scale(0.38D);
		double len = move.length();
		if (len > 1.6D) {
			move = move.scale(1.6D / len);
		}
		trident.setDeltaMovement(move);
		trident.hurtMarked = true;
		state.lastPos = current;
	}

	private static boolean tickReturn(ServerPlayer player,
			FloatingState state, ThrownTrident trident, long now) {
		Vec3 goal = player.getEyePosition().subtract(0.0D, 0.2D, 0.0D);
		Vec3 current = trident.position();
		double distSq = current.distanceToSqr(goal);
		if (distSq <= RETURN_SNAP_DISTANCE_SQ
				|| passedThroughGoal(state.lastPos, current, goal, RETURN_SNAP_DISTANCE_SQ)
				|| now - state.returnStartedAt >= RETURN_MAX_TICKS) {
			state.world.playSound(null, goal.x, goal.y, goal.z,
					SoundEvents.TRIDENT_RETURN,
					SoundSource.PLAYERS, 0.75F, 1.1F);
			return true;
		}
		double dist = Math.sqrt(distSq);
		double maxSpeed = 2.4D * loyaltySpeedScale(state.world, state.tridentStack);
		// Cap single-tick step to remaining distance so the trident never overshoots
		// and oscillates back and forth across the player.
		double step = Math.min(maxSpeed, dist);
		Vec3 dir = goal.subtract(current).scale(1.0D / dist);
		trident.setDeltaMovement(dir.scale(step));
		trident.hurtMarked = true;
		state.lastPos = current;
		return false;
	}

	private static boolean passedThroughGoal(Vec3 from, Vec3 to, Vec3 goal,
			double thresholdSq) {
		if (from == null || to == null) {
			return false;
		}
		Vec3 seg = to.subtract(from);
		double lenSq = seg.lengthSqr();
		if (lenSq < 1.0E-8D) {
			return false;
		}
		double t = Mth.clamp(goal.subtract(from).dot(seg) / lenSq, 0.0D, 1.0D);
		Vec3 closest = from.add(seg.scale(t));
		return closest.distanceToSqr(goal) <= thresholdSq;
	}

	private static boolean applyStrikeDamage(ServerLevel world,
			ServerPlayer player, ThrownTrident trident,
			FloatingState state, LivingEntity target) {
		DamageSource source = world.damageSources().trident(trident, player);
		float damage = BASE_TRIDENT_DAMAGE + EnchantmentHelper.getDamageBonus(
				state.tridentStack, target.getMobType());
		boolean damaged = target.hurt(source, damage);
		if (!damaged) {
			return false;
		}
		Vec3 impact = target.getBoundingBox().getCenter();
		world.playSound(null, impact.x, impact.y, impact.z,
				SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 1.0F, 1.0F);
		world.sendParticles(ParticleTypes.CRIT,
				impact.x, impact.y, impact.z, 8, 0.25D, 0.25D, 0.25D, 0.12D);
		TkGunServer.sendHitConfirmation(player, true,
				SoundEvents.TRIDENT_HIT.getLocation(), 1.0F, 1.0F);
		applyChannelingIfEligible(world, state.tridentStack, target);
		return true;
	}

	private static void applyChannelingIfEligible(ServerLevel world,
			ItemStack stack, LivingEntity target) {
		if (!world.isThundering()) {
			return;
		}
		if (enchantLevel(world, stack, Enchantments.CHANNELING) <= 0) {
			return;
		}
		BlockPos pos = target.blockPosition();
		if (!world.canSeeSkyFromBelowWater(pos)) {
			return;
		}
		LightningBolt lightning = EntityType.LIGHTNING_BOLT.create(world);
		if (lightning != null) {
			lightning.moveTo(
					pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
			world.addFreshEntity(lightning);
		}
		world.playSound(null, pos, SoundEvents.TRIDENT_THUNDER,
				SoundSource.PLAYERS, 5.0F, 1.0F);
	}

	private static void consumeOneDurabilitySafely(ServerLevel world, ItemStack stack) {
		if (!stack.isDamageableItem()) {
			return;
		}
		int unbreaking = enchantLevel(world, stack, Enchantments.UNBREAKING);
		if (unbreaking > 0 && world.random.nextInt(unbreaking + 1) > 0) {
			return;
		}
		int maxSafeDamage = Math.max(0, stack.getMaxDamage() - 1);
		if (stack.getDamageValue() < maxSafeDamage) {
			stack.setDamageValue(stack.getDamageValue() + 1);
		}
	}

	private static double loyaltySpeedScale(ServerLevel world, ItemStack stack) {
		int loyalty = enchantLevel(world, stack, Enchantments.LOYALTY);
		return 1.0D + Math.max(0, loyalty) * 0.15D;
	}

	private static int enchantLevel(ServerLevel world, ItemStack stack,
			Enchantment enchantment) {
		return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack);
	}

	private static boolean isWithinLoiterRange(ServerPlayer player,
			LivingEntity target) {
		double range = Math.max(ArmorUpgradeData.gunnerRadarRange(player), 48.0D);
		return player.distanceToSqr(target) <= range * range;
	}

	private static boolean isPositionWithinLoiterRange(ServerPlayer player,
			Vec3 pos) {
		if (pos == null) {
			return false;
		}
		double range = Math.max(ArmorUpgradeData.gunnerRadarRange(player), 48.0D);
		return player.distanceToSqr(pos) <= range * range;
	}

	private static Vec3 orbitPosition(ServerPlayer player, double angle) {
		double centerY = player.getY() + player.getEyeHeight() - 0.15D;
		double bob = Math.sin(angle * 2.0D) * ORBIT_BOB_AMPLITUDE;
		return new Vec3(
				player.getX() + Math.cos(angle) * ORBIT_RADIUS,
				centerY + bob,
				player.getZ() + Math.sin(angle) * ORBIT_RADIUS);
	}

	private static boolean spawnTridentEntity(ServerPlayer player,
			FloatingState state, Vec3 pos) {
		ThrownTrident trident = new ThrownTrident(
				state.world, player, state.tridentStack.copyWithCount(1));
		trident.moveTo(pos.x, pos.y, pos.z,
				player.getYRot(), 90.0F);
		trident.xRotO = 90.0F;
		trident.setSilent(true);
		trident.setNoPhysics(true);
		trident.setNoGravity(true);
		trident.pickup = AbstractArrow.Pickup.DISALLOWED;
		trident.getEntityData().set(
				TridentEntityAccessor.mechaniciancombat$getLoyaltyData(), (byte) 0);
		trident.getEntityData().set(
				TridentEntityAccessor.mechaniciancombat$getEnchantedData(),
				state.tridentStack.hasFoil());
		((TridentEntityAccessor) (Object) trident).mechaniciancombat$setDealtDamage(false);
		trident.addTag(CombatTargeting.BACKPACK_PROJECTILE_TAG);
		trident.addTag(FLOATING_TRIDENT_TAG);
		if (!state.world.addFreshEntity(trident)) {
			return false;
		}
		state.entityUuid = trident.getUUID();
		state.lastPos = pos;
		return true;
	}

	private static ThrownTrident resolveOrRespawnEntity(ServerPlayer player,
			FloatingState state) {
		if (state.entityUuid != null) {
			Entity found = state.world.getEntity(state.entityUuid);
			if (found instanceof ThrownTrident trident && trident.isAlive()) {
				return trident;
			}
		}
		if (state.phase == Phase.RETURN) {
			return null;
		}
		Vec3 respawnPos = orbitPosition(player, state.orbitAngle);
		if (!spawnTridentEntity(player, state, respawnPos)) {
			return null;
		}
		Entity found = state.world.getEntity(state.entityUuid);
		return found instanceof ThrownTrident trident ? trident : null;
	}

	private static void discardEntity(FloatingState state) {
		if (state.world == null || state.entityUuid == null) {
			return;
		}
		Entity found = state.world.getEntity(state.entityUuid);
		if (found != null && !found.isRemoved()) {
			found.discard();
		}
		state.entityUuid = null;
	}

	private static void returnStackToPlayer(ServerPlayer player, ItemStack stack) {
		if (player == null || stack == null || stack.isEmpty()) {
			return;
		}
		ItemStack copy = stack.copy();
		if (BackpackAmmoData.storeIncoming(player, copy) && copy.isEmpty()) {
			return;
		}
		if (!copy.isEmpty()) {
			player.getInventory().placeItemBackInInventory(copy);
		}
	}

	private static Vec3 rotateTowards(Vec3 current, Vec3 target, double maxRadians) {
		double dot = Mth.clamp(current.dot(target), -1.0D, 1.0D);
		double angle = Math.acos(dot);
		if (angle <= maxRadians || angle < 1.0E-5D) {
			return target.normalize();
		}
		double sin = Math.sin(angle);
		if (Math.abs(sin) < 1.0E-6D) {
			return target.normalize();
		}
		double t = maxRadians / angle;
		double a = Math.sin((1.0D - t) * angle) / sin;
		double b = Math.sin(t * angle) / sin;
		return current.scale(a).add(target.normalize().scale(b)).normalize();
	}
}
