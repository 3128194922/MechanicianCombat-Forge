package com.mechaniciancombat.entity;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.projectile.ProjectileHitResolver;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * **看得见的那颗子弹**（`mechaniciancombat:bullet`）—— 2026-10-15 用户："里面给了那个 bullet 的那个子弹模型，
 * 你用这个去代表那个弹丸，就射出去的那个"。
 *
 * <p>⚠️ 它**不负责伤害**：伤害/命中爆裂还是服务端那条 hitscan（瞬时、权威，见
 * {@code TkGunServer#fireOnce}）。这个实体只是"画面上从枪口飞出去的那颗子弹"：
 * 出生时给一个方向 + 要飞多远（= 落点距离），飞到就自己消失。
 *
 * <p>所以它 ①不用碰撞（`noClip`）、②不受重力（每 tick 自己推进位置）、
 * ③不改任何游戏状态（`isSpectator`/无敌对 AI 无影响，只是画个贴图，
 * 见 {@code client/entity/BulletRenderer}）。
 */
public class BulletEntity extends Entity {
	public static final int STYLE_TRAIL = 0;
	public static final int STYLE_EXPLOSIVE = 1;
	public static final int STYLE_CUTTING = 2;
	/** 幽匿弹：播放素材 `粒子/幽匿弹/sonic_bullet.ase` 的 6 帧飞行弹头。 */
	public static final int STYLE_SCULK = 3;
	public static final int STYLE_GRAPESHOT = 4;
	public static final int STYLE_ROSE_QUARTZ = 5;
	public static final int STYLE_MORTAR_SHELL = 6;
	private static final int ROSE_TARGET_SCAN_INTERVAL = 3;
	private static final int ROSE_LINE_OF_SIGHT_INTERVAL = 2;
	private static final int ROSE_MAX_LINE_OF_SIGHT_CHECKS = 3;
	private static final EntityDataAccessor<Integer> STYLE =
			SynchedEntityData.defineId(BulletEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> FLIGHT_RANGE =
			SynchedEntityData.defineId(BulletEntity.class, EntityDataSerializers.FLOAT);
	/** 已经飞了几 tick（到 {@link TkGun#BULLET_MAX_TICKS} 兜底自毁） */
	private int age;
	/** 还要飞多远（格）：出生时算好，飞够就消失 */
	private double remaining;
	private Runnable impactAction;
	private GuidedImpactHandler guidedImpactAction;
	private int ownerId = -1;
	private double guidanceRadius;
	private boolean dynamicCollision;
	private double dynamicHitRadius;
	private int roseTargetId = -1;
	private int roseTargetScanAt;
	private int roseLineOfSightAt;
	private boolean roseTargetHighlighted;
	private boolean roseTracking;
	private int roseLockCandidateId = -1;
	private int roseLockConfirmAt;
	private final Set<Integer> grapeshotTouchedEntities = new HashSet<>();
	private double grapeshotTravelled;
	private GrapeshotVolley grapeshotVolley;
	private Vec3 visualSteerDirection;
	private int visualSteerTicks;
	private boolean mortarBallistic;
	private Vec3 mortarTargetPos;
	private Vec3 clientPrevVelocity = Vec3.ZERO;
	private Vec3 clientLastMotion = Vec3.ZERO;
	private Vec3 clientSpawnPos;

	@FunctionalInterface
	public interface GuidedImpactHandler {
		void impact(Entity target, Vec3 hitPos, Vec3 direction);
	}

	public BulletEntity(EntityType<? extends BulletEntity> type, Level world) {
		super(type, world);
		this.noPhysics = true;
	}

	/** 出膛：方向（单位向量）+ 落点距离。 */
	public void launch(Vec3 dir, double distance) {
		launch(dir, distance, TkGun.BULLET_SPEED);
	}

	public void launch(Vec3 dir, double distance, double speed) {
		Vec3 d = dir.lengthSqr() < 1.0E-6D ? new Vec3(0.0D, 0.0D, 1.0D) : dir.normalize();
		setDeltaMovement(d.scale(speed));
		remaining = Math.max(0.0D, distance);
		entityData.set(FLIGHT_RANGE, (float) remaining);
		grapeshotTravelled = 0.0D;
		visualSteerDirection = null;
		visualSteerTicks = 0;
		xo = getX();
		yo = getY();
		zo = getZ();
	}

	/** Visible-only direction blend; server hitscan damage has already been resolved. */
	public void steerVisualDirection(Vec3 direction, int ticks) {
		if (direction == null || direction.lengthSqr() < 1.0E-6D
				|| ticks <= 0) {
			visualSteerDirection = null;
			visualSteerTicks = 0;
			return;
		}
		visualSteerDirection = direction.normalize();
		visualSteerTicks = ticks;
	}

	public void setBulletStyle(int style) {
		entityData.set(STYLE, style);
	}

	public int bulletStyle() {
		return entityData.get(STYLE);
	}

	public void setImpactAction(Runnable impactAction) {
		this.impactAction = impactAction;
	}

	public void configureGuidance(Entity owner, double radius) {
		ownerId = owner == null ? -1 : owner.getId();
		guidanceRadius = Math.max(0.0D, radius);
	}

	public void configureDynamicCollision(Entity owner, double hitRadius,
										  GuidedImpactHandler action) {
		this.ownerId = owner == null ? -1 : owner.getId();
		this.dynamicCollision = true;
		this.dynamicHitRadius = Math.max(0.0D, hitRadius);
		this.guidedImpactAction = action;
	}

	public void setGuidedImpactAction(GuidedImpactHandler action) {
		guidedImpactAction = action;
	}

	public void setGrapeshotVolley(GrapeshotVolley volley) {
		this.grapeshotVolley = volley;
	}

	/** Point-blank sweep on spawn tick so targets touching the muzzle take damage immediately. */
	public void sweepGrapeshotInitial(ServerLevel world) {
		if (grapeshotVolley != null) {
			grapeshotVolley.applyFlatSweep(world, 0.0D, 0.35D, grapeshotTouchedEntities);
		}
	}

	public float flightRange() {
		return entityData.get(FLIGHT_RANGE);
	}

	/** Smooth direction vector for orienting the flat 3D thermal wave model. */
	public Vec3 thermalWaveDirection(float tickDelta) {
		Vec3 v = getDeltaMovement();
		if (v.lengthSqr() > 1.0E-5D) {
			return v.normalize();
		}
		if (clientLastMotion.lengthSqr() > 1.0E-6D) {
			return clientLastMotion.normalize();
		}
		return new Vec3(0.0D, 0.0D, 1.0D);
	}

	/**
	 * Opacity in {@code [0, 1]} for the thermal wave model: opaque across the
	 * main flight, then smoothly fading to transparent across the tail segment.
	 */
	public float thermalWaveAlpha(float tickDelta) {
		float range = flightRange();
		float progress;
		if (range > 0.25F) {
			if (clientSpawnPos == null) {
				clientSpawnPos = new Vec3(xo, yo, zo);
			}
			double rx = net.minecraft.util.Mth.lerp(tickDelta, xo, getX());
			double ry = net.minecraft.util.Mth.lerp(tickDelta, yo, getY());
			double rz = net.minecraft.util.Mth.lerp(tickDelta, zo, getZ());
			double dist = clientSpawnPos.distanceTo(new Vec3(rx, ry, rz));
			progress = net.minecraft.util.Mth.clamp((float) (dist / range), 0.0F, 1.0F);
		} else {
			float totalTicks = Math.max(2.0F, TkGun.GRAPESHOT_FLIGHT_TICKS);
			progress = net.minecraft.util.Mth.clamp((age + tickDelta) / totalTicks, 0.0F, 1.0F);
		}
		float start = TkGun.GRAPESHOT_FADE_START_PROGRESS;
		if (progress <= start) {
			return 1.0F;
		}
		float fade = net.minecraft.util.Mth.clamp(
				1.0F - (progress - start) / (1.0F - start), 0.0F, 1.0F);
		return fade * fade;
	}

	/** Configures this projectile for curved mortar arc flight with ~5m airburst. */
	public void configureMortar(Entity owner, Vec3 launchVelocity,
								Vec3 targetPos,
								GuidedImpactHandler handler) {
		this.mortarBallistic = true;
		this.mortarTargetPos = targetPos;
		this.ownerId = owner == null ? -1 : owner.getId();
		this.guidedImpactAction = handler;
		setBulletStyle(STYLE_MORTAR_SHELL);
		setDeltaMovement(launchVelocity);
		this.remaining = 1000.0D;
		this.grapeshotTravelled = 0.0D;
		this.visualSteerDirection = null;
		this.visualSteerTicks = 0;
		this.xo = getX();
		this.yo = getY();
		this.zo = getZ();
		this.hurtMarked = true;
	}

	/** Smooth parabolic tangent vector for aligning the mortar shell model. */
	public Vec3 mortarTangent(float tickDelta) {
		Vec3 v = getDeltaMovement();
		if (v.lengthSqr() > 1.0E-5D) {
			if (clientPrevVelocity.lengthSqr() > 1.0E-5D) {
				Vec3 lerped = clientPrevVelocity.lerp(v,
						net.minecraft.util.Mth.clamp(tickDelta, 0.0F, 1.0F));
				if (lerped.lengthSqr() > 1.0E-6D) {
					return lerped.normalize();
				}
			}
			return v.normalize();
		}
		Vec3 delta = new Vec3(getX() - xo, getY() - yo, getZ() - zo);
		if (delta.lengthSqr() > 1.0E-6D) {
			return delta.normalize();
		}
		if (clientLastMotion.lengthSqr() > 1.0E-6D) {
			return clientLastMotion.normalize();
		}
		return new Vec3(0.0D, 1.0D, 0.0D);
	}


	@Override
	public void lerpMotion(double x, double y, double z) {
		Vec3 prev = getDeltaMovement();
		if (prev.lengthSqr() > 1.0E-5D && clientPrevVelocity.lengthSqr() <= 1.0E-5D) {
			clientPrevVelocity = prev;
		}
		super.lerpMotion(x, y, z);
	}

	@Override
	public void tick() {
		baseTick();
		age++;                            // 客户端也要走（渲染逐帧翻页用；位置由服务端同步 + 插值）
		if (level().isClientSide) {
			int clientStyle = bulletStyle();
			if (clientStyle == STYLE_GRAPESHOT) {
				if (clientSpawnPos == null) {
					clientSpawnPos = new Vec3(xo, yo, zo);
				}
				Vec3 cur = getDeltaMovement();
				if (cur.lengthSqr() > 1.0E-5D) {
					clientLastMotion = cur;
					float maxRange = flightRange();
					double soFar = clientSpawnPos.distanceTo(position());
					double step = maxRange > 0.0F
							? Math.min(cur.length(), Math.max(0.0D, maxRange - soFar))
							: cur.length();
					if (step > 1.0E-5D) {
						Vec3 dir = cur.normalize();
						setPos(getX() + dir.x * step, getY() + dir.y * step,
								getZ() + dir.z * step);
					}
				} else {
					Vec3 delta = new Vec3(getX() - xo, getY() - yo, getZ() - zo);
					if (delta.lengthSqr() > 1.0E-6D) {
						clientLastMotion = delta;
					}
				}
			} else if (clientStyle == STYLE_MORTAR_SHELL) {
				Vec3 cur = getDeltaMovement();
				if (cur.lengthSqr() > 1.0E-5D) {
					clientPrevVelocity = cur;
					clientLastMotion = cur;
					setPos(getX() + cur.x, getY() + cur.y, getZ() + cur.z);
					setDeltaMovement(com.mechaniciancombat.MortarTrajectory.stepVelocity(cur));
				} else {
					Vec3 delta = new Vec3(getX() - xo, getY() - yo, getZ() - zo);
					if (delta.lengthSqr() > 1.0E-6D) {
						clientLastMotion = delta;
					}
				}
			}
			return;
		}
		if (mortarBallistic) {
			tickMortarBallistic();
			return;
		}
		int style = bulletStyle();
		if (age > TkGun.BULLET_MAX_TICKS) {
			discard();
			return;
		}
		Vec3 from = position();
		Vec3 v = getDeltaMovement();
		if (visualSteerTicks > 0 && visualSteerDirection != null
				&& v.lengthSqr() > 1.0E-8D) {
			Vec3 steered = slerpDirection(v.normalize(),
					visualSteerDirection, 1.0D / visualSteerTicks);
			setDeltaMovement(steered.scale(v.length()));
			hurtMarked = true;
			v = getDeltaMovement();
			visualSteerTicks--;
		}
		List<LivingEntity> roseCandidates = null;
		if (style == STYLE_ROSE_QUARTZ && level() instanceof ServerLevel guidedWorld) {
			Vec3 currentDirection = v.normalize();
			AABB search = new AABB(from, from)
					.expandTowards(currentDirection.scale(guidanceRadius))
					.inflate(guidanceRadius);
			roseCandidates = guidedWorld.getEntitiesOfClass(
					LivingEntity.class, search,
					e -> e.getId() != getId() && e.getId() != ownerId
							&& e.isAlive() && !e.isSpectator() && e.isPickable()
							&& CombatTargeting.isTargetable(e));
			Vec3 guided = guidedDirection(
					guidedWorld, from, currentDirection, roseCandidates);
			Vec3 turned = limitedTurnDirection(
					currentDirection, guided,
					TkGun.ROSE_QUARTZ_MAX_TURN_DEG_PER_TICK);
			if (turned.distanceToSqr(currentDirection) > 1.0E-12D) {
				setDeltaMovement(turned.scale(v.length()));
				hurtMarked = true;
			}
			v = getDeltaMovement();
		}
		double stepDistance = Math.min(v.length(), Math.max(0.0D, remaining));
		Vec3 direction = v.normalize();
		Vec3 step = direction.scale(stepDistance);
		Vec3 nextPos = from.add(step);
		if (style == STYLE_ROSE_QUARTZ && level() instanceof ServerLevel trailWorld
				&& roseTracking) {
			int trailSteps = Math.max(1, (int) Math.ceil(stepDistance / 0.45D));
			for (int i = 1; i <= trailSteps; i++) {
				double f = i / (double) trailSteps;
				trailWorld.sendParticles(
						com.mechaniciancombat.TkGunParticles.ROSE_QUARTZ_TRAIL,
						from.x + step.x * f, from.y + step.y * f, from.z + step.z * f,
						1, 0.0D, 0.0D, 0.0D, 0.0D);
			}
		}
		if (style == STYLE_ROSE_QUARTZ && level() instanceof ServerLevel collisionWorld
				&& roseQuartzCollides(collisionWorld, from, nextPos, direction, roseCandidates)) {
			discard();
			return;
		}
		if (dynamicCollision && level() instanceof ServerLevel collisionWorld
				&& dynamicBulletCollides(collisionWorld, from, nextPos, direction, style)) {
			discard();
			return;
		}
		setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
		if (style == STYLE_TRAIL) {
			Vec3 to = position();
			int steps = Math.max(1, (int) Math.ceil(v.length() / 0.55D));
			for (int i = 1; i <= steps; i++) {
				double f = i / (double) steps;
				if (level() instanceof ServerLevel serverWorld) {
					serverWorld.sendParticles(ParticleTypes.FLAME,
							from.x + (to.x - from.x) * f,
							from.y + (to.y - from.y) * f,
							from.z + (to.z - from.z) * f,
							1, 0.0D, 0.0D, 0.0D, 0.0D);
				}
			}
		}
		if (style == STYLE_GRAPESHOT && level() instanceof ServerLevel serverWorld) {
			double prevTravelled = grapeshotTravelled;
			grapeshotTravelled += stepDistance;
			if (grapeshotVolley != null) {
				grapeshotVolley.applyFlatSweep(
						serverWorld, prevTravelled, grapeshotTravelled,
						grapeshotTouchedEntities);
			}
		}
		remaining -= stepDistance;
		if (remaining <= 0.0D && age >= TkGun.BULLET_MIN_TICKS) {
			if (impactAction != null) {
				impactAction.run();
				impactAction = null;
			}
			discard();                    // 到落点（爆裂粒子那一下在 fireOnce 里已经放了）
		}
	}

	private void tickMortarBallistic() {
		if (!(level() instanceof ServerLevel serverWorld)) {
			discard();
			return;
		}
		Vec3 from = position();
		Vec3 v = getDeltaMovement();
		Vec3 dir = v.lengthSqr() < 1.0E-6D
				? new Vec3(0.0D, -1.0D, 0.0D) : v.normalize();
		if (age > com.mechaniciancombat.MortarTrajectory.MAX_FLIGHT_TICKS) {
			if (guidedImpactAction != null) {
				Vec3 burstDir = mortarTargetPos != null
						&& mortarTargetPos.subtract(from).lengthSqr() > 1.0E-4D
						? mortarTargetPos.subtract(from).normalize() : dir;
				guidedImpactAction.impact(null, from, burstDir);
				guidedImpactAction = null;
			}
			discard();
			return;
		}
		Vec3 next = from.add(v);

		// Airburst at 10 blocks height above the solved landing point on descent.
		if (mortarTargetPos != null && v.y <= 0.0D) {
			double burstY = mortarTargetPos.y + TkGun.MORTAR_AIRBURST_HEIGHT;
			if (from.y <= burstY || next.y <= burstY) {
				Vec3 burstPos;
				if (from.y <= burstY) {
					burstPos = from;
				} else {
					double span = Math.max(1.0E-5D, from.y - next.y);
					double frac = net.minecraft.util.Mth.clamp(
							(from.y - burstY) / span, 0.0D, 1.0D);
					burstPos = from.lerp(next, frac);
				}
				BlockHitResult earlyWall = serverWorld.clip(new ClipContext(
						from, burstPos,
						ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE,
						this));
				if (earlyWall.getType() != HitResult.Type.MISS) {
					burstPos = earlyWall.getLocation().subtract(dir.scale(0.35D));
				}
				Vec3 toTarget = mortarTargetPos.subtract(burstPos);
				Vec3 burstDir = toTarget.lengthSqr() < 1.0E-6D
						? dir : toTarget.normalize();
				if (guidedImpactAction != null) {
					guidedImpactAction.impact(null, burstPos, burstDir);
					guidedImpactAction = null;
				}
				discard();
				return;
			}
		}

		BlockHitResult blockHit = serverWorld.clip(new ClipContext(
				from, next,
				ClipContext.Block.COLLIDER,
				ClipContext.Fluid.NONE,
				this));
		Vec3 segEnd = blockHit.getType() != HitResult.Type.MISS
				? blockHit.getLocation() : next;
		AABB segBox = new AABB(from, segEnd).inflate(0.35D);
		Entity owner = ownerId >= 0 ? serverWorld.getEntity(ownerId) : null;
		EntityHitResult entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
				owner != null ? owner : this, from, segEnd, segBox,
				candidate -> candidate.getId() != getId()
						&& candidate.getId() != ownerId
						&& candidate.isAlive() && candidate.isPickable()
						&& !candidate.isSpectator()
						&& CombatTargeting.isTargetable(candidate),
				from.distanceToSqr(segEnd));
		if (entityHit != null || blockHit.getType() != HitResult.Type.MISS) {
			Vec3 hitPos = entityHit != null ? entityHit.getLocation() : blockHit.getLocation();
			Vec3 burstPos = hitPos.subtract(dir.scale(0.35D));
			Vec3 burstDir = dir;
			if (mortarTargetPos != null) {
				Vec3 toTarget = mortarTargetPos.subtract(burstPos);
				if (toTarget.lengthSqr() > 1.0E-4D) {
					burstDir = toTarget.normalize();
				}
			}
			if (guidedImpactAction != null) {
				guidedImpactAction.impact(entityHit == null ? null : entityHit.getEntity(),
						burstPos, burstDir);
				guidedImpactAction = null;
			}
			discard();
			return;
		}
		int trailSteps = Math.max(1, (int) Math.ceil(v.length() / 0.65D));
		for (int i = 1; i <= trailSteps; i++) {
			double f = i / (double) trailSteps;
			serverWorld.sendParticles(ParticleTypes.SMOKE,
					from.x + v.x * f, from.y + v.y * f, from.z + v.z * f,
					1, 0.02D, 0.02D, 0.02D, 0.0D);
		}
		setPos(next.x, next.y, next.z);
		setDeltaMovement(com.mechaniciancombat.MortarTrajectory.stepVelocity(v));
		hurtMarked = true;
	}

	private static Vec3 slerpDirection(Vec3 from, Vec3 to,
			double amount) {
		double dot = Math.max(-1.0D, Math.min(1.0D,
				from.dot(to)));
		double angle = Math.acos(dot);
		if (angle < 1.0E-5D || amount >= 1.0D) {
			return to;
		}
		double sin = Math.sin(angle);
		if (Math.abs(sin) < 1.0E-7D) {
			return to;
		}
		double a = Math.sin((1.0D - amount) * angle) / sin;
		double b = Math.sin(amount * angle) / sin;
		return from.scale(a).add(to.scale(b)).normalize();
	}

	private static Vec3 limitedTurnDirection(Vec3 from, Vec3 to,
			float maxDegrees) {
		if (from.lengthSqr() < 1.0E-8D
				|| to.lengthSqr() < 1.0E-8D) {
			return to;
		}
		Vec3 start = from.normalize();
		Vec3 target = to.normalize();
		double dot = Math.max(-1.0D,
				Math.min(1.0D, start.dot(target)));
		double angle = Math.acos(dot);
		double maxAngle = Math.toRadians(maxDegrees);
		if (angle <= maxAngle) {
			return target;
		}
		return slerpDirection(start, target, maxAngle / angle);
	}

	private Vec3 guidedDirection(ServerLevel world, Vec3 from, Vec3 direction,
								  List<LivingEntity> candidates) {
		roseTracking = false;
		if (guidanceRadius <= 1.0E-6D) {
			return direction;
		}
		LivingEntity highlighted = backpackHighlightedTarget(world);
		if (highlighted != null) {
			boolean needsCheck = !roseTargetHighlighted
					|| roseTargetId != highlighted.getId()
					|| age >= roseLineOfSightAt;
			if (!needsCheck || hasRoseLineOfSight(world, from, highlighted)) {
				roseTargetId = highlighted.getId();
				roseTargetHighlighted = true;
				roseTargetScanAt = age + ROSE_TARGET_SCAN_INTERVAL;
				roseLineOfSightAt = age + ROSE_LINE_OF_SIGHT_INTERVAL;
				roseTracking = true;
				return roseLockReady(highlighted)
						? directionTo(from, highlighted, direction)
						: direction;
			}
		}
		if (roseTargetHighlighted) {
			roseTargetHighlighted = false;
			roseTargetId = -1;
			roseTargetScanAt = age;
			clearRoseLockConfirmation();
		}
		LivingEntity target = roseTarget(world);
		boolean rescan = age >= roseTargetScanAt
				|| !isRoseTargetValid(target, from, direction);
		if (!rescan && age >= roseLineOfSightAt) {
			if (!hasRoseLineOfSight(world, from, target)) {
				rescan = true;
			} else {
				roseLineOfSightAt = age + ROSE_LINE_OF_SIGHT_INTERVAL;
			}
		}
		if (rescan) {
			target = selectRoseTarget(world, from, direction, candidates);
		}
		if (target == null) {
			clearRoseLockConfirmation();
			return direction;
		}
		roseTracking = true;
		return roseLockReady(target)
				? directionTo(from, target, direction)
				: direction;
	}

	private boolean roseLockReady(LivingEntity target) {
		if (target == null) {
			clearRoseLockConfirmation();
			return false;
		}
		if (target.getId() != roseLockCandidateId) {
			roseLockCandidateId = target.getId();
			roseLockConfirmAt = age
					+ TkGun.ROSE_QUARTZ_LOCK_CONFIRM_TICKS;
			return false;
		}
		return age >= roseLockConfirmAt;
	}

	private void clearRoseLockConfirmation() {
		roseLockCandidateId = -1;
		roseLockConfirmAt = 0;
	}

	private LivingEntity backpackHighlightedTarget(ServerLevel world) {
		Entity owner = world.getEntity(ownerId);
		return owner instanceof net.minecraft.server.level.ServerPlayer player
				? com.mechaniciancombat.TkGunServer.backpackHighlightedTarget(player) : null;
	}

	private Vec3 directionTo(Vec3 from, LivingEntity target, Vec3 fallback) {
		Vec3 aimed = target.getBoundingBox().getCenter().subtract(from);
		return aimed.lengthSqr() < 1.0E-6D ? fallback : aimed.normalize();
	}

	private LivingEntity roseTarget(ServerLevel world) {
		if (roseTargetId < 0) {
			return null;
		}
		return world.getEntity(roseTargetId) instanceof LivingEntity living
				? living : null;
	}

	private boolean isRoseTargetValid(LivingEntity target, Vec3 from, Vec3 direction) {
		if (target == null || target.isRemoved() || !target.isAlive()
				|| target.isSpectator() || !target.isPickable()
				|| !CombatTargeting.isTargetable(target)) {
			return false;
		}
		Vec3 offset = target.getBoundingBox().getCenter().subtract(from);
		return offset.lengthSqr() <= guidanceRadius * guidanceRadius
				&& offset.dot(direction) > 0.0D;
	}

	private LivingEntity selectRoseTarget(ServerLevel world, Vec3 from, Vec3 direction,
										  List<LivingEntity> candidates) {
		roseTargetScanAt = age + ROSE_TARGET_SCAN_INTERVAL;
		roseLineOfSightAt = age + ROSE_LINE_OF_SIGHT_INTERVAL;
		if (candidates == null || candidates.isEmpty()) {
			roseTargetId = -1;
			roseTargetHighlighted = false;
			return null;
		}

		List<LivingEntity> ranked = new ArrayList<>(candidates.size());
		for (LivingEntity candidate : candidates) {
			if (isRoseTargetValid(candidate, from, direction)) {
				ranked.add(candidate);
			}
		}
		ranked.sort(Comparator.comparingDouble(candidate ->
				candidate.getBoundingBox().getCenter().distanceToSqr(from)));

		int checks = Math.min(ROSE_MAX_LINE_OF_SIGHT_CHECKS, ranked.size());
		for (int i = 0; i < checks; i++) {
			LivingEntity candidate = ranked.get(i);
			if (hasRoseLineOfSight(world, from, candidate)) {
				roseTargetId = candidate.getId();
				roseTargetHighlighted = false;
				return candidate;
			}
		}
		roseTargetId = -1;
		roseTargetHighlighted = false;
		return null;
	}

	private boolean hasRoseLineOfSight(ServerLevel world, Vec3 from, LivingEntity target) {
		if (target == null) {
			return false;
		}
		Vec3 center = target.getBoundingBox().getCenter();
		BlockHitResult obstruction = world.clip(new ClipContext(from, center,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
		return obstruction.getType() == HitResult.Type.MISS
				|| from.distanceTo(obstruction.getLocation()) >= from.distanceTo(center) - 0.05D;
	}

	private boolean roseQuartzCollides(ServerLevel world, Vec3 from, Vec3 to,
									   Vec3 direction, List<LivingEntity> candidates) {
		Entity owner = ownerId >= 0 ? world.getEntity(ownerId) : null;
		Entity source = owner != null ? owner : this;
		ProjectileHitResolver.Hit hit = ProjectileHitResolver.resolve(
				world, source, from, to, 1.0D,
				candidates == null ? List.of() : candidates);
		if (hit.entityHit() != null) {
			triggerGuidedImpact(hit.entityHit().getEntity(),
					hit.entityHit().getLocation(), direction);
			return true;
		}
		if (hit.blockHit().getType() != HitResult.Type.MISS) {
			triggerGuidedImpact(null, hit.blockHit().getLocation(), direction);
			return true;
		}
		return false;
	}

	private boolean dynamicBulletCollides(ServerLevel world, Vec3 from, Vec3 to,
										  Vec3 direction, int style) {
		Entity owner = ownerId >= 0 ? world.getEntity(ownerId) : null;
		Entity source = owner != null ? owner : this;
		ProjectileHitResolver.Hit hit = ProjectileHitResolver.resolve(
				world, source, from, to, dynamicHitRadius);
		if (hit.entityHit() != null) {
			Vec3 hitPos = hit.entityHit().getLocation();
			if (style == STYLE_TRAIL) {
				spawnTrailParticles(world, from, hitPos);
			}
			triggerGuidedImpact(hit.entityHit().getEntity(), hitPos, direction);
			return true;
		}
		if (hit.blockHit().getType() != HitResult.Type.MISS) {
			Vec3 hitPos = hit.blockHit().getLocation();
			if (style == STYLE_TRAIL) {
				spawnTrailParticles(world, from, hitPos);
			}
			triggerGuidedImpact(null, hitPos, direction);
			return true;
		}
		return false;
	}

	private void spawnTrailParticles(ServerLevel world, Vec3 from, Vec3 to) {
		double dist = from.distanceTo(to);
		int steps = Math.max(1, (int) Math.ceil(dist / 0.55D));
		for (int i = 1; i <= steps; i++) {
			double f = i / (double) steps;
			world.sendParticles(ParticleTypes.FLAME,
					from.x + (to.x - from.x) * f,
					from.y + (to.y - from.y) * f,
					from.z + (to.z - from.z) * f,
					1, 0.0D, 0.0D, 0.0D, 0.0D);
		}
	}

	private void triggerGuidedImpact(Entity target, Vec3 hitPos, Vec3 direction) {
		if (guidedImpactAction != null) {
			guidedImpactAction.impact(target, hitPos, direction);
			guidedImpactAction = null;
		}
	}

	/** Entities are pierced and only receive one contact effect each. */
	private boolean grapeshotContacts(ServerLevel world, Vec3 from, Vec3 to) {
		if (grapeshotVolley == null) {
			return true;
		}
		for (EntityHitResult hit : ProjectileHitResolver.raycastAll(
				this, from, to, 0.08D,
				grapeshotVolley.candidates(world))) {
			if (grapeshotTouchedEntities.add(hit.getEntity().getId())) {
				spawnImpact(world, hit.getLocation());
			}
		}
		return true;
	}

	private void spawnImpact(ServerLevel world, Vec3 pos) {
		com.mechaniciancombat.TkGunServer.broadcastProjectileImpactFx(world, null, pos,
				com.mechaniciancombat.net.ProjectileImpactFxPayload.Kind
						.GRAPESHOT_IMPACT);
		if (grapeshotVolley != null) {
			grapeshotVolley.playMergedHitSound(world, pos);
		}
	}

	/** 别的模组/调试要看它飞了多久。 */
	public int age() {
		return age;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(STYLE, STYLE_TRAIL);
		entityData.define(FLIGHT_RANGE, 0.0F);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag nbt) {
		setBulletStyle(nbt.getInt("BulletStyle"));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag nbt) {
		nbt.putInt("BulletStyle", bulletStyle());
	}
}
