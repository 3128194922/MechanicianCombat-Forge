package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.BackpackAmmoInventory;
import com.mechaniciancombat.item.BackpackAmmoSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the backpack ammunition slot without changing the persistent handler id. */
@Mixin(InventoryMenu.class)
public abstract class PlayerBackpackAmmoSlotMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void mechaniciancombat$addBackpackAmmoSlot(
			Inventory inventory, boolean onServer, Player owner,
			CallbackInfo ci) {
		((ScreenHandlerAddSlotAccessor) (Object) this).mechaniciancombat$addSlot(
				new BackpackAmmoSlot(
				new BackpackAmmoInventory(owner), owner, 77, 44));
	}

	@Inject(method = "quickMoveStack", at = @At("HEAD"))
	private void mechaniciancombat$quickMoveIntoAmmoSlot(
			Player player, int slotIndex,
			CallbackInfoReturnable<ItemStack> cir) {
		AbstractContainerMenu handler = (AbstractContainerMenu) (Object) this;
		if (slotIndex < 0 || slotIndex >= handler.slots.size()) {
			return;
		}
		Slot clicked = handler.getSlot(slotIndex);
		if (clicked.container instanceof BackpackAmmoInventory) {
			return;
		}
		for (Slot candidate : handler.slots) {
			if (!(candidate instanceof BackpackAmmoSlot)
					|| candidate.getItem().isEmpty()) {
				continue;
			}
			ItemStack source = clicked.getItem();
			if (!source.isEmpty() && candidate.mayPlace(source)) {
				candidate.set(source);
				if (source.isEmpty()) {
					clicked.set(ItemStack.EMPTY);
				} else {
					clicked.setChanged();
				}
			}
			return;
		}
		for (Slot candidate : handler.slots) {
			if (candidate instanceof BackpackAmmoSlot) {
				ItemStack source = clicked.getItem();
				if (!source.isEmpty() && candidate.mayPlace(source)) {
					candidate.set(source);
					if (source.isEmpty()) {
						clicked.set(ItemStack.EMPTY);
					} else {
						clicked.setChanged();
					}
				}
				return;
			}
		}
	}
}
