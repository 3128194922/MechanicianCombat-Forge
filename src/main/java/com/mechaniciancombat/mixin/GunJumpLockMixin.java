package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.GunJumpRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While carrying the gun, the jump key is suppressed in every state without feedback. */
@Mixin(KeyboardInput.class)
public abstract class GunJumpLockMixin {
	@Inject(method = "tick(ZF)V", at = @At("TAIL"))
	private void mechaniciancombat$lockJump(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		boolean jumpPressed = client.player != null && client.screen == null
				&& client.options.keyJump.isDown();
		if (jumpPressed) {
			com.mechaniciancombat.client.JumpBackpackClientState.handleJumpKey(
					client, true);
		}
		if (!jumpPressed || GunJumpRules.canJump(client)) {
			return;
		}
		KeyboardInput self = (KeyboardInput) (Object) this;
		self.jumping = false;
	}
}
