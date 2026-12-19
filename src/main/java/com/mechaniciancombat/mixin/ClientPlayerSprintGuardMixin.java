package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Blocks vanilla sprint initiation while a gun is held. The post-roll dash
 * window remains allowed because it is driven by GunClientState rather than
 * the double-tap or sprint-key input.
 */
@Mixin(Entity.class)
public abstract class ClientPlayerSprintGuardMixin {
	@Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$blockReadySprint(boolean sprinting,
			CallbackInfo ci) {
		Entity entity = (Entity) (Object) this;
		if (sprinting && entity instanceof LocalPlayer player) {
			boolean anchorReady =
					SoulAnchorSkillClientState.ready(player.getId());
			boolean nonGunAnchor =
					SoulAnchorSkillClientState.nonGunAnchorActive(
							player.getId());
			boolean modSprintOwned = !player.getAbilities().flying
					&& !player.isSpectator()
					&& ((TkGun.holdingGun(player)
							&& (!TkGun.isMeleeWeapon(player)
									|| TkGun.isBasicCombatWeapon(player)))
					|| com.mechaniciancombat.item.MechanicianUndersuitItem
							.canUseArmorDodge(player));
			boolean vanillaSprintBlocked = modSprintOwned
					&& !GunClientState.dashing(player.getId());
			if (anchorReady || nonGunAnchor || vanillaSprintBlocked) {
				ci.cancel();
			}
		}
	}
}
