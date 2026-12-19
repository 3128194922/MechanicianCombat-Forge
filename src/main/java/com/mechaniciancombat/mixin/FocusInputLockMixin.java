package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.GunClientState;
import com.mechaniciancombat.client.TkGunClient;
import com.mechaniciancombat.net.HeavyGunTogglePayload;
import com.mechaniciancombat.client.ClientNetwork;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Handles focus/mortar input locks, offhand heavy-cannon activation via F,
 * hotbar 1-9 stowing, and locking hotbar number keys while any weapon action
 * is in progress.
 */
@Mixin(Minecraft.class)
public abstract class FocusInputLockMixin {
	@Inject(method = "handleKeybinds()V", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$lockFocusInput(CallbackInfo ci) {
		Minecraft client = (Minecraft) (Object) this;
		if (client.player == null || client.screen != null) {
			return;
		}
		int playerId = client.player.getId();
		if (com.mechaniciancombat.client.ArmorDressingClientState.locksInput(playerId)) {
			drainHotbarKeys(client);
			ci.cancel();
			return;
		}
		if (com.mechaniciancombat.client.ArmorDressingClientState
				.mountedStationPos(playerId) != null) {
			drainHotbarKeys(client);
			while (client.options.keyInventory.consumeClick()) {
				// Workstation owns inventory key.
			}
			ci.cancel();
			return;
		}

		// Offhand heavy cannon stance handling:
		// - While active: F stays bound to reload (handled by TkGunClient),
		//   number keys 1-9 stow the cannon unless an action is running.
		// - While inactive with a heavy cannon in offhand: F activates stance.
		boolean offhandHeavyCannon =
				TkGun.isHeavyCannon(client.player.getOffhandItem());
		boolean heavyActive = TkGun.isHeavyGunActive(client.player);
		if (heavyActive) {
			while (client.options.keySwapOffhand.consumeClick()) {
				// Consume vanilla swap; F performs reload while holding gun.
			}
			while (client.options.keyDrop.consumeClick()) {
				// Do not drop the hidden main-hand item while wielding cannon.
			}
			if (GunClientState.locksHotbarSwitch(playerId)) {
				drainHotbarKeys(client);
			} else {
				for (int slot = 0; slot < client.options.keyHotbarSlots.length; slot++) {
					boolean pressed = false;
					while (client.options.keyHotbarSlots[slot].consumeClick()) {
						pressed = true;
					}
					if (pressed) {
						client.player.getInventory().selected = slot;
						GunClientState.setLocalHeavyGunActive(playerId, false);
						ClientNetwork.send(
								new HeavyGunTogglePayload(false, slot));
						break;
					}
				}
			}
		} else if (offhandHeavyCannon) {
			boolean swapPressed = false;
			while (client.options.keySwapOffhand.consumeClick()) {
				swapPressed = true;
			}
			if (swapPressed && !GunClientState.locksHotbarSwitch(playerId)
					&& !com.mechaniciancombat.client.SoulAnchorSkillClientState
							.active(playerId)
					&& !com.mechaniciancombat.client.WarBannerSkillClientState
							.usesGunAnimation(playerId)) {
				GunClientState.setLocalHeavyGunActive(playerId, true);
				TkGunClient.markReloadKeyConsumedThisTick();
				ClientNetwork.send(new HeavyGunTogglePayload(true, -1));
			}
		} else if (TkGun.holdingGun(client.player)
				&& GunClientState.locksHotbarSwitch(playerId)) {
			// Melee weapons (Kinetic Sword / Thunder Hammer) also lock 1-9 during actions.
			drainHotbarKeys(client);
		}

		if (TkGun.holdingGun(client.player)
				&& (GunClientState.focusMovementLocked(playerId)
						|| GunClientState.isMortar(playerId))
				&& !TkGunClient.isRollTriggerTick(client)) {
			// Surgically consume only conflicting combat/hotbar keys instead of
			// cancelling all of handleInputEvents(), so chat (T), commands (/),
			// inventory (E), advancements (L), social (P), and perspective (F5)
			// remain responsive during focus and mortar stances.
			drainHotbarKeys(client);
			while (client.options.keySwapOffhand.consumeClick()) {
			}
			while (client.options.keyDrop.consumeClick()) {
			}
			while (client.options.keyPickItem.consumeClick()) {
			}
			while (client.options.keyAttack.consumeClick()) {
			}
			while (client.options.keyUse.consumeClick()) {
			}
		}
	}

	private static void drainHotbarKeys(Minecraft client) {
		for (var hotbarKey : client.options.keyHotbarSlots) {
			while (hotbarKey.consumeClick()) {
				// Consume queued hotbar input.
			}
		}
	}
}
