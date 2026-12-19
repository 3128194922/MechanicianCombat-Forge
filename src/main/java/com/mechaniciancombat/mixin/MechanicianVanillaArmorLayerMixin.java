package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.MechanicianArmorItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.model.HumanoidModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mechanician armor is rendered by NeoMechanicianArmorRenderLayer. Suppress
 * vanilla's netherite-style armor layer so both models are never visible at
 * once.
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class MechanicianVanillaArmorLayerMixin {
	@Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;"
			+ "Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;"
			+ "Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$skipVanillaArmorSlot(PoseStack matrices,
			MultiBufferSource consumers, LivingEntity entity,
			EquipmentSlot slot, int light, HumanoidModel<?> model,
			CallbackInfo ci) {
		ItemStack stack = entity.getItemBySlot(slot);
		if (stack.getItem() instanceof MechanicianArmorItem) {
			ci.cancel();
		}
	}
}
