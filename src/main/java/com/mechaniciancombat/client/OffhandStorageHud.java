package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackAmmoData;
import com.mechaniciancombat.item.BackpackLauncherRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws the vanilla-style right-side backpack ammunition slot (when outside the
 * integrated armor HUD) and highlights the vanilla offhand slot when an offhand
 * heavy cannon is actively wielded.
 */
public final class OffhandStorageHud {
	private static final ResourceLocation VANILLA_OFFHAND_RIGHT =
			new ResourceLocation("hud/hotbar_offhand_right");
	private static final ResourceLocation VANILLA_HOTBAR_SELECTION =
			new ResourceLocation("hud/hotbar_selection");

	public static void render(GuiGraphics context) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.options.hideGui
				|| ArmorIntegratedHud.shouldReplaceVanillaHud()) {
			return;
		}
		int width = context.guiWidth();
		int height = context.guiHeight();

		// Vanilla HUD: right side of hotbar shows the backpack launcher slot
		// using the vanilla right-offhand frame so the left offhand slot stays
		// dedicated to the player's actual offhand (including heavy cannons).
		if (BackpackLauncherRules.hasActiveLauncher(client.player)) {
			ItemStack stored = BackpackAmmoData.stored(client.player);
			boolean battleBanner =
					BackpackLauncherRules.isBattleBannerInstalled(client.player);
			int x = width / 2 + 91;
			int y = height - 23;
			com.mechaniciancombat.client.GuiCompat.blitSprite(context, VANILLA_OFFHAND_RIGHT, x, y, 29, 24);
			int itemX = x + 10;
			int itemY = y + 3;
			if (!stored.isEmpty() && battleBanner) {
				drawItemWithoutCooldown(context, client, stored, itemX, itemY);
			} else if (!stored.isEmpty()) {
				context.renderItem(stored, itemX, itemY);
				context.renderItemDecorations(client.font, stored, itemX, itemY);
			}
		}

		// Highlight vanilla's offhand slot when the offhand heavy cannon is active.
		if (TkGun.isHeavyGunActive(client.player)) {
			HumanoidArm offhandArm = client.player.getMainArm().getOpposite();
			int slotX = offhandArm == HumanoidArm.LEFT
					? width / 2 - 91 - 29 - 1
					: width / 2 + 91 + 6;
			com.mechaniciancombat.client.GuiCompat.blitSprite(context, VANILLA_HOTBAR_SELECTION,
					slotX, height - 23, 24, 23);
		}
	}

	static void drawItemWithoutCooldown(GuiGraphics context,
			Minecraft client, ItemStack stack, int x, int y) {
		context.renderItem(stack, x, y);
		if (stack.getCount() > 1) {
			String count = String.valueOf(stack.getCount());
			context.drawString(client.font, count,
					x + 19 - client.font.width(count) - 2,
					y + 9, 0xFFFFFFFF, true);
		}
	}

	private OffhandStorageHud() {
	}
}
