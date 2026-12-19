package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;

/**
 * GH-EX charge/cooldown panel. It deliberately shares the firearm panel's
 * position, size, expansion timing and tail-frame behaviour.
 */
public final class ThunderHammerInfoHud {
	private static final ResourceLocation[] EXPAND_FRAMES = {
			TkGun.id("textures/gui/hammer_info/expand_0.png"),
			TkGun.id("textures/gui/hammer_info/expand_1.png"),
			TkGun.id("textures/gui/hammer_info/expand_2.png"),
			TkGun.id("textures/gui/hammer_info/expand_3.png")
	};
	private static final int SIZE = 96;
	private static final int TICKS_PER_FRAME = 2;
	private static final int EXPAND_TICKS =
			EXPAND_FRAMES.length * TICKS_PER_FRAME;
	private static final int TEXT_X = 30;
	private static final int TEXT_TOP = 70;
	private static final int TEXT_WIDTH = 61;

	private static int expandElapsed = EXPAND_TICKS;
	private static Item trackedItem;
	private static int trackedSlot = -1;
	private static boolean wasHolding;

	private ThunderHammerInfoHud() {
	}

	public static void tick(Minecraft client) {
		if (client.player == null || client.level == null
				|| (client.screen != null
					&& !HudLayoutEditor.isActive(client.screen))
				|| !TkGun.isThunderHammer(client.player)) {
			reset();
			return;
		}
		ItemStack held = client.player.getMainHandItem();
		int slot = client.player.getInventory().selected;
		if (!wasHolding || held.getItem() != trackedItem
				|| slot != trackedSlot) {
			trackedItem = held.getItem();
			trackedSlot = slot;
			expandElapsed = 0;
		}
		wasHolding = true;
		expandElapsed = Math.min(EXPAND_TICKS, expandElapsed + 1);
	}

	public static void render(GuiGraphics context) {
		Minecraft client = Minecraft.getInstance();
		if (!wasHolding || client.player == null || client.level == null
				|| client.options.hideGui
				|| (client.screen != null
					&& !HudLayoutEditor.isActive(client.screen))
				|| !TkGun.isThunderHammer(client.player)
				|| !HelmetClientState.isVisorOccluded(client.player)) {
			return;
		}
		int frame = Math.min(EXPAND_FRAMES.length - 1,
				expandElapsed / TICKS_PER_FRAME);
		int x = AmmoInfoHud.panelX(context);
		int y = AmmoInfoHud.panelY(context);
		context.blit(EXPAND_FRAMES[frame], x, y,
				0.0F, 0.0F, SIZE, SIZE, SIZE, SIZE);
		if (expandElapsed >= EXPAND_TICKS) {
			drawStatus(context, x, y);
		}
	}

	private static void drawStatus(GuiGraphics context, int x, int y) {
		Minecraft client = Minecraft.getInstance();
		int playerId = client.player.getId();
		GunClientState.Entry entry = GunClientState.get(playerId);
		int charge = 0;
		if (entry != null) {
			if (entry.thunderHammerExHolding) {
				charge = TkGun.thunderHammerExStage(entry.elapsed);
			} else if (entry.thunderHammerExAttack
					|| entry.thunderHammerExReturning) {
				charge = entry.thunderHammerExStage
						== TkGun.THUNDER_HAMMER_EX_STAGE_FALL_SLAM
						? 0 : entry.thunderHammerExStage;
			}
		}
		ItemStack held = client.player.getMainHandItem();
		var cooldowns = client.player.getCooldowns();
		boolean cooling = cooldowns.isOnCooldown(held.getItem());
		float progress = cooling
				? cooldowns.getCooldownPercent(held.getItem(), 0.0F)
				: 0.0F;
		int cooldownSeconds = progress <= 0.0F ? 0 : Math.max(1,
				(int) Math.ceil(progress
						* (TkGun.THUNDER_HAMMER_EX_STAGE1_COOLDOWN_TICKS
								/ 20.0D)));
		String chargeLine = "蓄力 " + charge + "/4";
		String cooldownLine = cooling
				? "冷却 " + cooldownSeconds + "秒" : "冷却 就绪";
		int left = x + TEXT_X;
		context.enableScissor(left, y + TEXT_TOP, x + 93, y + 90);
		try {
			context.drawString(client.font,
					client.font.plainSubstrByWidth(chargeLine, TEXT_WIDTH),
					left, y + TEXT_TOP + 1, 0xFFE9E6E3, false);
			context.drawString(client.font,
					client.font.plainSubstrByWidth(cooldownLine, TEXT_WIDTH),
					left, y + TEXT_TOP + 10, 0xFFA7ADB3, false);
		} finally {
			context.disableScissor();
		}
	}

	private static void reset() {
		expandElapsed = EXPAND_TICKS;
		trackedItem = null;
		trackedSlot = -1;
		wasHolding = false;
	}
}
