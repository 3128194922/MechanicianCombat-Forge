package com.mechaniciancombat.mixin;

import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net/minecraft/world/inventory/BrewingStandMenu$IngredientsSlot")
public abstract class BrewingStandIngredientSlotMixin {
	@Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$allowCustomInput(ItemStack stack,
			CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(true);
	}
}
