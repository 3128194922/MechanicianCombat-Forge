package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.HelmetClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide the vanilla HUD crosshair while the MechanicianCombat gun is held. */
@Mixin(Gui.class)
public abstract class VanillaCrosshairMixin {
	@Inject(method = "renderCrosshair",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$hideVanillaCrosshair(GuiGraphics context,
											CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null && TkGun.holdingGun(client.player)
				&& !TkGun.isMeleeWeapon(client.player)
				&& (HelmetClientState.isVisorOccluded(client.player)
						|| com.mechaniciancombat.client.GunClientState.isMortar(
								client.player.getId()))) {
			ci.cancel();
		}
	}
}

