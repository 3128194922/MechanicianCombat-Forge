package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGunServer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs banner resurrection only after vanilla main-hand/offhand totems have
 * declined the lethal hit. Chest module resurrection resolves earlier.
 */
@Mixin(ServerPlayer.class)
public abstract class LivingEntityBannerTotemMixin {
	@Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$tryBannerTotem(DamageSource source,
			CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player
				&& TkGunServer.tryUseBannerTotem(player, source)) {
			ci.cancel();
		}
	}
}
