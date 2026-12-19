package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.TkGunClient;
import net.minecraft.client.KeyboardHandler;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures a rebound keyboard ammo-ring key before vanilla input locks run. */
@Mixin(KeyboardHandler.class)
public abstract class AmmoRingKeyboardInputMixin {
	@Inject(method = "keyPress(JIIII)V", at = @At("HEAD"))
	private void mechaniciancombat$captureAmmoRingKey(
			long window, int key, int scancode, int action, int modifiers,
			CallbackInfo ci) {
		if (action == GLFW.GLFW_PRESS) {
			TkGunClient.handleAmmoRingRawInput(
					InputConstants.Type.KEYSYM.getOrCreate(key));
		}
	}
}
