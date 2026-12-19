package com.mechaniciancombat.mixin;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.MinecartRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vanilla minecarts ignore the invisible flag in their dedicated renderer. */
@Mixin(MinecartRenderer.class)
public abstract class InvisibleMinecartRendererMixin {
	@Inject(method = "render(Lnet/minecraft/world/entity/vehicle/AbstractMinecart;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$hideInvisibleMinecart(
			AbstractMinecart entity, float yaw, float tickDelta,
			PoseStack matrices, MultiBufferSource consumers, int light,
			CallbackInfo ci) {
		if (entity.isInvisible()) {
			ci.cancel();
		}
	}
}
