package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 手持枪械时滚轮改为切换该枪弹仓槽位，不再切快捷栏。 */
@Mixin(MouseHandler.class)
public abstract class GunAmmoScrollMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$switchAmmoOnScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		if (yOffset == 0.0D || client.player == null || client.screen != null
				|| !TkGun.holdingGun(client.player)
				|| TkGun.isMeleeWeapon(client.player)) {
			return;
		}
		com.mechaniciancombat.client.AmmoInfoHud.wheel(yOffset > 0.0D ? 1 : -1);
		ci.cancel();
	}
}
