package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunTooltipState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 标记 HandledScreen 当前悬停的是枪械，供 tooltip 背景渲染器替换背景。 */
@Mixin(AbstractContainerScreen.class)
public abstract class GunTooltipScreenMixin {
	@Shadow
	protected Slot hoveredSlot; // focusedSlot

	@Inject(method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("HEAD"))
	private void mechaniciancombat$markGunTooltip(GuiGraphics context, int mouseX, int mouseY, CallbackInfo ci) {
		GunTooltipState.set(hoveredSlot != null && hoveredSlot.hasItem()
				&& TkGun.isGun(hoveredSlot.getItem()));
	}

	@Inject(method = "renderTooltip(Lnet/minecraft/client/gui/GuiGraphics;II)V", at = @At("RETURN"))
	private void mechaniciancombat$clearGunTooltip(GuiGraphics context, int mouseX, int mouseY, CallbackInfo ci) {
		GunTooltipState.set(false);
	}
}
