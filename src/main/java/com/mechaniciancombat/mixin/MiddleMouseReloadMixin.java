package com.mechaniciancombat.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While holding a gun, the vanilla Pick Block key belongs to the ammo ring. */
@Mixin(Minecraft.class)
public abstract class MiddleMouseReloadMixin {
	@Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$pickItemOpensAmmoRing(CallbackInfo ci) {
		Minecraft client = (Minecraft) (Object) this;
		if (com.mechaniciancombat.client.TkGunClient
				.openAmmoRingFromPickBlock(client)) {
			ci.cancel();
		}
	}
}
