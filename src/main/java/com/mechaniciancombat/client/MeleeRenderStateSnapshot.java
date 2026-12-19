package com.mechaniciancombat.client;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** Mutable entity fields saved while a frozen target is rendered. */
public record MeleeRenderStateSnapshot(double x, double y, double z,
		double xo, double yo, double zo,
		float yaw, float pitch, float yRotO, float xRotO,
		float yHeadRot, float yBodyRot, float prevHeadYaw, float yBodyRotO) {
	public static MeleeRenderStateSnapshot capture(Entity entity) {
		return new MeleeRenderStateSnapshot(entity.getX(), entity.getY(), entity.getZ(),
				entity.xo, entity.yo, entity.zo,
				entity.getYRot(), entity.getXRot(), entity.yRotO, entity.xRotO,
				entity instanceof LivingEntity living ? living.getYHeadRot() : entity.getYRot(),
				entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot(),
				entity instanceof LivingEntity living ? living.yHeadRotO : entity.yRotO,
				entity instanceof LivingEntity living ? living.yBodyRotO : entity.yRotO);
	}
}
