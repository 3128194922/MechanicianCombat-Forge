package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.CombatBackpackClientState;
import com.mechaniciancombat.client.CombatPropFirstPersonRenderer;
import com.mechaniciancombat.client.HunterSpearSkillClientState;
import com.mechaniciancombat.client.KineticSwordFirstPersonRenderer;
import com.mechaniciancombat.client.SoulAnchorFirstPersonRenderer;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import com.mechaniciancombat.client.ThunderHammerFirstPersonRenderer;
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

/** Composes basic combat weapon rigs with other authored first-person props. */
@Mixin(ItemInHandRenderer.class)
public abstract class KineticSwordFirstPersonMixin {
	@Inject(method = "renderHandsWithItems", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$renderKineticSwordFpa(float tickDelta,
			PoseStack matrices, MultiBufferSource.BufferSource consumers,
			LocalPlayer player, int light, CallbackInfo ci) {
		if (!TkGun.isBasicCombatWeapon(player)) {
			return;
		}
		int id = player.getId();
		if (TkGun.isThunderHammer(player)) {
			ThunderHammerFirstPersonRenderer.render(
					player, tickDelta, matrices, consumers, light);
		} else {
			KineticSwordFirstPersonRenderer.render(
					player, tickDelta, matrices, consumers, light);
		}
		if (SoulAnchorSkillClientState.firstPersonActive(id)) {
			SoulAnchorFirstPersonRenderer.render(
					player, tickDelta, matrices, consumers, light);
		}
		if (WarBannerSkillClientState.isActive(id)) {
			WarBannerFirstPersonRenderer.render(
					player, tickDelta, matrices, consumers, light);
		}
		if (HunterSpearSkillClientState.isActive(id)) {
			CombatPropFirstPersonRenderer.renderHunterAnchor(
					player, tickDelta, matrices, consumers, light);
		}
		if (CombatBackpackClientState.turretActivated(id)) {
			CombatPropFirstPersonRenderer.renderTurret(
					player, tickDelta, matrices, consumers, light);
		}
		ci.cancel();
	}
}
