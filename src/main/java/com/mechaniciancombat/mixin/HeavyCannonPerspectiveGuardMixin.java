package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.TkGunClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.CameraType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Heavy cannons have no first-person rig or animation; skip {@link CameraType#FIRST_PERSON}
 * cleanly when cycling F5 or when an external call tries to enter first person while
 * wielding a heavy cannon, redirecting straight to over-the-shoulder / third-person back.
 */
@Mixin(Options.class)
public abstract class HeavyCannonPerspectiveGuardMixin {
	@Unique
	private boolean mechaniciancombat$redirectingPerspective;

	@Inject(method = "setCameraType(Lnet/minecraft/client/CameraType;)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$skipFirstPersonForHeavyCannon(
			CameraType perspective, CallbackInfo ci) {
		if (mechaniciancombat$redirectingPerspective
				|| perspective != CameraType.FIRST_PERSON) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (!TkGunClient.isHeavyCannonPerspectiveLocked(client)) {
			return;
		}
		ci.cancel();
		mechaniciancombat$redirectingPerspective = true;
		try {
			TkGunClient.redirectHeavyCannonFromFirstPerson(client);
		} finally {
			mechaniciancombat$redirectingPerspective = false;
		}
	}
}
