package com.mechaniciancombat.mixin;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net/minecraft/world/inventory/BrewingStandMenu$PotionSlot")
public abstract class BrewingStandPotionSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$allowCustomReagent(ItemStack stack,
			CallbackInfoReturnable<Boolean> cir) {
		Slot slot = (Slot) (Object) this;
		if (slot.getSlotIndex() == 0) {
			cir.setReturnValue(true);
		}
	}
}
