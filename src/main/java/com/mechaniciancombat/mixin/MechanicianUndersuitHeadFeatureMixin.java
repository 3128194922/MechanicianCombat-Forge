package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents a plain helmet-slot item icon being drawn on the player's head. */
@Mixin(CustomHeadLayer.class)
public abstract class MechanicianUndersuitHeadFeatureMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;"
			+ "FFFFFF)V", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$hideUndersuitItemIcon(
			PoseStack matrices, MultiBufferSource consumers,
			int light, LivingEntity entity, float limbAngle,
			float limbDistance, float tickDelta, float animationProgress,
			float yHeadRot, float headPitch, CallbackInfo ci) {
		if (entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD)
				.getItem() instanceof MechanicianUndersuitItem) {
			ci.cancel();
		}
	}
}
