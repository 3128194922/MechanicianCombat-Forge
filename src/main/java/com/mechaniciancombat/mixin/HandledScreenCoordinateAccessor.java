package com.mechaniciancombat.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface HandledScreenCoordinateAccessor {
	@Accessor("leftPos")
	int mechaniciancombat$getGuiX();

	@Accessor("topPos")
	int mechaniciancombat$getGuiY();
}
