package com.mechaniciancombat.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.AmmoItems;
import com.mechaniciancombat.item.GunAmmoData;
import com.mechaniciancombat.screen.AmmoStorageScreenHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.NonNullList;

/**
 * Renders the center-screen 8-slot radial ammo selection wheel while holding F,
 * cropped from the top half of {@code ammo_storage.png} with smooth alpha
 * fade-in and fade-out.
 */
public final class AmmoWheelHud {
	private static final ResourceLocation WHEEL_TEXTURE = new ResourceLocation(
			TkGun.MOD_ID, "textures/gui/hud/ammo_wheel.png");
	private static final int WHEEL_WIDTH = 176;
	private static final int WHEEL_HEIGHT = 112;
	private static final int HUB_CENTER_X = 88;
	private static final int HUB_CENTER_Y = 56;

	private AmmoWheelHud() {
	}

	public static void render(GuiGraphics context) {
		if (!AmmoWheelClientState.isVisible()) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client == null || client.player == null || client.level == null
				|| client.options.hideGui || client.screen != null
				|| !TkGun.holdingGun(client.player)
				|| TkGun.isMeleeWeapon(client.player)) {
			AmmoWheelClientState.reset();
			return;
		}
		float alpha = AmmoWheelClientState.renderAlpha();
		if (alpha <= 0.005F) {
			return;
		}
		ItemStack gun = GunAmmoData.heldGun(client.player);
		if (gun.isEmpty()) {
			AmmoWheelClientState.reset();
			return;
		}
		NonNullList<ItemStack> items = GunAmmoData.read(
				gun, client.level.registryAccess());
		int selectedSlot = GunAmmoData.selected(gun);
		int hoveredSlot = AmmoWheelClientState.hoveredSlot();

		int screenW = context.guiWidth();
		int screenH = context.guiHeight();
		int hubScreenX = screenW / 2;
		int hubScreenY = screenH / 2;
		int drawX = hubScreenX - HUB_CENTER_X;
		int drawY = hubScreenY - HUB_CENTER_Y;

		RenderSystem.enableBlend();
		context.setColor(1.0F, 1.0F, 1.0F, alpha);
		try {
			context.blit(WHEEL_TEXTURE,
					drawX, drawY,
					0.0F, 0.0F,
					WHEEL_WIDTH, WHEEL_HEIGHT,
					WHEEL_WIDTH, WHEEL_HEIGHT);

			for (int slot = 0; slot < GunAmmoData.SIZE; slot++) {
				int left = drawX + AmmoStorageScreenHandler.slotX(slot);
				int top = drawY + AmmoStorageScreenHandler.slotY(slot);
				ItemStack stack = items.get(slot);
				boolean hasAmmo = !stack.isEmpty() && AmmoItems.isAmmo(stack);
				if (slot == hoveredSlot && hasAmmo) {
					context.fill(left - 1, top - 1, left + 17, top + 17,
							withAlpha(0x7040FFF0, alpha));
				} else if (slot == selectedSlot) {
					context.fill(left - 1, top - 1, left + 17, top + 17,
							withAlpha(0x66FFD24A, alpha));
				} else if (!hasAmmo) {
					context.fill(left, top, left + 16, top + 16,
							withAlpha(0x55000000, alpha));
				}
				if (hasAmmo) {
					context.renderItem(stack, left, top);
					String count = String.valueOf(stack.getCount());
					int textW = client.font.width(count);
					context.drawString(client.font, count,
							left + 16 - textW, top + 9,
							withAlpha(0xFFFFFFFF, alpha));
				}
			}

			int labelSlot = hoveredSlot >= 0 ? hoveredSlot : selectedSlot;
			ItemStack labelStack = labelSlot >= 0 && labelSlot < items.size()
					? items.get(labelSlot) : ItemStack.EMPTY;
			Component caption = !labelStack.isEmpty() && AmmoItems.isAmmo(labelStack)
					? labelStack.getHoverName()
					: Component.translatable("text.mechaniciancombat.empty");
			int textColor = hoveredSlot >= 0 ? 0xFF7CF5C8 : 0xFFE9E6E3;
			int captionW = client.font.width(caption);
			int captionY = drawY + WHEEL_HEIGHT + 2;
			context.fill(hubScreenX - captionW / 2 - 4, captionY - 2,
					hubScreenX + captionW / 2 + 4, captionY + 10,
					withAlpha(0x99101418, alpha));
			context.drawString(client.font, caption,
					hubScreenX - captionW / 2, captionY,
					withAlpha(textColor, alpha));
		} finally {
			context.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		}
	}

	private static int withAlpha(int argb, float factor) {
		int baseAlpha = (argb >>> 24) & 0xFF;
		int scaled = Math.max(4, Math.min(255, Math.round(baseAlpha * factor)));
		return (scaled << 24) | (argb & 0x00FFFFFF);
	}
}
