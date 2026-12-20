package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.HelmetClientState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hide ShoulderSurfing 5.x crosshair layers while the helmet visor or mortar owns the view. */
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.renderer.CrosshairRenderer",
		remap = false)
public abstract class ShoulderSurfingModernCrosshairMixin {
	@Inject(method = "isCrosshairVisible", at = @At("HEAD"),
			cancellable = true, remap = false)
	private void mechaniciancombat$hideCrosshair(CallbackInfoReturnable<Boolean> cir) {
		if (shouldHide()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isObstructionCrosshairVisible", at = @At("HEAD"),
			cancellable = true, remap = false)
	private void mechaniciancombat$hideObstructionCrosshair(
			CallbackInfoReturnable<Boolean> cir) {
		if (shouldHide()) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isObstructionIndicatorVisible", at = @At("HEAD"),
			cancellable = true, remap = false)
	private void mechaniciancombat$hideObstructionIndicator(
			CallbackInfoReturnable<Boolean> cir) {
		if (shouldHide()) {
			cir.setReturnValue(false);
		}
	}

	private static boolean shouldHide() {
		Minecraft client = Minecraft.getInstance();
		return client.player != null && TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player)
				&& (HelmetClientState.isVisorOccluded(client.player)
						|| com.mechaniciancombat.client.GunClientState.isMortar(
								client.player.getId()));
	}
}
