package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.BackpackLauncherRules;
import com.mechaniciancombat.item.BackpackAmmoSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the same occupied-offhand overlay on the creative survival tab. */
@Mixin(CreativeModeInventoryScreen.class)
public abstract class CreativeInventoryBackpackGuiMixin {
	private static final ResourceLocation MECHANICIAN_INVENTORY_OVERLAY =
			new ResourceLocation("tkgun",
					"textures/gui/container/creative_inventory_backpack.png");
	@Unique
	private boolean mechaniciancombat$compactCreativeAmmoSlot;

	/**
	 * Avoids Mixin's synthetic Args subclasses: current ModLauncher cannot load
	 * org.spongepowered.asm.synthetic.args.Args$N. Track the slot being wrapped
	 * and rewrite the two coordinates immediately before SlotWrapper is built.
	 */
	@Redirect(method = "selectTab", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;"))
	private Object mechaniciancombat$trackCreativeAmmoSlot(
			NonNullList<Slot> slots, int index) {
		Slot slot = slots.get(index);
		this.mechaniciancombat$compactCreativeAmmoSlot =
				slot instanceof BackpackAmmoSlot;
		return slot;
	}

	@ModifyVariable(method = "selectTab", at = @At(value = "LOAD"),
			slice = @Slice(
					from = @At(value = "INVOKE",
							target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;"),
					to = @At(value = "INVOKE",
							target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V")),
			index = 5)
	private int mechaniciancombat$compactCreativeAmmoGuiX(int x) {
		return this.mechaniciancombat$compactCreativeAmmoSlot ? 127 : x;
	}

	@ModifyVariable(method = "selectTab", at = @At(value = "LOAD"),
			slice = @Slice(
					from = @At(value = "INVOKE",
							target = "Lnet/minecraft/core/NonNullList;get(I)Ljava/lang/Object;"),
					to = @At(value = "INVOKE",
							target = "Lnet/minecraft/client/gui/screens/inventory/CreativeModeInventoryScreen$SlotWrapper;<init>(Lnet/minecraft/world/inventory/Slot;III)V")),
			index = 6)
	private int mechaniciancombat$compactCreativeAmmoGuiY(int y) {
		return this.mechaniciancombat$compactCreativeAmmoSlot ? 21 : y;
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
