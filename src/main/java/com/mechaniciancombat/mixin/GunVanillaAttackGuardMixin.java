package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevent vanilla doAttack from starting a hand swing before the gun melee
 * packet is handled. Injecting at attackEntity is too late for the animation.
 */
@Mixin(Minecraft.class)
public abstract class GunVanillaAttackGuardMixin {
	@Inject(method = "startAttack()Z", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressVanillaAttack(CallbackInfoReturnable<Boolean> cir) {
		Minecraft client = (Minecraft) (Object) this;
		if (client.player != null && TkGun.holdingGun(client.player)) {
			cir.setReturnValue(false);
		}
	}

	/** Continuous left-click block breaking bypasses doAttack and swings the hand. */
	@Inject(method = "continueAttack(Z)V", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressBlockBreaking(boolean breaking, CallbackInfo ci) {
		Minecraft client = (Minecraft) (Object) this;
		if (client.player != null && TkGun.holdingGun(client.player)) {
			ci.cancel();
		}
	}

	/** Block vanilla right-click item/block use while braced in focus or mortar mode. */
	@Inject(method = "startUseItem()V", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressFocusItemUse(CallbackInfo ci) {
		Minecraft client = (Minecraft) (Object) this;
		if (client.player == null || !TkGun.holdingGun(client.player)) {
			return;
		}
		int playerId = client.player.getId();
		if (com.mechaniciancombat.client.GunClientState.focusMovementLocked(playerId)
				|| com.mechaniciancombat.client.GunClientState.isMortar(playerId)) {
			ci.cancel();
		}
	}
}
