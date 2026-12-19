package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.GunAmmoData;
import com.mechaniciancombat.net.SwitchAmmoPayload;
import com.mechaniciancombat.client.ClientNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceLocation;

/**
 * Left-bottom ammunition readout for firearms. The authored four-frame
 * expansion is 96x96 and plays at 100 ms per frame; the selected 1..8 overlay
 * is shown only after that expansion finishes.
 */
public final class AmmoInfoHud {
	private static final ResourceLocation[] EXPAND_FRAMES = {
			TkGun.id("textures/gui/ammo_info/expand_0.png"),
			TkGun.id("textures/gui/ammo_info/expand_1.png"),
			TkGun.id("textures/gui/ammo_info/expand_2.png"),
			TkGun.id("textures/gui/ammo_info/expand_3.png")
	};
	private static final ResourceLocation[] AMMO_OVERLAYS = {
			TkGun.id("textures/gui/ammo_info/ammo_1.png"),
			TkGun.id("textures/gui/ammo_info/ammo_2.png"),
			TkGun.id("textures/gui/ammo_info/ammo_3.png"),
			TkGun.id("textures/gui/ammo_info/ammo_4.png"),
			TkGun.id("textures/gui/ammo_info/ammo_5.png"),
			TkGun.id("textures/gui/ammo_info/ammo_6.png"),
			TkGun.id("textures/gui/ammo_info/ammo_7.png"),
			TkGun.id("textures/gui/ammo_info/ammo_8.png")
	};
	private static final ResourceLocation CHAMBER_CROSS =
			TkGun.id("textures/gui/ammo_info/chamber_cross.png");
	private static final int[][] CHAMBER_POSITIONS = {
			{11, 71}, {7, 75}, {7, 81}, {11, 85},
			{17, 85}, {21, 81}, {21, 75}, {17, 71}
	};

	private static final int SIZE = 96;
	private static final int TICKS_PER_FRAME = 2;
	private static final int EXPAND_TICKS =
			EXPAND_FRAMES.length * TICKS_PER_FRAME;
	private static final long WHEEL_DEDUPE_NANOS = 80_000_000L;

	private static int expandElapsed = EXPAND_TICKS;
	private static int displaySelected = -1;
	private static Item trackedGunItem;
	private static int trackedGunSlot = -1;
	private static boolean wasHolding;
	private static long lastWheelNanos;

	private AmmoInfoHud() {
	}

	public static void wheel(int direction) {
		long now = System.nanoTime();
		if (now - lastWheelNanos < WHEEL_DEDUPE_NANOS) {
			return;
		}
		lastWheelNanos = now;
		request(direction);
	}

	public static void request(int direction) {
		direction = Integer.signum(direction);
		Minecraft client = Minecraft.getInstance();
		if (direction == 0 || client.player == null || client.level == null
				|| client.screen != null
				|| !TkGun.holdingGun(client.player)
				|| TkGun.isMeleeWeapon(client.player)) {
			return;
		}
		if (client.getConnection() != null) {
			ClientNetwork.send(new SwitchAmmoPayload(direction));
		}
		client.getSoundManager().play(SimpleSoundInstance.forUI(
				SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.0F));
	}

	public static void tick(Minecraft client) {
		if (client.player == null || client.level == null
				|| (client.screen != null
					&& !HudLayoutEditor.isActive(client.screen))
				|| !TkGun.holdingGun(client.player)
				|| TkGun.isMeleeWeapon(client.player)) {
			reset();
			return;
		}
		ItemStack gun = GunAmmoData.heldGun(client.player);
		int slot = client.player.getInventory().selected;
		if (!wasHolding || gun.getItem() != trackedGunItem
				|| slot != trackedGunSlot) {
			trackedGunItem = gun.getItem();
			trackedGunSlot = slot;
			expandElapsed = 0;
		}
		wasHolding = true;
		expandElapsed = Math.min(EXPAND_TICKS, expandElapsed + 1);
		displaySelected = GunAmmoData.selected(gun);
	}

	public static int displayedSelectedSlot() {
		return displaySelected;
	}

	public static void render(GuiGraphics context) {
		Minecraft client = Minecraft.getInstance();
		if (!wasHolding || client.player == null || client.level == null
				|| client.options.hideGui
				|| (client.screen != null
					&& !HudLayoutEditor.isActive(client.screen))
				|| !TkGun.holdingGun(client.player)
				|| TkGun.isMeleeWeapon(client.player)
				|| !HelmetClientState.isVisorOccluded(client.player)) {
			return;
		}
		int frame = Math.min(EXPAND_FRAMES.length - 1,
				expandElapsed / TICKS_PER_FRAME);
		int x = panelX(context);
		int y = panelY(context);
		context.blit(EXPAND_FRAMES[frame], x, y,
				0.0F, 0.0F, SIZE, SIZE, SIZE, SIZE);
		if (expandElapsed >= EXPAND_TICKS) {
			renderOccupiedChambers(context, client, x, y);
			renderChamberIndicator(context, client, x, y);
			if (displaySelected >= 0
					&& displaySelected < AMMO_OVERLAYS.length) {
				renderAmmoText(context, client, x, y);
			}
		}
	}

