package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gun attacks are server-authoritative. The intermediary target keeps this safe
 * for the offline build, which does not ship a Mixin refMap.
 */
@Mixin(value = MultiPlayerGameMode.class, priority = 900)
public abstract class GunMeleeAttackGuardMixin {
	@Inject(method = "attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressNativeAttack(Player player, Entity target, CallbackInfo ci) {
		if (TkGun.holdingGun(player)) {
			ci.cancel();
		}
	}
}
