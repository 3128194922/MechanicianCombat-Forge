package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.CombatPropFirstPersonRenderer;
import com.mechaniciancombat.client.SoulAnchorFirstPersonRenderer;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import com.mechaniciancombat.client.WarBannerFirstPersonRenderer;
import com.mechaniciancombat.client.WarBannerSkillClientState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ItemInHandRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla hand with authored hunter-anchor/turret FPA props. */
@Mixin(ItemInHandRenderer.class)
public abstract class CombatPropFirstPersonMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"),
			cancellable = true)
	private void mechaniciancombat$renderSkillFpa(float tickDelta,
			PoseStack matrices, MultiBufferSource.BufferSource consumers,
			LocalPlayer player, int light, CallbackInfo ci) {
		if (TkGun.isBasicCombatWeapon(player)) {
			return;
		}
		int id = player.getId();
		boolean soulAnchor =
				SoulAnchorSkillClientState.firstPersonActive(id);
		boolean warBanner = WarBannerSkillClientState.isActive(id);
		if (!soulAnchor && !warBanner) {
			return;
		}
		if (soulAnchor) {
			SoulAnchorFirstPersonRenderer.render(
					player, tickDelta, matrices, consumers, light);
		}
		if (warBanner) {
			WarBannerFirstPersonRenderer.render(
					player, tickDelta, matrices, consumers, light);
		}
		ci.cancel();
	}

	@Inject(method = "renderHandsWithItems", at = @At("RETURN"))
	private void mechaniciancombat$renderCombatPropFpa(float tickDelta,
			PoseStack matrices, MultiBufferSource.BufferSource consumers,
			LocalPlayer player, int light, CallbackInfo ci) {
		if (TkGun.isBasicCombatWeapon(player)) {
			return;
		}
		CombatPropFirstPersonRenderer.renderHunterAnchor(
				player, tickDelta, matrices, consumers, light);
		CombatPropFirstPersonRenderer.renderTurret(
				player, tickDelta, matrices, consumers, light);
	}
}
