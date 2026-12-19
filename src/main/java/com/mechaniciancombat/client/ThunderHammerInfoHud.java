package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** 雷锤 GH-EX 蓄力与冷却信息面板。 */
public final class ThunderHammerInfoHud {
	private static final ResourceLocation[] EXPAND = {
			TkGun.id("textures/gui/hammer_info/expand_0.png"),
			TkGun.id("textures/gui/hammer_info/expand_1.png"),
			TkGun.id("textures/gui/hammer_info/expand_2.png"),
			TkGun.id("textures/gui/hammer_info/expand_3.png")
	};
	private static final int SIZE = 96;
	private static final int TICKS_PER_FRAME = 2;
	private static final int EXPAND_TICKS = EXPAND.length * TICKS_PER_FRAME;
	private static int expandElapsed = EXPAND_TICKS;
	private static Item trackedItem;
	private static int trackedSlot = -1;
	private static boolean wasHolding;

	private ThunderHammerInfoHud() {
	}

	public static void tick(Minecraft client) {
		if (client.player == null || client.level == null
				|| client.screen != null || !TkGun.isThunderHammer(client.player)) {
			reset();
			return;
		}
		ItemStack held = client.player.getMainHandItem();
		int slot = client.player.getInventory().selected;
		if (!wasHolding || held.getItem() != trackedItem || slot != trackedSlot) {
			trackedItem = held.getItem();
			trackedSlot = slot;
			expandElapsed = 0;
		}
		wasHolding = true;
		expandElapsed = Math.min(EXPAND_TICKS, expandElapsed + 1);
	}

	public static void render(GuiGraphics graphics) {
		Minecraft client = Minecraft.getInstance();
		if (!wasHolding || client.player == null || client.options.hideGui
				|| client.screen != null || !TkGun.isThunderHammer(client.player)) {
			return;
		}
		int frame = Math.min(EXPAND.length - 1, expandElapsed / TICKS_PER_FRAME);
		int x = graphics.guiWidth() / 2 - 272;
		int y = graphics.guiHeight() - 107;
		graphics.blit(EXPAND[frame], x, y, 0, 0, SIZE, SIZE, SIZE, SIZE);
		if (expandElapsed < EXPAND_TICKS) {
			return;
		}
		GunClientState.Entry entry = GunClientState.get(client.player.getId());
		int charge = 0;
		if (entry != null) {
			if (entry.thunderHammerExHolding) {
				charge = TkGun.thunderHammerExStage(entry.elapsed);
			} else if (entry.thunderHammerExAttack || entry.thunderHammerExReturning) {
				charge = entry.thunderHammerExStage;
			}
		}
		ItemStack held = client.player.getMainHandItem();
		var cooldowns = client.player.getCooldowns();
		boolean cooling = cooldowns.isOnCooldown(held.getItem());
		float progress = cooling ? cooldowns.getCooldownPercent(held.getItem(), 0.0F) : 0.0F;
		int seconds = progress <= 0.0F ? 0 : Math.max(1, (int) Math.ceil(progress
				* (TkGun.THUNDER_HAMMER_EX_STAGE1_COOLDOWN_TICKS / 20.0D)));
		graphics.drawString(client.font, "蓄力 " + charge + "/4", x + 30, y + 71,
				0xFFE9E6E3, false);
		graphics.drawString(client.font, cooling ? "冷却 " + seconds + "秒" : "冷却 就绪",
				x + 30, y + 80, 0xFFA7ADB3, false);
	}

	private static void reset() {
		expandElapsed = EXPAND_TICKS;
		trackedItem = null;
		trackedSlot = -1;
		wasHolding = false;
	}
}
