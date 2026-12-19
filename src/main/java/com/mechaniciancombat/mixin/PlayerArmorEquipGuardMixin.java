package com.mechaniciancombat.mixin;

import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only the dressing station may move Mechanician armor between slots. */
@Mixin(Player.class)
public abstract class PlayerArmorEquipGuardMixin {
	@Inject(method = "setItemSlot", at = @At("HEAD"), cancellable = true)
	private void tkgun$guardPlayerArmorEquip(EquipmentSlot slot,
			ItemStack stack, CallbackInfo ci) {
		Player player = (Player) (Object) this;
		if (!isArmorSlot(slot)
				|| ArmorEquipmentTransaction.authorized(player)
				|| !isMechanicianEquipment(stack)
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
