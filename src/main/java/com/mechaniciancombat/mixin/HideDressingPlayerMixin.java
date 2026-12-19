package com.mechaniciancombat.mixin;

import com.mechaniciancombat.client.ArmorDressingClientState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The station mannequin replaces the real player while dressing. */
@Mixin(PlayerRenderer.class)
public abstract class HideDressingPlayerMixin {
	@Inject(method = "render(Lnet/minecraft/client/player/AbstractClientPlayer;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
			at = @At("HEAD"), cancellable = true)
	private void tkgun$hideDressingPlayer(AbstractClientPlayer player,
			float yaw, float partialTick, PoseStack poseStack,
			MultiBufferSource buffers, int light, CallbackInfo ci) {
		if (!ArmorDressingClientState.previewing()
				&& (ArmorDressingClientState.active(player.getId())
				|| ArmorDressingClientState.mountedStationPos(
						player.getId()) != null)) {
			ci.cancel();
		}
	}
}
