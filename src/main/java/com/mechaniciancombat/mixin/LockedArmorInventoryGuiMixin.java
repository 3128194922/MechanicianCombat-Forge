package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.LockedArmorGuiOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class LockedArmorInventoryGuiMixin {
	@Shadow
	protected int leftPos;
	@Shadow
	protected int topPos;

	@Inject(method = "render", at = @At("TAIL"))
	private void tkgun$drawLockedArmorGui(GuiGraphics graphics, int mouseX,
			int mouseY, float partialTick, CallbackInfo ci) {
		LockedArmorGuiOverlay.render(graphics,
				(AbstractContainerScreen<?>) (Object) this, leftPos, topPos);
	}
}
