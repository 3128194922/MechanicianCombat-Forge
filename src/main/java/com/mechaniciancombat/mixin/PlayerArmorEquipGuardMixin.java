package com.mechaniciancombat.mixin;

import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerArmorEquipGuardMixin {
	@Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$guardPlayerArmorEquip(EquipmentSlot slot,
			ItemStack stack, CallbackInfo ci) {
		Player player = (Player) (Object) this;
		// Client equipment packets must always be accepted. The transaction is
		// server-owned, so evaluating it on the client would reject remote
		// players' synchronized armor.
		if (player.level().isClientSide()) {
			return;
		}
		if (!isArmorSlot(slot)) {
			return;
		}
		if (ArmorEquipmentTransaction.authorized(player)) {
			// Re-equipping always starts from the authored closed helmet pose.
			if (slot == EquipmentSlot.CHEST
					&& ArmorUpgradeData.isChestplate(stack)) {
				ArmorUpgradeData.setHelmetClosed(stack);
			}
			return;
		}
		if (!isMechanicianEquipment(stack)
				&& !isMechanicianEquipment(
						player.getItemBySlot(slot))) {
			return;
		}
		ci.cancel();
	}

	private static boolean isArmorSlot(EquipmentSlot slot) {
		return slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
				|| slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET;
	}

	private static boolean isMechanicianEquipment(ItemStack stack) {
		return stack.getItem() instanceof MechanicianArmorItem
				|| stack.getItem() instanceof MechanicianUndersuitItem;
	}
}
