package com.mechaniciancombat.entity;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

/** Short-lived visual marker for a turret bolt penetrating a living entity. */
public final class SteelArrowImpactEntity extends Entity {
	public static final int LIFETIME_TICKS = 9;

	public SteelArrowImpactEntity(
			EntityType<? extends SteelArrowImpactEntity> type, Level world) {
		super(type, world);
		setNoGravity(true);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && tickCount >= LIFETIME_TICKS) {
			discard();
		}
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
	public void move(MoverType movementType, Vec3 movement) {
		// Visual-only marker.
	}

	@Override
	protected void defineSynchedData() {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag nbt) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag nbt) {
	}
}
