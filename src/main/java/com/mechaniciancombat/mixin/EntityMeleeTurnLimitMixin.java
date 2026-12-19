package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.ThunderHammerExAimController;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents mouse look events from bypassing the shared melee yaw budget. */
@Mixin(Entity.class)
public abstract class EntityMeleeTurnLimitMixin {
	@Inject(method = "turn", at = @At("TAIL"), remap = false)
	private void mechaniciancombat$limitMeleeLookChange(
			double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer player) {
			ThunderHammerExAimController.clampAfterLookChange(player);
		}
	}
}
