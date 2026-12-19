package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.MeleeImpactClientState;
import net.minecraft.client.renderer.GameRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class MeleeCameraShakeMixin {
	@Inject(method = "bobHurt(Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("HEAD"))
	private void mechaniciancombat$applyMeleeCameraShake(PoseStack matrices, float tickDelta,
			CallbackInfo ci) {
		MeleeImpactClientState.applyCameraShake(matrices, tickDelta);
	}
}
