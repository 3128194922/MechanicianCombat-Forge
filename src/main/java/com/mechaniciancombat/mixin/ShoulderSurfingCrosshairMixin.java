package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.HelmetClientState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hide ShoulderSurfing's vanilla-style static crosshair while holding the gun. */
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.CrosshairRenderer",
		remap = false)
public abstract class ShoulderSurfingCrosshairMixin {
	@Inject(method = "doRenderCrosshair", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$hideShoulderCrosshair(CallbackInfoReturnable<Boolean> cir) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null && TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player)
				&& (HelmetClientState.isVisorOccluded(client.player)
						|| com.mechaniciancombat.client.GunClientState.isMortar(
								client.player.getId()))) {
			cir.setReturnValue(false);
		}
	}
}

