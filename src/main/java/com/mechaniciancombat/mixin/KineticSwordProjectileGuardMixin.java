package com.mechaniciancombat.mixin;

import com.mechaniciancombat.CombatTargeting;
import com.mechaniciancombat.TkGunServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents external projectiles from colliding during sword special branches
 *  and prevents backpack-launched projectiles from hitting friendly/non-targetable entities. */
@Mixin(Projectile.class)
public abstract class KineticSwordProjectileGuardMixin {
	@Inject(method = "canHitEntity(Lnet/minecraft/world/entity/Entity;)Z",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$ignoreSwordSpecialPlayer(
			Entity target, CallbackInfoReturnable<Boolean> cir) {
		Projectile projectile = (Projectile) (Object) this;
		if (projectile.getTags().contains(CombatTargeting.BACKPACK_PROJECTILE_TAG)
				&& (!CombatTargeting.isTargetable(target)
						|| CombatTargeting.isFriendlyTo(target, projectile.getOwner()))) {
			cir.setReturnValue(false);
			return;
		}
		if (!(target instanceof ServerPlayer player)) {
			return;
		}
		if (TkGunServer.shouldProjectileIgnoreSwordSpecialPlayer(
				player, projectile)) {
			cir.setReturnValue(false);
		}
	}
}
