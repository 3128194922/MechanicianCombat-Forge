package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.TkGunClient;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the backpack action key authoritative when another mod binds a roll
 * action to the same physical key and polls its KeyMapping directly.
 */
@Mixin(KeyMapping.class)
public abstract class BackpackActionKeyReservationMixin {
	@Shadow
	private boolean isDown;

	@Inject(method = "setDown", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$reserveBackpackActionKey(boolean down,
			CallbackInfo ci) {
		KeyMapping mapping = (KeyMapping) (Object) this;
		if (TkGunClient.shouldSuppressRollKeyMapping(mapping)) {
			this.isDown = false;
			ci.cancel();
		}
	}
}
