package com.mechaniciancombat.projectile;

import com.mechaniciancombat.CombatTargeting;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shared swept projectile collision. Target boxes include one tick of entity
 * motion so fast-moving targets are not missed between server ticks.
 */
public final class ProjectileHitResolver {
	private static final double LOS_EPSILON = 0.05D;
	private static final double TARGET_MOTION_SEARCH_MARGIN = 1.0D;

	public record Hit(EntityHitResult entityHit, BlockHitResult blockHit,
			Vec3 position) {
		public boolean hitSomething() {
			return entityHit != null
					|| blockHit.getType() != HitResult.Type.MISS;
		}
	}

	private record Candidate(Entity entity, Vec3 point, double distance,
			Vec3 losTarget) {
	}

	public static Hit resolve(ServerLevel world, Entity source,
			Vec3 start, Vec3 direction, double range, double radius) {
		Vec3 end = start.add(direction.normalize().scale(range));
		AABB search = new AABB(start, start).expandTowards(end.subtract(start))
				.inflate(radius + TARGET_MOTION_SEARCH_MARGIN);
		List<Entity> candidates = world.getEntities(source, search,
				candidate -> validTarget(source, candidate));
		return resolve(world, source, start, end, radius, candidates);
	}

	public static Hit resolve(ServerLevel world, Entity source,
			Vec3 start, Vec3 end, double radius) {
		AABB search = new AABB(start, start).expandTowards(end.subtract(start))
				.inflate(radius + TARGET_MOTION_SEARCH_MARGIN);
		List<Entity> candidates = world.getEntities(source, search,
				candidate -> validTarget(source, candidate));
		return resolve(world, source, start, end, radius, candidates);
	}

	public static Hit resolve(ServerLevel world, Entity source,
			Vec3 start, Vec3 end, double radius,
			Iterable<? extends Entity> candidates) {
		BlockHitResult block = world.clip(new ClipContext(start, end,
				ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, source));
		double blockDistance = block.getType() == HitResult.Type.MISS
				? Double.MAX_VALUE : start.distanceTo(block.getLocation());
		List<Candidate> intersections = raycastCandidates(
				source, start, end, radius, candidates);
		for (Candidate candidate : intersections) {
			if (candidate.distance() > blockDistance) {
				break;
			}
			if (!hasLineOfSight(world, source, start, candidate.losTarget())) {
				continue;
			}
			return new Hit(new EntityHitResult(candidate.entity(),
					candidate.point()), block, candidate.point());
		}
		if (block.getType() != HitResult.Type.MISS) {
			return new Hit(null, block, block.getLocation());
		}
		return new Hit(null, block, end);
	}

	/**
	 * Returns every distinct entity intersected by the segment. Used by
	 * piercing visuals such as grapeshot without repeating the sweep code.
	 */
	public static List<EntityHitResult> raycastAll(Entity source,
			Vec3 start, Vec3 end, double margin,
			Iterable<? extends Entity> candidates) {
		List<Candidate> intersections = raycastCandidates(
				source, start, end, margin, candidates);
		List<EntityHitResult> result = new ArrayList<>(intersections.size());
		for (Candidate candidate : intersections) {
			result.add(new EntityHitResult(candidate.entity(),
					candidate.point()));
		}
		return result;
	}

	public static AABB predictedBounds(Entity entity) {
		AABB current = entity.getBoundingBox();
		Vec3 velocity = entity.getDeltaMovement();
		return current.minmax(current.move(
				velocity.x, velocity.y, velocity.z));
	}

	private static List<Candidate> raycastCandidates(Entity source,
			Vec3 start, Vec3 end, double radius,
			Iterable<? extends Entity> candidates) {
		Vec3 delta = end.subtract(start);
		double length = delta.length();
		if (length < 1.0E-6D) {
			return List.of();
		}
		Vec3 direction = delta.scale(1.0D / length);
		double radiusSq = radius * radius;
		List<Candidate> result = new ArrayList<>();
		for (Entity candidate : candidates) {
			if (!validTarget(source, candidate)) {
				continue;
			}
			AABB bounds = predictedBounds(candidate);
			if (bounds.contains(start)) {
				result.add(new Candidate(candidate, start, 0.0D, start));
				continue;
			}
			java.util.Optional<Vec3> direct = bounds.clip(start, end);
			if (direct.isPresent()) {
				Vec3 point = direct.get();
				result.add(new Candidate(candidate, point,
						start.distanceTo(point), point));
				continue;
			}
			if (radius <= 0.0D) {
				continue;
			}
			Vec3 center = bounds.getCenter();
			double along = center.subtract(start).dot(direction);
			if (along < -radius || along > length + radius) {
				continue;
			}
			double clampedAlong = Math.max(0.0D, Math.min(length, along));
			Vec3 closest = start.add(direction.scale(clampedAlong));
			double dx = Math.max(Math.max(bounds.minX - closest.x, 0.0D),
					closest.x - bounds.maxX);
			double dy = Math.max(Math.max(bounds.minY - closest.y, 0.0D),
					closest.y - bounds.maxY);
			double dz = Math.max(Math.max(bounds.minZ - closest.z, 0.0D),
					closest.z - bounds.maxZ);
			if (dx * dx + dy * dy + dz * dz > radiusSq) {
				continue;
			}
			Vec3 clampedPoint = new Vec3(
					Math.max(bounds.minX, Math.min(bounds.maxX, closest.x)),
					Math.max(bounds.minY, Math.min(bounds.maxY, closest.y)),
					Math.max(bounds.minZ, Math.min(bounds.maxZ, closest.z)));
			result.add(new Candidate(candidate, clampedPoint, clampedAlong,
					clampedPoint));
		}
		result.sort(Comparator.comparingDouble(Candidate::distance));
		return result;
	}

	private static boolean hasLineOfSight(ServerLevel world, Entity source,
			Vec3 start, Vec3 center) {
		BlockHitResult obstruction = world.clip(new ClipContext(
				start, center, ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE, source));
		return obstruction.getType() == HitResult.Type.MISS
				|| start.distanceTo(obstruction.getLocation())
						>= start.distanceTo(center) - LOS_EPSILON;
	}

	private static boolean validTarget(Entity source, Entity candidate) {
		return candidate != source && candidate.isAlive()
				&& !candidate.isSpectator() && candidate.isPickable()
				&& candidate.isAttackable()
				&& CombatTargeting.isTargetable(candidate)
				&& !CombatTargeting.isFriendlyTo(candidate, source);
	}

	private ProjectileHitResolver() {
	}
}