	static int panelX(GuiGraphics context) {
		return panelX(context.guiWidth());
	}

	static int panelX(int windowWidth) {
		int base = defaultPanelX(windowWidth);
		return clamp(base + HudLayoutEditor.ammoOffsetX(),
				0, Math.max(0, windowWidth - SIZE));
	}

	static int defaultPanelX(int windowWidth) {
		return Math.max(0, windowWidth / 2 - 272);
	}

	static int panelY(GuiGraphics context) {
		return panelY(context.guiHeight());
	}

	static int panelY(int windowHeight) {
		int base = defaultPanelY(windowHeight);
		return clamp(base + HudLayoutEditor.ammoOffsetY(),
				0, Math.max(0, windowHeight - SIZE));
	}

	static int defaultPanelY(int windowHeight) {
		return Math.max(0, windowHeight - 107);
	}

	static int panelWidth() {
		return SIZE;
	}

	static int panelHeight() {
		return SIZE;
	}

	private static int clamp(int value, int minimum, int maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}

	private static void renderOccupiedChambers(GuiGraphics context,
			Minecraft client, int x, int y) {
		ItemStack gun = GunAmmoData.heldGun(client.player);
		var items = GunAmmoData.read(gun,
				client.level.registryAccess());
		for (int slot = 0; slot < CHAMBER_POSITIONS.length; slot++) {
			if (items.get(slot).isEmpty()) {
				continue;
			}
			context.blit(CHAMBER_CROSS,
					x + CHAMBER_POSITIONS[slot][0],
					y + CHAMBER_POSITIONS[slot][1],
					0.0F, 0.0F, 4, 4, 4, 4);
		}
	}

	private static void renderChamberIndicator(GuiGraphics context,
			Minecraft client, int x, int y) {
		if (displaySelected < 0
				|| displaySelected >= AMMO_OVERLAYS.length) {
			return;
		}
		ItemStack gun = GunAmmoData.heldGun(client.player);
		var items = GunAmmoData.read(gun,
				client.level.registryAccess());
		if (!items.get(displaySelected).isEmpty()) {
			context.blit(AMMO_OVERLAYS[displaySelected],
					x, y, 0.0F, 0.0F, SIZE, SIZE, SIZE, SIZE);
		}
	}

	private static void renderAmmoText(GuiGraphics context,
			Minecraft client, int x, int y) {
		ItemStack gun = GunAmmoData.heldGun(client.player);
		var items = GunAmmoData.read(gun,
				client.level.registryAccess());
		ItemStack selected = items.get(displaySelected);
		String ammoName = "[" + (displaySelected + 1) + "/"
				+ GunAmmoData.SIZE + "] " + shortAmmoName(selected);
		int capacity = GunClientState.capacity(client.player.getId());
		int loaded = GunClientState.roundsLeft(client.player.getId());
		String mode = GunClientState.focused(client.player.getId())
				? "蹲射" : "腰射";
		String status = GunClientState.isMortar(client.player.getId())
				? "迫击 存" + selectedAmmoTotal(items, selected)
				: mode + " 匣" + loaded + "/" + capacity
						+ " 存" + selectedAmmoTotal(items, selected);
		int left = x + 30;
		int maxWidth = 61;
		context.enableScissor(left, y + 69, x + 93, y + 90);
		try {
			context.drawString(client.font,
					client.font.plainSubstrByWidth(ammoName, maxWidth),
					left, y + 70, 0xFFE9E6E3, false);
			context.drawString(client.font,
					client.font.plainSubstrByWidth(status, maxWidth),
					left, y + 79, 0xFFA7ADB3, false);
		} finally {
			context.disableScissor();
		}
	}

	private static String shortAmmoName(ItemStack stack) {
		if (stack.isEmpty()) {
			return "空";
		}
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		return switch (path) {
			case "bolt" -> "熔铁";
			case "cutting_bolt" -> "切割";
			case "sculk_bolt" -> "幽匿";
			case "explosive_bolt" -> "爆破";
			case "rose_quartz_bolt" -> "玫石";
			case "armor_piercing_bolt" -> "电浆弹";
			default -> stack.getHoverName().getString();
		};
	}

	private static int selectedAmmoTotal(java.util.List<ItemStack> items,
			ItemStack selected) {
		if (selected.isEmpty()) {
			return 0;
		}
		var id = BuiltInRegistries.ITEM.getKey(selected.getItem());
		int total = 0;
		for (ItemStack stack : items) {
			if (!stack.isEmpty()
					&& BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void reset() {
		expandElapsed = EXPAND_TICKS;
		displaySelected = -1;
		trackedGunItem = null;
		trackedGunSlot = -1;
		wasHolding = false;
	}
}
