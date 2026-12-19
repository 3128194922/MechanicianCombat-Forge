package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackLauncherRules;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Hides offhand heavy cannons and virtual battle banner icons in first-person hand rendering. */
@Mixin(ItemInHandRenderer.class)
public abstract class OffhandStorageFirstPersonMixin {
	@Shadow
	private ItemStack offHandItem;

	@Redirect(method = "renderHandsWithItems",
			at = @At(value = "FIELD",
					target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;offHandItem:Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mechaniciancombat$hideStoredOffhandField(ItemInHandRenderer renderer) {
		ItemStack offhand = ((OffhandStorageFirstPersonMixin) (Object) renderer).offHandItem;
		if (TkGun.isHeavyCannon(offhand)
				|| BackpackLauncherRules.isVirtualBattleBanner(offhand)) {
			return ItemStack.EMPTY;
		}
		return offhand;
	}
}
