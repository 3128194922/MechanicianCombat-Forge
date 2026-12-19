package com.mechaniciancombat.mixin;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.item.BackpackFireworkData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents only marked backpack rockets from damaging their owner. */
@Mixin(FireworkRocketEntity.class)
public abstract class BackpackFireworkSelfDamageMixin {
	@Redirect(method = "tick",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private void mechaniciancombat$hideColdLaunchParticles(Level world,
			ParticleOptions particle, double x, double y, double z,
			double velocityX, double velocityY, double velocityZ) {
		FireworkRocketEntity rocket = (FireworkRocketEntity) (Object) this;
		if (BackpackFireworkData.preventsSelfDamage(rocket.getItem())) {
			if (rocket.isSilent()
					|| BackpackFireworkData.isTntPayload(rocket.getItem())
					|| rocket.tickCount < 3
					|| (rocket.tickCount % 3) != 0
					|| world.getNearestPlayer(x, y, z, 3.5D, false) != null) {
				return;
			}
		}
		world.addParticle(particle, x, y, z,
				velocityX, velocityY, velocityZ);
	}

	@Inject(method = "dealExplosionDamage", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$detonateTntMissile(CallbackInfo ci) {
		FireworkRocketEntity rocket = (FireworkRocketEntity) (Object) this;
		if (!BackpackFireworkData.isTntPayload(rocket.getItem())) {
			return;
		}
		if (rocket.level() instanceof ServerLevel serverWorld) {
			com.mechaniciancombat.TkGunServer.detonateBackpackTntMissile(serverWorld, rocket);
		}
		ci.cancel();
	}

	@Redirect(method = "dealExplosionDamage",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
	private boolean mechaniciancombat$skipBackpackOwnerDamage(LivingEntity target, DamageSource source, float amount) {
		FireworkRocketEntity rocket = (FireworkRocketEntity) (Object) this;
		if (!CombatTargeting.isTargetable(target)) {
			return false;
		}
		if (BackpackFireworkData.preventsSelfDamage(rocket.getItem())
				&& CombatTargeting.isFriendlyTo(
						target, rocket.getOwner())) {
			return false;
		}
		boolean damaged = target.hurt(source, amount);
		if (damaged
				&& BackpackFireworkData.preventsSelfDamage(rocket.getItem())
				&& rocket.getOwner() instanceof net.minecraft.server.level.ServerPlayer owner) {
			com.mechaniciancombat.TkGunServer.sendHitConfirmation(owner, true,
					net.minecraft.sounds.SoundEvents.TRIDENT_HIT.getLocation(),
					1.0F, 2.0F);
		}
		return damaged;
	}
}
