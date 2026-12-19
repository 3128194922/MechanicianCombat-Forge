package com.mechaniciancombat.mixin;

import com.mechaniciancombat.item.BackpackLauncherRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Uses the authored player-inventory background exposing both backpack ammo (77,44) and offhand (77,62). */
@Mixin(InventoryScreen.class)
public abstract class InventoryBackpackGuiMixin {
	private static final ResourceLocation MECHANICIAN_INVENTORY_BACKGROUND =
			new ResourceLocation("tkgun",
					"textures/gui/container/player_inventory_backpack.png");

	@Inject(method = "renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V",
			at = @At("HEAD"), cancellable = true)
	private void mechaniciancombat$drawBackpackInventoryBackground(
			GuiGraphics context,
			float delta, int mouseX, int mouseY, CallbackInfo ci) {
		if (Minecraft.getInstance().player == null
				|| !BackpackLauncherRules.usesAmmoStorage(
						Minecraft.getInstance().player)) {
			return;
		}
		HandledScreenCoordinateAccessor screen =
				(HandledScreenCoordinateAccessor) (Object) this;
		int x = screen.mechaniciancombat$getGuiX();
		int y = screen.mechaniciancombat$getGuiY();
		context.blit(MECHANICIAN_INVENTORY_BACKGROUND,
				x, y, 0.0F, 0.0F, 176, 166, 256, 256);
		com.mechaniciancombat.client.GuiCompat.drawEntity(context, x + 26, y + 8,
				x + 75, y + 78, 30, 0.0625F, mouseX, mouseY,
				Minecraft.getInstance().player);
		com.mechaniciancombat.client.LockedArmorGuiOverlay.render(context, this);
		ci.cancel();
	}
}
