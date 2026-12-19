package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.mixin.CreativeInventoryScreenAccessor;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;

import java.util.Map;
import java.util.WeakHashMap;

/** Faded locked-armor replacement for the survival and creative inventories. */
public final class LockedArmorGuiOverlay {
	private static final ResourceLocation SURVIVAL =
			TkGun.id("textures/gui/locked_armor_inventory.png");
	private static final ResourceLocation CREATIVE =
			TkGun.id("textures/gui/locked_armor_creative_inventory.png");
	private static final long FADE_NANOS = 180_000_000L;
	private static final Map<Object, Long> OPENED = new WeakHashMap<>();

	public static void render(GuiGraphics graphics,
			AbstractContainerScreen<?> screen, int left, int top) {
		if (!shouldDraw(screen)) {
			OPENED.remove(screen);
			return;
		}
		long now = System.nanoTime();
		long openedAt = OPENED.computeIfAbsent(screen, ignored -> now);
		float alpha = (float) Math.min(1.0D,
				(now - openedAt) / (double) FADE_NANOS);
		boolean creative = screen instanceof CreativeModeInventoryScreen;
		int width = creative ? 195 : 176;
		int height = creative ? 136 : 166;
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
		graphics.blit(creative ? CREATIVE : SURVIVAL, left, top, 0,
				0, width, height, 256, 256);
		RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
		RenderSystem.disableBlend();
	}

	private static boolean shouldDraw(Screen screen) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null
				|| !MechanicianUndersuitItem.isLockedOuterSet(client.player)) {
			return false;
		}
		if (screen instanceof InventoryScreen) {
			return true;
		}
		if (screen instanceof CreativeModeInventoryScreen) {
			CreativeModeTab tab = CreativeInventoryScreenAccessor.tkgun$selectedTab();
			return tab != null && tab.getType() == CreativeModeTab.Type.INVENTORY;
		}
		return false;
	}

	private LockedArmorGuiOverlay() {
	}
}
