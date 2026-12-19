package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.BackpackAmmoInventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes the creative survival tab use the same ammunition quick-move rules. */
@Mixin(targets = "net/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu")
public abstract class CreativeBackpackAmmoQuickMoveMixin {
	@Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$quickMoveBackpackAmmo(
			Player player, int slotIndex,
			CallbackInfoReturnable<ItemStack> cir) {
		AbstractContainerMenu handler = (AbstractContainerMenu) (Object) this;
		if (slotIndex < 0 || slotIndex >= handler.slots.size()) {
			return;
		}
		Slot clicked = handler.getSlot(slotIndex);
		Slot ammo = null;
		for (Slot candidate : handler.slots) {
			if (candidate.container instanceof BackpackAmmoInventory) {
				ammo = candidate;
				break;
			}
		}
		if (ammo == null) {
			return;
		}
		AbstractContainerMenu parent =
				((CreativeScreenHandlerAccessor) (Object) this)
						.mechaniciancombat$getParent();
		if (clicked.container instanceof BackpackAmmoInventory) {
			ItemStack moved = parent.quickMoveStack(player, clicked.index);
			parent.broadcastChanges();
			cir.setReturnValue(moved);
			return;
		}
		ItemStack source = clicked.getItem();
		if (source.isEmpty() || !ammo.mayPlace(source)) {
			return;
		}
		ItemStack original = source.copy();
		ammo.set(source);
		if (source.getCount() == original.getCount()) {
			return;
		}
		if (source.isEmpty()) {
			clicked.set(ItemStack.EMPTY);
		} else {
			clicked.setChanged();
		}
		ammo.setChanged();
		parent.broadcastChanges();
		cir.setReturnValue(original);
	}
}
