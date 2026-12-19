package com.mechaniciancombat.mixin;

import com.mechaniciancombat.ArmorDamageReduction;
import com.mechaniciancombat.TkGunServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scales the fully calculated damage before absorption and health loss. */
@Mixin(LivingEntity.class)
public abstract class PlayerDamageReductionMixin {
	@Inject(method = "knockback", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$cancelDodgeDashKnockback(
			double strength, double x, double z, CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player
				&& TkGunServer.isDodgeOrDashKnockbackImmune(player)) {
			ci.cancel();
		}
	}

	@ModifyVariable(method = "actuallyHurt", at = @At("HEAD"),
			argsOnly = true, index = 2)
	private float mechaniciancombat$reduceThunderHammerExChargeDamage(
			float amount) {
		if (!((Object) this instanceof ServerPlayer player)) {
			return amount;
		}
		return TkGunServer.applyThunderHammerExChargeDamageReduction(
				player, amount);
	}

	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
	private void mechaniciancombat$applySuitDamageReduction(
			DamageSource source, float amount,
			CallbackInfoReturnable<Float> callback) {
		if ((Object) this instanceof ServerPlayer player) {
			callback.setReturnValue(ArmorDamageReduction.applyIncoming(
					player, source, callback.getReturnValue()));
		}
	}
}
