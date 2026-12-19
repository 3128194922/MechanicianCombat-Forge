package com.mechaniciancombat.mixin;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackLauncherRules;
import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforces gun and launcher-storage rules for every inventory click path. */
@Mixin(AbstractContainerMenu.class)
public abstract class OffhandPlacementGuardMixin {
	@Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$guardOffhandInsertion(int slotIndex, int button, ClickType actionType,
												  Player player, CallbackInfo ci) {
		if (slotIndex < 0) {
			return;
		}
		AbstractContainerMenu handler = (AbstractContainerMenu) (Object) this;
		if (slotIndex >= handler.slots.size()) {
			return;
		}

		Slot clicked = handler.getSlot(slotIndex);
		if (actionType == ClickType.QUICK_MOVE
				&& button == 1
				&& !clicked.hasItem()) {
			ItemStack cursor = handler.getCarried();
			if (com.mechaniciancombat.item.FortressCapsuleBindingData.unbindInContainer(
					player, cursor)) {
				handler.broadcastChanges();
				ci.cancel();
				return;
			}
		}
		if (actionType == ClickType.QUICK_MOVE
				&& handler instanceof InventoryMenu playerHandler
				&& isMechanicianEquipment(clicked.getItem())) {
			if (!isPlayerArmorSlot(clicked, player)) {
				quickMoveWithinPlayerInventory(
						playerHandler, clicked, player);
			}
			ci.cancel();
			return;
		}
		ItemStack hotbarSwap = actionType == ClickType.SWAP
				&& button >= 0 && button < 9
						? player.getInventory().getItem(button)
						: ItemStack.EMPTY;
		if (isPlayerArmorSlot(clicked, player)
				&& (isMechanicianEquipment(clicked.getItem())
						|| isMechanicianEquipment(
								handler.getCarried())
						|| isMechanicianEquipment(hotbarSwap))
				) {
			ci.cancel();
			return;
		}
		boolean clickedOffhand = isOffhand(clicked, player);
		if (clickedOffhand
				&& BackpackLauncherRules.isVirtualBattleBanner(clicked.getItem())) {
			ci.cancel();
			return;
		}
		if (actionType == ClickType.SWAP && button == 40
				&& hasVirtualBattleBannerOffhand(handler, player)) {
			ci.cancel();
			return;
		}
		if (actionType == ClickType.QUICK_MOVE) {
			return;
		}
		ItemStack staged = switch (actionType) {
			case PICKUP, QUICK_CRAFT -> clickedOffhand
					? handler.getCarried() : ItemStack.EMPTY;
			case SWAP -> {
				if (clickedOffhand && button >= 0 && button < 9) {
					yield player.getInventory().getItem(button);
				}
				yield button == 40 ? clicked.getItem() : ItemStack.EMPTY;
			}
			default -> ItemStack.EMPTY;
		};
		boolean targetsOffhand = clickedOffhand
				|| (actionType == ClickType.SWAP && button == 40);
		if (!targetsOffhand || staged.isEmpty()) {
			return;
		}
		// 仅禁止纯近战武器（动能剑/雷霆重锤）放入副手；三把重炮与普通物品均可放入副手槽。
		if (TkGun.isMeleeWeapon(staged)) {
			ci.cancel();
		}
	}

	private static boolean isOffhand(Slot slot, Player player) {
		return slot.container == player.getInventory()
				&& slot.getSlotIndex() == Inventory.SLOT_OFFHAND;
	}

	private static boolean isPlayerArmorSlot(Slot slot,
			Player player) {
		return slot.container == player.getInventory()
				&& slot.getSlotIndex() >= Inventory.INVENTORY_SIZE
				&& slot.getSlotIndex() < Inventory.INVENTORY_SIZE + 4;
	}

	private static boolean isMechanicianEquipment(ItemStack stack) {
		return stack.getItem() instanceof MechanicianArmorItem
				|| stack.getItem() instanceof MechanicianUndersuitItem;
	}

	private static void quickMoveWithinPlayerInventory(
			InventoryMenu handler, Slot source,
			Player player) {
		int sourceIndex = handler.slots.indexOf(source);
		int targetStart;
		int targetEnd;
		if (sourceIndex >= 9 && sourceIndex < 36) {
			targetStart = 36;
			targetEnd = Math.min(45, handler.slots.size());
		} else if (sourceIndex >= 36 && sourceIndex < 45) {
			targetStart = 9;
			targetEnd = 36;
		} else {
			return;
		}
		ItemStack moving = source.getItem().copy();
		for (int index = targetStart; index < targetEnd
				&& !moving.isEmpty(); index++) {
			Slot target = handler.slots.get(index);
			if (target.container == player.getInventory()
					&& target.mayPlace(moving)) {
				target.set(moving);
			}
		}
		source.set(moving);
		source.setChanged();
		handler.broadcastChanges();
	}

	private static boolean hasVirtualBattleBannerOffhand(
			AbstractContainerMenu handler, Player player) {
		for (Slot slot : handler.slots) {
			if (isOffhand(slot, player)
					&& BackpackLauncherRules.isVirtualBattleBanner(
							slot.getItem())) {
				return true;
			}
		}
		return false;
	}

}
