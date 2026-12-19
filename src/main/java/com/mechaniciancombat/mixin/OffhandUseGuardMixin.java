package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server-side interaction guard for offhand heavy cannons:
 * - When active: blocks main-hand item use so right-click routes to the offhand cannon.
 * - When stowed: blocks offhand item use on the stowed heavy cannon.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class OffhandUseGuardMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "handleUseItem(Lnet/minecraft/network/protocol/game/ServerboundUseItemPacket;)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$rejectStoredOffhandUse(ServerboundUseItemPacket packet,
											 CallbackInfo ci) {
		if (packet.getHand() == InteractionHand.MAIN_HAND
				&& TkGun.isHeavyGunActive(player)) {
			ci.cancel();
			return;
		}
		if (packet.getHand() == InteractionHand.OFF_HAND
				&& TkGun.isHeavyCannon(player.getOffhandItem())
				&& !TkGun.isHeavyGunActive(player)) {
			ci.cancel();
		}
	}
}
