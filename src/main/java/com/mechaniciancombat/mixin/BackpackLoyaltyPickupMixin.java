package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.item.BackpackAmmoData;
import com.mechaniciancombat.item.BackpackLauncherRules;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Loyalty returns backpack-launched tridents to the occupied offhand first. */
@Mixin(ThrownTrident.class)
public abstract class BackpackLoyaltyPickupMixin {
	@Inject(method = "tryPickup(Lnet/minecraft/world/entity/player/Player;)Z",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$returnLoyaltyToLauncherStorage(
			net.minecraft.world.entity.player.Player player,
			CallbackInfoReturnable<Boolean> cir) {
		ThrownTrident trident = (ThrownTrident) (Object) this;
		if (com.mechaniciancombat.FloatingTridentService.isFloatingTrident(trident)) {
			cir.setReturnValue(false);
			return;
		}
		if (!(player instanceof ServerPlayer serverPlayer)
				|| trident.getOwner() != player
				|| !TkGunServer.isBackpackProjectile(trident)
				|| !BackpackLauncherRules.hasActiveLauncher(player)
				|| !(player.level() instanceof ServerLevel world)) {
			return;
		}
		ItemStack weapon = ((com.mechaniciancombat.mixin.TridentEntityAccessor)
				(Object) trident).mechaniciancombat$getTridentItem();
		int loyalty = EnchantmentHelper.getItemEnchantmentLevel(
				Enchantments.LOYALTY, weapon);
		if (loyalty <= 0) {
			return;
		}

		ItemStack returned = weapon.copyWithCount(1);
		boolean accepted = BackpackAmmoData.storeIncoming(serverPlayer, returned);
		if (accepted) {
			// Return the Loyalty trident cleanly into backpack ammo storage
			// without refunding free turret charges, preserving the 3s/1.5s CD.
			cir.setReturnValue(true);
		}
	}
}
