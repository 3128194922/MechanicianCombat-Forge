package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.ShoulderCouplingState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** ShoulderSurfing 5.x event hooks for the Firearm camera coupling contract. */
@Pseudo
@Mixin(targets = "com.github.exopandora.shouldersurfing.client.EventHooks",
		remap = false)
public abstract class ShoulderSurfingCouplingMixin {
	@Inject(method = "isForcingCoupledCamera", at = @At("HEAD"),
			cancellable = true, remap = false)
	private static void mechaniciancombat$forceCameraCoupling(
			CallbackInfoReturnable<Boolean> cir) {
		Minecraft client = Minecraft.getInstance();
		if (ShoulderCouplingState.shouldCoupleCamera(client)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "isUsingItem", at = @At("HEAD"),
			cancellable = true, remap = false)
	private static void mechaniciancombat$decoupleGunItemUse(
			LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null && entity == client.player
				&& client.player.isUsingItem()
				&& ShoulderCouplingState.requiresDecoupledView(client)) {
			cir.setReturnValue(false);
		}
	}
}
