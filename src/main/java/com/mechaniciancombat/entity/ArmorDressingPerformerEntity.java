package com.mechaniciancombat.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Fixed-model, fixed-animation performer for the dressing sequence. */
public final class ArmorDressingPerformerEntity extends Entity
		implements GeoEntity {
	private static final EntityDataAccessor<Float> DISPLAY_TIME =
			SynchedEntityData.defineId(ArmorDressingPerformerEntity.class,
					EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Long> START_TICK =
			SynchedEntityData.defineId(ArmorDressingPerformerEntity.class,
					EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Integer> PLAYER_ID =
			SynchedEntityData.defineId(ArmorDressingPerformerEntity.class,
					EntityDataSerializers.INT);
	private static final EntityDataAccessor<String> ANIMATION_NAME =
			SynchedEntityData.defineId(ArmorDressingPerformerEntity.class,
					EntityDataSerializers.STRING);
	private final AnimatableInstanceCache animationCache =
			GeckoLibUtil.createInstanceCache(this);

	public ArmorDressingPerformerEntity(
			EntityType<? extends ArmorDressingPerformerEntity> type,
			Level world) {
		super(type, world);
		setNoGravity(true);
		setSilent(true);
	}

	@Override
	public void registerControllers(
			AnimatableManager.ControllerRegistrar controllers) {
		// Rendering evaluates the authored clip directly from entity age.
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return animationCache;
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
	public boolean isPickable() {
		return false;
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(DISPLAY_TIME, -1.0F);
		entityData.define(START_TICK, -1L);
		entityData.define(PLAYER_ID, -1);
		entityData.define(ANIMATION_NAME, "盔甲着装");
	}

	public void setDisplayTime(float seconds) {
		entityData.set(DISPLAY_TIME, seconds);
	}

	public float displayTime() {
		return entityData.get(DISPLAY_TIME);
	}

	public void setStartTick(long tick) {
		entityData.set(START_TICK, tick);
	}

	public long startTick() {
		return entityData.get(START_TICK);
	}

	public void setPlayerId(int playerId) {
		entityData.set(PLAYER_ID, playerId);
	}

	public int playerId() {
		return entityData.get(PLAYER_ID);
	}

	public void setAnimationName(String animationName) {
		entityData.set(ANIMATION_NAME, animationName);
	}

	public String animationName() {
		return entityData.get(ANIMATION_NAME);
	}

	public double animationSeconds(float partialTick) {
		if (displayTime() >= 0.0F) {
			return displayTime();
		}
		if (startTick() >= 0L && level() != null) {
			return (Math.max(0L,
					level().getGameTime() - startTick()) + partialTick)
					/ 20.0D;
		}
		return (tickCount + partialTick) / 20.0D;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag nbt) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag nbt) {
	}
}
