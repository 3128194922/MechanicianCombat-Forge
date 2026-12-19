package com.mechaniciancombat;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 破垒重炮迫击炮的共享弹道求解与离散飞行模型。 */
public final class MortarTrajectory {
	public static final double GRAVITY = 0.05D;
	public static final double DRAG = 0.99D;
	public static final double MIN_LAUNCH_SPEED = 0.25D;
	public static final double MAX_LAUNCH_SPEED = 2.40D;
	public static final double MAX_AIM_RANGE = 64.0D;
	public static final int MAX_FLIGHT_TICKS = 160;
	private static final double BASE_PITCH_RAD = Math.toRadians(60.0D);
	private static final double MAX_PITCH_RAD = Math.toRadians(82.0D);
	private static final double UPHILL_CLEARANCE_RAD = Math.toRadians(15.0D);

	public record Result(List<Vec3> points, Vec3 launchOrigin, Vec3 launchVelocity,
						 Vec3 hitPos, Vec3 hitNormal, boolean hitSurface) {
	}

	private MortarTrajectory() {
	}

	public static Vec3 stepVelocity(Vec3 velocity) {
		return new Vec3(velocity.x * DRAG, (velocity.y - GRAVITY) * DRAG,
				velocity.z * DRAG);
	}

	public static Vec3 findAimTarget(Level level, Entity shooter,
									 Vec3 eyePos, Vec3 lookDir) {
		Vec3 dir = lookDir.lengthSqr() < 1.0E-8D
				? new Vec3(0.0D, 0.0D, 1.0D) : lookDir.normalize();
		Vec3 end = eyePos.add(dir.scale(MAX_AIM_RANGE));
		BlockHitResult blockHit = level.clip(new ClipContext(eyePos, end,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		if (blockHit.getType() != HitResult.Type.MISS) {
			return blockHit.getLocation();
		}
		double horizLen = Math.hypot(dir.x, dir.z);
		double hx = horizLen < 1.0E-4D ? 0.0D : dir.x / horizLen;
		double hz = horizLen < 1.0E-4D ? 1.0D : dir.z / horizLen;
		Vec3 top = new Vec3(shooter.getX() + hx * MAX_AIM_RANGE,
				shooter.getY() + 24.0D, shooter.getZ() + hz * MAX_AIM_RANGE);
		Vec3 bottom = new Vec3(top.x, shooter.getY() - 48.0D, top.z);
		BlockHitResult ground = level.clip(new ClipContext(top, bottom,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
		return ground.getType() != HitResult.Type.MISS
				? ground.getLocation() : new Vec3(top.x, shooter.getY(), top.z);
	}

	public static Result solve(Level level, Entity shooter,
							   Vec3 launchOrigin, Vec3 target) {
		double dx = target.x - launchOrigin.x;
		double dz = target.z - launchOrigin.z;
		double horizDist = Math.hypot(dx, dz);
		double dy = target.y - launchOrigin.y;
		double nx;
		double nz;
		if (horizDist < 1.0E-4D) {
			double yaw = Math.toRadians(shooter.getYRot());
			nx = -Math.sin(yaw);
			nz = Math.cos(yaw);
			horizDist = 3.0D;
		} else {
			nx = dx / horizDist;
			nz = dz / horizDist;
		}
		return simulate(level, shooter, launchOrigin,
				computeLaunchVelocity(nx, nz, horizDist, dy));
	}

	private static Vec3 computeLaunchVelocity(double nx, double nz,
											  double horizDist, double dy) {
		double targetAngle = Math.atan2(dy, Math.max(0.5D, horizDist));
		double pitch = Mth.clamp(Math.max(BASE_PITCH_RAD,
				targetAngle + UPHILL_CLEARANCE_RAD), BASE_PITCH_RAD, MAX_PITCH_RAD);
		double maxReach = horizontalRangeAtDeltaY(pitch, MAX_LAUNCH_SPEED, dy);
		double speed;
		if (horizDist >= maxReach) {
			speed = MAX_LAUNCH_SPEED;
		} else {
			double lo = MIN_LAUNCH_SPEED;
			double hi = MAX_LAUNCH_SPEED;
			for (int i = 0; i < 16; i++) {
				double mid = (lo + hi) * 0.5D;
				if (horizontalRangeAtDeltaY(pitch, mid, dy) < horizDist) {
					lo = mid;
				} else {
					hi = mid;
				}
			}
			speed = (lo + hi) * 0.5D;
		}
		double vx = Math.cos(pitch) * speed;
		return new Vec3(nx * vx, Math.sin(pitch) * speed, nz * vx);
	}

	private static double horizontalRangeAtDeltaY(double pitchRad, double speed,
												  double targetDy) {
		double x = 0.0D;
		double y = 0.0D;
		double vx = Math.cos(pitchRad) * speed;
		double vy = Math.sin(pitchRad) * speed;
		for (int t = 0; t < MAX_FLIGHT_TICKS; t++) {
			double nextX = x + vx;
			double nextY = y + vy;
			if (vy <= 0.0D && nextY <= targetDy) {
				double span = y - nextY;
				double frac = span > 1.0E-6D
						? Mth.clamp((y - targetDy) / span, 0.0D, 1.0D) : 1.0D;
				return x + (nextX - x) * frac;
			}
			x = nextX;
			y = nextY;
			vx *= DRAG;
			vy = (vy - GRAVITY) * DRAG;
		}
		return x;
	}

	public static Result simulate(Level level, Entity shooter,
								  Vec3 launchOrigin, Vec3 launchVelocity) {
		List<Vec3> points = new ArrayList<>(56);
		Vec3 pos = launchOrigin;
		Vec3 vel = launchVelocity;
		points.add(pos);
		Vec3 hitPos = pos;
		Vec3 hitNormal = new Vec3(0.0D, 1.0D, 0.0D);
		boolean hitSurface = false;
		for (int t = 0; t < MAX_FLIGHT_TICKS; t++) {
			Vec3 next = pos.add(vel);
			BlockHitResult blockHit = level.clip(new ClipContext(pos, next,
					ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
			if (blockHit.getType() != HitResult.Type.MISS) {
				hitPos = blockHit.getLocation();
				hitNormal = Vec3.atLowerCornerOf(blockHit.getDirection().getNormal());
				hitSurface = true;
				points.add(hitPos);
				break;
			}
			pos = next;
			points.add(pos);
			vel = stepVelocity(vel);
			hitPos = pos;
		}
		return new Result(points, launchOrigin, launchVelocity, hitPos,
				hitNormal, hitSurface);
	}
}
