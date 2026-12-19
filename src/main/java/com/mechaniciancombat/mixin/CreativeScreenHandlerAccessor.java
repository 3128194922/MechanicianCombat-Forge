package com.mechaniciancombat.mixin;

import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "net/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$ItemPickerMenu")
public interface CreativeScreenHandlerAccessor {
	@Accessor("inventoryMenu")
	AbstractContainerMenu mechaniciancombat$getParent();
}
