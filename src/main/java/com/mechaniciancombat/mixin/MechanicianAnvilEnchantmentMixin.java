package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AnvilMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Removes enchantment components when a Mechanician armor output is taken. */
@Mixin(AnvilMenu.class)
public abstract class MechanicianAnvilEnchantmentMixin {
	@ModifyVariable(method = "onTake", at = @At("HEAD"),
			argsOnly = true, index = 2)
	private ItemStack mechaniciancombat$stripArmorEnchantments(
			ItemStack output) {
		if (output.getItem() instanceof MechanicianArmorItem) {
			MechanicianArmorItem.stripEnchantments(output);
		} else if (output.getItem() instanceof MechanicianUndersuitItem) {
			MechanicianUndersuitItem.stripEnchantments(output);
		}
		return output;
	}
}
