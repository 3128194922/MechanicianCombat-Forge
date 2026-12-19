package com.mechaniciancombat.entity;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.TkGunParticles;
import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.BackpackUpgradeData;
import com.mechaniciancombat.item.BackpackPlatform;
import com.mechaniciancombat.item.CombatBackpackItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/** Immovable, invulnerable banner that grants a short allied aura. */
public final class WarBannerEntity extends Entity implements GeoEntity {
	public static final int CLOSE_TICKS = 10;
	public static final int OPEN_TICKS = 10;
	public static final int LIFETIME_TICKS = 300;
	public static final double AURA_RADIUS = 8.0D;
	private static final int SPARK_INTERVAL_TICKS = 2;
	private static final int SPARKS_PER_INTERVAL = 3;
	private static final int SPARK_MAX_AGE_TICKS = 16;
	/**
	 * Locator authored under the {@code P2} bone in {@code 战旗.bbmodel}.
	 * The entity root sits below it so this point can stay on the ground.
	 */
	public static final double LOCATOR_HEIGHT = 39.0D / 16.0D;

	private static final EntityDataAccessor<Float> VISUAL_YAW =
			SynchedEntityData.defineId(
					WarBannerEntity.class, EntityDataSerializers.FLOAT);
	private static final RawAnimation CLOSE =
			RawAnimation.begin().thenPlayAndHold("close");
	private static final RawAnimation OPEN =
			RawAnimation.begin().thenPlayAndHold("open");
	private static final RawAnimation IDLE =
			RawAnimation.begin().thenLoop("idle");

	private final AnimatableInstanceCache animationCache =
			GeckoLibUtil.createInstanceCache(this);
	private UUID ownerUuid;
	private int lifetimeAge;
	private boolean expirationHandled;

	public WarBannerEntity(EntityType<? extends WarBannerEntity> type, Level world) {
		super(type, world);
		setNoGravity(true);
		setInvulnerable(true);
	}

	public void setOwnerUUID(UUID ownerUuid) {
		this.ownerUuid = ownerUuid;
	}

	public UUID getOwnerUuid() {
		return ownerUuid;
	}

	public int remainingLifetimeTicks() {
		return Math.max(0, LIFETIME_TICKS - lifetimeAge);
	}

	public void setVisualYaw(float yaw) {
		entityData.set(VISUAL_YAW, Mth.wrapDegrees(yaw));
	}

	/**
	 * Uses a dedicated float instead of the entity spawn-packet angle so every
	 * renderer receives the authored direction without horizontal quantization.
	 */
	public float visualYaw() {
		float yaw = entityData.get(VISUAL_YAW);
		return Float.isFinite(yaw) ? yaw : Mth.wrapDegrees(getYRot());
	}

	@Override
	public void tick() {
		super.tick();
		setDeltaMovement(0.0D, 0.0D, 0.0D);
		if (level().isClientSide()) {
			return;
		}
		lifetimeAge++;
		if (ownerKeepsBannerActive()
				&& lifetimeAge > CLOSE_TICKS + OPEN_TICKS) {
			// Spending time inside the active aura suspends, rather than resets,
			// the remaining lifetime.
			lifetimeAge = CLOSE_TICKS + OPEN_TICKS;
		}
		if (level() instanceof ServerLevel world
				&& tickCount >= CLOSE_TICKS + OPEN_TICKS
				&& lifetimeAge < LIFETIME_TICKS - SPARK_MAX_AGE_TICKS
				&& tickCount % SPARK_INTERVAL_TICKS == 0) {
			spawnAuraSparks(world);
		}
		if (tickCount % 5 == 0) {
			applyAura();
		}
		if (lifetimeAge >= LIFETIME_TICKS && !expirationHandled) {
			expirationHandled = true;
			TkGunServer.onWarBannerExpired(this);
			discard();
		}
	}

