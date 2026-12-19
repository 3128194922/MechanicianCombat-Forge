package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackLauncherRules;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides vanilla held items while the GeckoLib weapon rig owns the pose, and
 * hides stowed offhand heavy cannons (leaving shields/torches visible).
 */
@Mixin(ItemInHandLayer.class)
public abstract class OffhandStorageThirdPersonMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$hideHeldItemsWhileHoldingGun(PoseStack matrices,
			MultiBufferSource consumers, int light, LivingEntity entity,
			float limbAngle, float limbDistance, float tickDelta,
			float animationProgress, float yHeadRot, float headPitch,
			CallbackInfo ci) {
		if (entity instanceof Player player && TkGun.holdingGun(player)) {
			ci.cancel();
		}
	}

	@Redirect(method = "render",
			at = @At(value = "INVOKE",
					target = "Lnet/minecraft/world/entity/LivingEntity;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mechaniciancombat$hideStoredOffhandThirdPerson(LivingEntity entity) {
		ItemStack offhand = entity.getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND);
		if (TkGun.isHeavyCannon(offhand)
				|| BackpackLauncherRules.isVirtualBattleBanner(offhand)) {
			return ItemStack.EMPTY;
		}
		return offhand;
	}
}
