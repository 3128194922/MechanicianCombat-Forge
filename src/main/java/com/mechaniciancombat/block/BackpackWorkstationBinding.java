package com.mechaniciancombat.block;

import com.mechaniciancombat.item.BackpackUpgradeData;
import com.mechaniciancombat.item.CombatBackpackItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.UUID;

/** Shared bridge between the workstation backpack slot and Curios. */
public final class BackpackWorkstationBinding {
	public static ItemStack equipped(LivingEntity player) {
		var inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
		if (inventory == null) {
			return ItemStack.EMPTY;
		}
		var handler = inventory.getCurios().get("back");
		if (handler == null) {
			return ItemStack.EMPTY;
		}
		for (int slot = 0; slot < handler.getStacks().getSlots(); slot++) {
			ItemStack stack = handler.getStacks().getStackInSlot(slot);
			if (stack.getItem() instanceof CombatBackpackItem) {
				return stack.copy();
			}
		}
		return ItemStack.EMPTY;
	}

	public static boolean equip(ServerPlayer player, ItemStack stack,
			UUID bindingId) {
		if (!(stack.getItem() instanceof CombatBackpackItem)
				|| !equipped(player).isEmpty()) {
			return false;
		}
		var inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
		if (inventory == null) {
			return false;
		}
		ItemStack equipped = stack.copyWithCount(1);
		BackpackUpgradeData.setWorkstationBinding(equipped, bindingId);
		inventory.setEquippedCurio("back", 0, equipped);
		return !equipped(player).isEmpty();
	}

	public static boolean update(ServerPlayer player, ItemStack stack) {
		var inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
		if (inventory == null) {
			return false;
		}
		var handler = inventory.getCurios().get("back");
		if (handler == null) {
			return false;
		}
		for (int slot = 0; slot < handler.getStacks().getSlots(); slot++) {
			ItemStack current = handler.getStacks().getStackInSlot(slot);
			if (current.getItem() instanceof CombatBackpackItem) {
				handler.getStacks().setStackInSlot(slot,
						stack.copyWithCount(1));
				return true;
			}
		}
		return false;
	}

	public static ItemStack remove(ServerPlayer player) {
		var inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
		if (inventory == null) {
			return ItemStack.EMPTY;
		}
		var handler = inventory.getCurios().get("back");
		if (handler == null) {
			return ItemStack.EMPTY;
		}
		for (int slot = 0; slot < handler.getStacks().getSlots(); slot++) {
			ItemStack stack = handler.getStacks().getStackInSlot(slot);
			if (stack.getItem() instanceof CombatBackpackItem) {
				ItemStack removed = stack.copy();
				handler.getStacks().setStackInSlot(slot, ItemStack.EMPTY);
				BackpackUpgradeData.setWorkstationBinding(removed, null);
				return removed;
			}
		}
		return ItemStack.EMPTY;
	}

	private BackpackWorkstationBinding() {
	}
}