	private void spawnAuraSparks(ServerLevel world) {
		Vec3 center = new Vec3(
				getX(), getY() + LOCATOR_HEIGHT, getZ());
		for (int index = 0; index < SPARKS_PER_INTERVAL; index++) {
			double angle = random.nextDouble() * Mth.TWO_PI;
			// Square-root radial sampling distributes sparks uniformly over
			// the aura disk instead of clustering around the banner pole.
			double radius = Math.sqrt(random.nextDouble()) * AURA_RADIUS;
			double x = center.x + Math.cos(angle) * radius;
			double z = center.z + Math.sin(angle) * radius;
			double y = center.y + 0.03D + random.nextDouble() * 0.18D;
			world.sendParticles(TkGunParticles.WAR_BANNER_SPARK,
					x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
		}
	}

	private void applyAura() {
		if (!(level() instanceof ServerLevel world)) {
			return;
		}
		int remaining = Math.max(1, LIFETIME_TICKS - lifetimeAge);
		Player bannerOwner = owner();
		boolean ownerCharged = bannerOwner != null
				&& ArmorUpgradeData.hasWardenSkill(
						bannerOwner, ArmorUpgradeData.WardenSkill.CHARGED_BANNER);
		for (LivingEntity target : world.getEntitiesOfClass(
				LivingEntity.class,
				getBoundingBox().inflate(AURA_RADIUS),
				this::isFriendly)) {
			Vec3 auraCenter = new Vec3(
					getX(), getY() + LOCATOR_HEIGHT, getZ());
			if (target.position().distanceToSqr(auraCenter)
					> AURA_RADIUS * AURA_RADIUS) {
				continue;
			}
			int absorptionAmp = 0;
			if (ownerCharged && target == bannerOwner) {
				MobEffectInstance current =
						target.getEffect(MobEffects.ABSORPTION);
				if (current != null && current.getAmplifier() >= 1) {
					absorptionAmp = 1;
				}
			}
			target.addEffect(new MobEffectInstance(
					MobEffects.ABSORPTION, remaining, absorptionAmp,
					true, false, true));
			target.addEffect(new MobEffectInstance(
					MobEffects.DAMAGE_BOOST, remaining, 0,
					true, false, true));
		}
	}

	private boolean isFriendly(LivingEntity candidate) {
		if (!candidate.isAlive() || candidate.isSpectator()) {
			return false;
		}
		if (candidate instanceof Player) {
			return true;
		}
		Player owner = owner();
		if (CombatTargeting.isFriendlyTo(candidate, owner)) {
			return true;
		}
		if (owner == null) {
			return false;
		}
		if (candidate instanceof TamableAnimal pet
				&& ownerUuid != null
				&& ownerUuid.equals(pet.getOwnerUUID())) {
			return true;
		}
		return candidate instanceof MoltenGolemEntity golem
				&& golem.isOwner(owner);
	}

	private Player owner() {
		if (!(level() instanceof ServerLevel world) || ownerUuid == null) {
			return null;
		}
		ServerPlayer player = world.getServer()
				.getPlayerList().getPlayer(ownerUuid);
		return player != null && player.isAlive() ? player : null;
	}

	public boolean isOwnerAuraActive() {
		return isOwnerInsideAura();
	}

	private boolean isOwnerInsideAura() {
		Player owner = owner();
		if (owner == null) {
			return false;
		}
		ItemStack backpack = BackpackPlatform.stack(owner);
		if (!BackpackUpgradeData.canUseLauncher(backpack)
				|| BackpackUpgradeData.launcherType(backpack)
						!= BackpackUpgradeData.LauncherType.BATTLE_BANNER) {
			return false;
		}
		Vec3 center = new Vec3(getX(), getY() + LOCATOR_HEIGHT, getZ());
		return owner.position().distanceToSqr(center)
				<= AURA_RADIUS * AURA_RADIUS;
	}

	private boolean ownerKeepsBannerActive() {
		Player owner = owner();
		return owner != null
				&& isOwnerInsideAura()
				&& ArmorUpgradeData.hasWardenSkill(
						owner, ArmorUpgradeData.WardenSkill.CHARGED_BANNER);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isInvulnerableTo(DamageSource source) {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(VISUAL_YAW, Float.NaN);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag nbt) {
		ownerUuid = nbt.contains("Owner")
				? NbtUtils.loadUUID(nbt.get("Owner")) : null;
		tickCount = nbt.getInt("BannerAge");
		lifetimeAge = nbt.contains("BannerLifetimeAge")
				? nbt.getInt("BannerLifetimeAge") : tickCount;
		if (nbt.contains("BannerYaw")) {
			setVisualYaw(nbt.getFloat("BannerYaw"));
		}
		expirationHandled = false;
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag nbt) {
		if (ownerUuid != null) {
			nbt.put("Owner", NbtUtils.createUUID(ownerUuid));
		}
		nbt.putInt("BannerAge", tickCount);
		nbt.putInt("BannerLifetimeAge", lifetimeAge);
		nbt.putFloat("BannerYaw", visualYaw());
	}

	@Override
	public void registerControllers(
			AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<>(this, "banner", 0,
				this::animationPredicate));
	}

	private PlayState animationPredicate(
			AnimationState<WarBannerEntity> state) {
		if (tickCount < CLOSE_TICKS) {
			return state.setAndContinue(CLOSE);
		}
		if (tickCount < CLOSE_TICKS + OPEN_TICKS) {
			return state.setAndContinue(OPEN);
		}
		return state.setAndContinue(IDLE);
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
	}
}
