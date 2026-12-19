package com.mechaniciancombat;

import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.net.SoulAnchorStatusPayload;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative 15-second Soul Anchor target mark. */
public final class SoulAnchorMarks {
	public static final int DURATION_TICKS = 15 * 20;
	public static final int COLOR = 0xA9FCEA;
	private static final Map<UUID, Mark> MARKS = new HashMap<>();

	private record Mark(ServerLevel world, UUID entityId, long expiresAt,
						boolean wasGlowing) {
	}

	private SoulAnchorMarks() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(SoulAnchorMarks::tick);
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source != null
					&& source.getEntity() instanceof ServerPlayer killer) {
				propagateOnKill(entity, killer);
			} else {
				MARKS.remove(entity.getUUID());
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> MARKS.clear());
	}

	/**
	 * Soul Vortex passive: killing a marked target spreads the 15s anchor mark
	 * to all hostile entities within a 10x10 horizontal box around the victim.
	 */
	public static void propagateOnKill(LivingEntity killed,
			ServerPlayer killer) {
		if (killed == null || killer == null) {
			return;
		}
		boolean wasMarked = isMarked(killed);
		MARKS.remove(killed.getUUID());
		if (!wasMarked || !ArmorUpgradeData.hasBinderSoulVortex(killer)
				|| !(killed.level() instanceof ServerLevel world)) {
			return;
		}
		Vec3 center = killed.getBoundingBox().getCenter();
		AABB area = new AABB(
				center.x - 5.0D, center.y - 5.0D, center.z - 5.0D,
				center.x + 5.0D, center.y + 5.0D, center.z + 5.0D);
		int spreadCount = 0;
		for (LivingEntity candidate : world.getEntitiesOfClass(
				LivingEntity.class, area,
				entity -> entity != killer && entity != killed
						&& entity.isAlive() && !entity.isSpectator()
						&& entity.isPickable()
						&& CombatTargeting.isTargetable(entity)
						&& !CombatTargeting.isFriendlyTo(entity, killer)
						&& isHostileTarget(entity))) {
			mark(candidate, killer);
			spreadCount++;
		}
		if (spreadCount > 0) {
			world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
					center.x, center.y, center.z,
					16, 1.8D, 0.6D, 1.8D, 0.04D);
			TkGunServer.playSound(killer, TkGun.SND_CHAIN, 0.85F, 1.35F);
		}
	}

	private static boolean isHostileTarget(LivingEntity entity) {
		return entity instanceof Enemy
				|| (entity instanceof NeutralMob angerable
						&& angerable.isAngry());
	}

	public static void mark(LivingEntity target, ServerPlayer owner) {
		if (target == null || owner == null || target.isRemoved()
				|| !target.isAlive()) {
			return;
		}
		ServerLevel world = (ServerLevel) target.level();
		long now = world.getGameTime();
		long expiresAt = now + DURATION_TICKS;
		Mark previous = MARKS.get(target.getUUID());
		boolean wasGlowing = previous != null
				? previous.wasGlowing()
				: (target.isCurrentlyGlowing() && !PlasmaBurnService.isBurning(target));
		MARKS.put(target.getUUID(), new Mark(
				world, target.getUUID(), expiresAt, wasGlowing));
		target.setGlowingTag(true);
		broadcast(world, target, new SoulAnchorStatusPayload(
				owner.getId(), target.getId(),
				SoulAnchorStatusPayload.GLOW_TARGET,
				DURATION_TICKS, COLOR));
	}

	public static boolean isMarked(LivingEntity entity) {
		if (entity == null) {
			return false;
		}
		Mark mark = MARKS.get(entity.getUUID());
		return mark != null
				&& mark.world() == entity.level()
				&& mark.expiresAt() > entity.level().getGameTime();
	}

	private static void tick(MinecraftServer server) {
		if (MARKS.isEmpty()) {
			return;
		}
		long now = server.overworld() == null
				? 0L : server.overworld().getGameTime();
		for (Mark mark : new ArrayList<>(MARKS.values())) {
			if (mark.expiresAt() > now) {
				continue;
			}
			MARKS.remove(mark.entityId());
			Entity entity = mark.world().getEntity(mark.entityId());
			if (!(entity instanceof LivingEntity living)) {
				continue;
			}
			if (PlasmaBurnService.isBurning(living)) {
				living.setGlowingTag(true);
				broadcast(mark.world(), living,
						new SoulAnchorStatusPayload(
								-1, living.getId(),
								SoulAnchorStatusPayload.GLOW_TARGET,
								PlasmaBurnService.remainingTicks(living),
								PlasmaBurnService.GLOW_COLOR));
				continue;
			}
			if (!mark.wasGlowing()) {
				living.setGlowingTag(false);
			}
			broadcast(mark.world(), living,
					new SoulAnchorStatusPayload(
							-1, living.getId(),
							SoulAnchorStatusPayload.CLEAR_GLOW_TARGET,
							0, COLOR));
		}
	}

	private static void broadcast(ServerLevel world, Entity target,
								  SoulAnchorStatusPayload payload) {
		Vec3 center = target.getBoundingBox().getCenter();
		for (ServerPlayer viewer : world.getServer().getPlayerList().getPlayers()) {
			if (viewer.distanceToSqr(center) <= 64.0D * 64.0D) {
				ModNetwork.send(viewer, payload);
			}
		}
	}
}
