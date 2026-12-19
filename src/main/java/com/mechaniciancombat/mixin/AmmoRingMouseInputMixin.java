package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.TkGunClient;
import net.minecraft.client.MouseHandler;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures the mouse press before vanilla input state and focus locks run. */
@Mixin(MouseHandler.class)
public abstract class AmmoRingMouseInputMixin {
	@Inject(method = "onPress(JIII)V", at = @At("HEAD"))
	private void mechaniciancombat$captureAmmoRingMouse(
			long window, int button, int action, int modifiers,
			CallbackInfo ci) {
		if (action == GLFW.GLFW_PRESS) {
			TkGunClient.handleAmmoRingRawInput(
					InputConstants.Type.MOUSE.getOrCreate(button));
		}
	}
}
