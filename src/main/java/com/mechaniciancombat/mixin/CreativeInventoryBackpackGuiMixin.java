package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.BackpackLauncherRules;
import com.mechaniciancombat.item.BackpackAmmoSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Applies the same occupied-offhand overlay on the creative survival tab. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeInventoryBackpackGuiMixin {
	private static final ResourceLocation MECHANICIAN_INVENTORY_OVERLAY =
			new ResourceLocation("tkgun",
					"textures/gui/container/creative_inventory_backpack.png");

	/**
	 * Creative remaps the player handler's final slot from its internal
	 * fallback position to this compact location in tab_inventory.
	 */
	@ModifyArgs(method = "selectTab", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V"))
	private void mechaniciancombat$moveAmmoScreenSlot(Args args) {
		if (args.get(0) instanceof BackpackAmmoSlot) {
			args.set(2, 127);
			args.set(3, 21);
		}
	}

	@Inject(method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V",
			at = @At("TAIL"))
	private void mechaniciancombat$drawBackpackAmmoGui(GuiGraphics context,
			float delta, int mouseX, int mouseY, CallbackInfo ci) {
		if (Minecraft.getInstance().player == null
				|| CreativeInventoryScreenAccessor
						.mechaniciancombat$getSelectedTab().getType()
						!= CreativeModeTab.Type.INVENTORY
				|| !BackpackLauncherRules.usesAmmoStorage(
						Minecraft.getInstance().player)) {
			return;
		}
		HandledScreenCoordinateAccessor screen =
				(HandledScreenCoordinateAccessor) (Object) this;
		context.blit(MECHANICIAN_INVENTORY_OVERLAY,
				screen.mechaniciancombat$getGuiX() + 126,
				screen.mechaniciancombat$getGuiY() + 20, 126.0F, 20.0F,
				18, 18, 256, 256);
	}
}
