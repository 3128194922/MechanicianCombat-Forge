package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents Combat Roll from physically rolling while the gun state machine owns the dodge sequence. */
@Pseudo
@Mixin(targets = "net.combatroll.internals.RollManager", remap = false)
public abstract class CombatRollInputGuardMixin {
	@Inject(method = "isRollAvailable", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$guardDodgeSequence(Player player,
										  CallbackInfoReturnable<Boolean> cir) {
		if (!(player instanceof LocalPlayer)) {
			return;
		}
		if (com.mechaniciancombat.client.TkGunClient
				.isBackpackCombatRollConflict()) {
			cir.setReturnValue(false);
			return;
		}
		if (com.mechaniciancombat.item.MechanicianUndersuitItem
				.isWearingFullSet(player) || TkGun.holdingGun(player)) {
			// Mod dodge is merged onto the sprint key; suppress Combat Roll's
			// separate roll trigger while wearing full armor or holding a mod weapon.
			cir.setReturnValue(false);
			return;
		}
		boolean holdingGun = TkGun.holdingGun(player);
		if (holdingGun && (GunClientState.combatRollSuppressed(player.getId())
				|| SoulAnchorSkillClientState.chainSlideLocksDodge(player.getId()))) {
			cir.setReturnValue(false);
			return;
		}
		if (!holdingGun
				&& com.mechaniciancombat.item.MechanicianUndersuitItem
						.canUseArmorDodge(player)
				&& GunClientState.armorDodgeLocked(player.getId())) {
			cir.setReturnValue(false);
		}
	}
}
