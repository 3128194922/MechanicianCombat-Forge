package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gun animations own the pose; the sneak key remains available for focus input. */
@Mixin(Entity.class)
public abstract class GunCrouchPoseGuardMixin {
	@Inject(method = "isCrouching()Z", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressVanillaCrouch(CallbackInfoReturnable<Boolean> cir) {
		Entity self = (Entity) (Object) this;
		if (self instanceof Player player && TkGun.holdingGun(player)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "setShiftKeyDown(Z)V", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressCrouchFlag(boolean sneaking, CallbackInfo ci) {
		Entity self = (Entity) (Object) this;
		if (sneaking && self instanceof Player player && TkGun.holdingGun(player)) {
			ci.cancel();
		}
	}
}
