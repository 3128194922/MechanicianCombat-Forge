package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side interaction routing for offhand heavy cannons:
 * - While heavy cannon stance is active, pass main-hand item/block interactions
 *   so right-click seamlessly falls through to the offhand cannon's aim action.
 * - While stowed, pass offhand interactions so the stowed cannon never triggers.
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class OffhandUseGuardClientMixin {
	@Inject(method = "useItem(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$routeHeavyCannonItemUse(Player player, InteractionHand hand,
														   CallbackInfoReturnable<InteractionResult> cir) {
		if (hand == InteractionHand.MAIN_HAND && TkGun.isHeavyGunActive(player)) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		if (hand == InteractionHand.OFF_HAND
				&& TkGun.isHeavyCannon(player.getOffhandItem())
				&& !TkGun.isHeavyGunActive(player)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}

	@Inject(method = "useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$routeHeavyCannonBlockUse(LocalPlayer player,
															InteractionHand hand,
															BlockHitResult hitResult,
															CallbackInfoReturnable<InteractionResult> cir) {
		if (hand == InteractionHand.MAIN_HAND && TkGun.isHeavyGunActive(player)) {
			cir.setReturnValue(InteractionResult.PASS);
			return;
		}
		if (hand == InteractionHand.OFF_HAND
				&& TkGun.isHeavyCannon(player.getOffhandItem())
				&& !TkGun.isHeavyGunActive(player)) {
			cir.setReturnValue(InteractionResult.PASS);
		}
	}
}
