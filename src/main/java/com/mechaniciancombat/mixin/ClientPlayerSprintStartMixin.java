package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents the vanilla sprint predicate from starting sprint while armed. */
@Mixin(LocalPlayer.class)
public abstract class ClientPlayerSprintStartMixin {
	@Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$blockArmedSprintStart(
			CallbackInfoReturnable<Boolean> cir) {
		LocalPlayer player = (LocalPlayer) (Object) this;
		boolean modSprintOwned = !player.getAbilities().flying
				&& !player.isSpectator()
				&& ((TkGun.holdingGun(player)
						&& (!TkGun.isMeleeWeapon(player)
								|| TkGun.isBasicCombatWeapon(player)))
				|| com.mechaniciancombat.item.MechanicianUndersuitItem
						.canUseArmorDodge(player));
		if ((modSprintOwned && !GunClientState.dashing(player.getId()))
				|| SoulAnchorSkillClientState.nonGunAnchorActive(
						player.getId())) {
			cir.setReturnValue(false);
		}
	}
}
