package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import com.mechaniciancombat.client.MeleeMovementSlowdown;
import com.mechaniciancombat.client.SoulAnchorSkillClientState;
import com.mechaniciancombat.client.TkGunClient;
import com.mechaniciancombat.client.WarBannerSkillClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 专注期间清零移动输入；翻滚按下帧保留方向供 Combat Roll 计算翻滚向量。 */
@Mixin(KeyboardInput.class)
public abstract class FocusMovementLockMixin {
	@Inject(method = "tick(ZF)V", at = @At("TAIL"))
	private void mechaniciancombat$lockFocusMovement(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) {
			return;
		}
		int playerId = client.player.getId();
		if (com.mechaniciancombat.client.ArmorDressingClientState.locksInput(playerId)) {
			KeyboardInput locked = (KeyboardInput) (Object) this;
			locked.forwardImpulse = 0.0F;
			locked.leftImpulse = 0.0F;
			locked.jumping = false;
			locked.shiftKeyDown = false;
			return;
		}
		boolean holdingGun = TkGun.holdingGun(client.player);
		boolean warBannerLock =
				WarBannerSkillClientState.usesGunAnimation(playerId);
		SoulAnchorSkillClientState.Entry soulAnchor =
				SoulAnchorSkillClientState.get(playerId);
		boolean soulAnchorGunLock =
				SoulAnchorSkillClientState.gunAnchorLocksMovement(playerId);
		boolean soulAnchorDragLock =
				SoulAnchorSkillClientState.dragging(playerId);
		if (!holdingGun && !warBannerLock && !soulAnchorGunLock
				&& !soulAnchorDragLock) {
			return;
		}
		boolean focusLock = GunClientState.focusMovementLocked(playerId);
		GunClientState.Entry entry = GunClientState.get(playerId);
		boolean dashMeleeHold = entry != null && entry.active()
				&& entry.dashMeleeActive;
		boolean atk3Lock = entry != null && entry.state == TkGun.State.MELEE
				&& entry.shotIndex == 3 && !entry.meleeReturning
				&& !entry.meleeHoldOver
				&& entry.elapsed < TkGun.MELEE_ATK3_MAIN_END_TICK;
		boolean kineticSwordLock = entry != null
				&& entry.state == TkGun.State.MELEE
				&& !entry.meleeReturning
				&& TkGun.isMeleeWeapon(client.player);
		boolean holdOverLock = entry != null && entry.state == TkGun.State.MELEE
				&& entry.meleeHoldOver && !entry.meleeReturning;
		boolean skillJumpLock = entry != null
				&& entry.state == TkGun.State.SKILL_JUMP
				&& !TkGun.isBasicCombatWeapon(client.player);
		boolean basicCombatAirControl = entry != null
				&& (entry.state == TkGun.State.SKILL_JUMP
						|| entry.state == TkGun.State.FALL_ATTACK)
				&& TkGun.isBasicCombatWeapon(client.player);
		boolean fallAttackLock = entry != null
				&& ((entry.state == TkGun.State.FALL_ATTACK
						&& !TkGun.isBasicCombatWeapon(client.player))
						|| entry.state == TkGun.State.FALL_ATTACK_RECOVERY);
		boolean mortarLock = entry != null && entry.state.isMortar();
		boolean slideLock = GunClientState.slideMovementLocked(playerId);
		boolean movementLock = focusLock || warBannerLock || soulAnchorGunLock
				|| soulAnchorDragLock || dashMeleeHold || atk3Lock
				|| kineticSwordLock
				|| holdOverLock || skillJumpLock || fallAttackLock
				|| mortarLock || slideLock;
		KeyboardInput self = (KeyboardInput) (Object) this;
		if (!movementLock) {
			if (basicCombatAirControl) {
				// Regular unboosted melee jumps restore full 100% directional
				// air movement; boosted sprint leaps retain 30% micro-steering.
				if (entry.kineticSwordRunJump) {
					self.forwardImpulse *= TkGun.BASIC_COMBAT_JUMP_AIR_CONTROL;
					self.leftImpulse *= TkGun.BASIC_COMBAT_JUMP_AIR_CONTROL;
				}
				self.jumping = false;
				self.shiftKeyDown = false;
				return;
			}
			float meleeMultiplier =
					MeleeMovementSlowdown.inputMultiplier(playerId);
			self.forwardImpulse *= meleeMultiplier;
			self.leftImpulse *= meleeMultiplier;
			if (TkGunClient.shouldApplyGunWalkSlowdown(client)) {
				self.forwardImpulse *= TkGunClient.GUN_WALK_SPEED_MULTIPLIER;
				self.leftImpulse *= TkGunClient.GUN_WALK_SPEED_MULTIPLIER;
			}
			return;
		}
		boolean rollTrigger = TkGunClient.isRollTriggerTick(client);
		if (movementLock && !rollTrigger) {
			self.forwardImpulse = 0.0F;
			self.leftImpulse = 0.0F;
			if (client.player.isSprinting()) {
				client.player.setSprinting(false);
			}
			// Brake residual horizontal inertia (e.g. sprint momentum or ice) during
			// stationary focus/mortar stances, while preserving AIM_SLIDE forward glide.
			boolean allowSlideGlide = entry != null
					&& entry.state == TkGun.State.AIM_SLIDE;
			if ((focusLock || mortarLock) && !allowSlideGlide
					&& client.player.onGround()) {
				var velocity = client.player.getDeltaMovement();
				double horizSq = velocity.x * velocity.x + velocity.z * velocity.z;
				if (horizSq > 1.0E-6D && horizSq <= 0.16D) {
					double factor = horizSq < 0.0009D ? 0.0D : 0.25D;
					client.player.setDeltaMovement(
							velocity.x * factor, velocity.y, velocity.z * factor);
				}
			}
		}
		self.jumping = false;
		if (!soulAnchorDragLock) {
			self.shiftKeyDown = false;
		}
	}
}
