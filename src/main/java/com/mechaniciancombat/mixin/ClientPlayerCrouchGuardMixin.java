package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.JumpBackpackClientState;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ClientPlayerEntity overrides both sneak queries, so guards on Entity alone
 * never affect local camera eye-height and player-model pose selection.
 */
@Mixin(LocalPlayer.class)
public abstract class ClientPlayerCrouchGuardMixin {
	@Inject(method = "isShiftKeyDown()Z", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressClientSneaking(CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		if (TkGun.holdingGun(player)
				|| JumpBackpackClientState.suppressSneakPose(
						player.getId())
				|| SoulAnchorSkillClientState.suppressSneakPose(
						player.getId())) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isCrouching()Z", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$suppressClientSneakingPose(CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		if (TkGun.holdingGun(player)
				|| JumpBackpackClientState.suppressSneakPose(
						player.getId())
				|| SoulAnchorSkillClientState.suppressSneakPose(
						player.getId())) {
			cir.setReturnValue(false);
		}
	}
}
