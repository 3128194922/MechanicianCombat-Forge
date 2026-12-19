package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.HelmetScreenCoverAnimation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the visor effect after container screens and their tooltips. */
@Mixin(Screen.class)
public abstract class HelmetScreenGuiMixin {
	@Inject(method = "renderWithTooltip", at = @At("TAIL"))
	private void mechaniciancombat$renderHelmetScreenOverGui(
			GuiGraphics context, int mouseX, int mouseY, float delta,
			CallbackInfo callback) {
		HelmetScreenCoverAnimation.render(context, delta);
	}
}
