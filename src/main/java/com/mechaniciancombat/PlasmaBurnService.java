package com.mechaniciancombat;

import com.mechaniciancombat.net.SoulAnchorStatusPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative Plasma Burn state inflicted by Plasma Shells ({@code 电浆弹}):
 * <ul>
 *   <li>Periodic burn DoT (1.0 fire damage / second; never quenched by water or rain,
 *       only extinguishes naturally when its timer expires).</li>
 *   <li>Custom burning particles colored directly from {@code shot-sheet.png}'s
 *       4-color plasma palette ({@code #00E4FF}, {@code #6550F8}, {@code #A6F3FF},
 *       {@code #FFFFFF}) plus rising soul-fire tongues.</li>
 *   <li>Blue glow outline ({@code #00E4FF}) for the burn duration, cleanly
 *       restoring any overlapping Soul Anchor mark when burn ends.</li>
 * </ul>
 */
public final class PlasmaBurnService {
	public static final int DURATION_TICKS = 5 * 20;
	private static final int DAMAGE_INTERVAL_TICKS = 20;
	private static final float BURN_DAMAGE = 1.0F;
	private static final int PARTICLE_INTERVAL_TICKS = 2;
	/** Dominant electric cyan-blue from shot-sheet.png (#00E4FF). */
	public static final int GLOW_COLOR = 0x00E4FF;

	/** Exact 4-color palette sampled from shot-sheet.png. */
	private static final DustParticleOptions[] PLASMA_PALETTE = {
			new DustParticleOptions(new Vector3f(0.000F, 0.894F, 1.000F), 0.95F), // #00E4FF
			new DustParticleOptions(new Vector3f(0.396F, 0.314F, 0.973F), 0.90F), // #6550F8
			new DustParticleOptions(new Vector3f(0.651F, 0.953F, 1.000F), 0.80F), // #A6F3FF
			new DustParticleOptions(new Vector3f(1.000F, 1.000F, 1.000F), 0.70F)  // #FFFFFF
	};

	private static final Map<UUID, BurnEntry> BURNS = new HashMap<>();

	private static final class BurnEntry {
		final ServerLevel world;
		final UUID entityUuid;
		UUID ownerUuid;
		long expiresAt;
		long nextDamageAt;
		long nextParticleAt;
		final boolean wasGlowing;

		BurnEntry(ServerLevel world, UUID entityUuid, UUID ownerUuid,
				  long expiresAt, long nextDamageAt, long nextParticleAt,
				  boolean wasGlowing) {
			this.world = world;
			this.entityUuid = entityUuid;
			this.ownerUuid = ownerUuid;
			this.expiresAt = expiresAt;
			this.nextDamageAt = nextDamageAt;
			this.nextParticleAt = nextParticleAt;
			this.wasGlowing = wasGlowing;
		}
	}

	private PlasmaBurnService() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(PlasmaBurnService::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> BURNS.clear());
	}

	public static boolean isBurning(LivingEntity entity) {
		return remainingTicks(entity) > 0;
	}

	public static int remainingTicks(LivingEntity entity) {
		if (entity == null || !entity.isAlive() || entity.isRemoved()) {
			return 0;
		}
		BurnEntry entry = BURNS.get(entity.getUUID());
		if (entry == null || entry.world != entity.level()) {
			return 0;
		}
		long left = entry.expiresAt - entity.level().getGameTime();
		return left > 0L ? (int) Math.min(Integer.MAX_VALUE, left) : 0;
	}

	public static void ignite(LivingEntity target, ServerPlayer owner) {
		if (target == null || target.isRemoved() || !target.isAlive()
				|| !(target.level() instanceof ServerLevel world)) {
			return;
		}
		long now = world.getGameTime();
		long expiresAt = now + DURATION_TICKS;
		BurnEntry existing = BURNS.get(target.getUUID());
		if (existing != null && existing.world == world) {
			existing.ownerUuid = owner == null ? existing.ownerUuid : owner.getUUID();
			existing.expiresAt = expiresAt;
		} else {
			boolean wasGlowing = target.isCurrentlyGlowing() && !SoulAnchorMarks.isMarked(target);
			BURNS.put(target.getUUID(), new BurnEntry(
					world, target.getUUID(),
					owner == null ? null : owner.getUUID(),
					expiresAt, now + DAMAGE_INTERVAL_TICKS, now,
					wasGlowing));
		}
		target.setGlowingTag(true);
		int ownerId = owner == null ? -1 : owner.getId();
		broadcast(world, target, new SoulAnchorStatusPayload(
				ownerId, target.getId(),
				SoulAnchorStatusPayload.GLOW_TARGET,
				DURATION_TICKS, GLOW_COLOR));
		spawnImpactBurst(world, target);
	}

	private static void tick(MinecraftServer server) {
		if (BURNS.isEmpty()) {
			return;
		}
		for (BurnEntry entry : new ArrayList<>(BURNS.values())) {
			long now = entry.world.getGameTime();
			Entity entity = entry.world.getEntity(entry.entityUuid);
			if (!(entity instanceof LivingEntity living)
					|| !living.isAlive() || living.isRemoved()
					|| now >= entry.expiresAt) {
				BURNS.remove(entry.entityUuid);
				if (entity instanceof LivingEntity livingEntity) {
					clearGlow(entry.world, livingEntity, entry.wasGlowing);
				}
				continue;
			}
			if (now >= entry.nextParticleAt) {
				entry.nextParticleAt = now + PARTICLE_INTERVAL_TICKS;
				spawnBurningParticles(entry.world, living, now);
			}
			if (now >= entry.nextDamageAt) {
				entry.nextDamageAt = now + DAMAGE_INTERVAL_TICKS;
				ServerPlayer owner = entry.ownerUuid == null ? null
						: server.getPlayerList().getPlayer(entry.ownerUuid);
				if (owner != null) {
					living.setLastHurtByMob(owner);
				}
				living.hurt(entry.world.damageSources().onFire(), BURN_DAMAGE);
			}
		}
	}

	private static void clearGlow(ServerLevel world, LivingEntity living,
								  boolean wasGlowing) {
		if (SoulAnchorMarks.isMarked(living)) {
			// Restore overlapping Soul Anchor mark color cleanly.
			living.setGlowingTag(true);
			broadcast(world, living, new SoulAnchorStatusPayload(
					-1, living.getId(),
					SoulAnchorStatusPayload.GLOW_TARGET,
					SoulAnchorMarks.DURATION_TICKS, SoulAnchorMarks.COLOR));
			return;
		}
		if (!wasGlowing) {
			living.setGlowingTag(false);
		}
		broadcast(world, living, new SoulAnchorStatusPayload(
				-1, living.getId(),
				SoulAnchorStatusPayload.CLEAR_GLOW_TARGET,
				0, GLOW_COLOR));
	}

	private static void spawnImpactBurst(ServerLevel world, LivingEntity target) {
		AABB box = target.getBoundingBox();
		Vec3 center = box.getCenter();
		double rx = Math.max(0.25D, box.getXsize() * 0.45D);
		double ry = Math.max(0.30D, box.getYsize() * 0.45D);
		double rz = Math.max(0.25D, box.getZsize() * 0.45D);
		for (DustParticleOptions dust : PLASMA_PALETTE) {
			world.sendParticles(dust, center.x, center.y, center.z,
					3, rx, ry, rz, 0.02D);
		}
		world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
				center.x, center.y, center.z, 4, rx * 0.7D, ry * 0.7D, rz * 0.7D, 0.03D);
	}

	private static void spawnBurningParticles(ServerLevel world,
											  LivingEntity living, long now) {
		AABB box = living.getBoundingBox();
		double halfX = Math.max(0.2D, box.getXsize() * 0.45D);
		double halfZ = Math.max(0.2D, box.getZsize() * 0.45D);
		double height = Math.max(0.4D, box.getYsize());
		var rand = world.getRandom();
		for (int i = 0; i < 3; i++) {
			double px = living.getX() + (rand.nextDouble() * 2.0D - 1.0D) * halfX;
			double py = box.minY + rand.nextDouble() * height;
			double pz = living.getZ() + (rand.nextDouble() * 2.0D - 1.0D) * halfZ;
			DustParticleOptions dust = PLASMA_PALETTE[rand.nextInt(PLASMA_PALETTE.length)];
			world.sendParticles(dust, px, py, pz, 1, 0.03D, 0.06D, 0.03D, 0.01D);
		}
		if ((now & 3L) == 0L) {
			double fx = living.getX() + (rand.nextDouble() * 2.0D - 1.0D) * halfX * 0.7D;
			double fy = box.minY + rand.nextDouble() * height * 0.8D;
			double fz = living.getZ() + (rand.nextDouble() * 2.0D - 1.0D) * halfZ * 0.7D;
			world.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
					fx, fy, fz, 1, 0.02D, 0.04D, 0.02D, 0.015D);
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
