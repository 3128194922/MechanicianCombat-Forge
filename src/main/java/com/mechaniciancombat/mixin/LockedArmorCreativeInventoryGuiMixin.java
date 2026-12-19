package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.LockedArmorGuiOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class LockedArmorCreativeInventoryGuiMixin {
	@Inject(method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V",
			at = @At("TAIL"))
	private void mechaniciancombat$drawLockedArmorGui(
			GuiGraphics context, float delta, int mouseX, int mouseY,
			CallbackInfo ci) {
		LockedArmorGuiOverlay.render(context, this);
	}
}
