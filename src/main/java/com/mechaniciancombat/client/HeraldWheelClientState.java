package com.mechaniciancombat.client;

import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.BackpackPlatform;
import com.mechaniciancombat.net.HeraldStatusPayload;
import com.mechaniciancombat.net.HeraldSummonSelectPayload;
import com.mechaniciancombat.client.ClientNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;

/**
 * Client-side state for Herald's hold-X radial summon wheel and per-summon
 * cooldown mirror.
 */
public final class HeraldWheelClientState {
	public static final String SUMMON_GOLEM = ArmorUpgradeData.HERALD_SUMMON_GOLEM;
	public static final String SUMMON_FORTRESS = ArmorUpgradeData.HERALD_SUMMON_FORTRESS;
	/** 8-direction clockwise wheel slots starting from top (12 o'clock). */
	public static final int SLOT_COUNT = 8;
	public static final int HOLD_OPEN_TICKS = 4;

	private static boolean open;
	private static long openedAtMs;
	private static boolean closing;
	private static long closedAtMs;
	private static long closeStartElapsedMs;
	private static int hoveredSlot = -1;
	private static String selectedSummonId = SUMMON_GOLEM;
	private static int golemCooldownTicks;
	private static int fortressCooldownTicks;
	private static int antennaBriefCooldownTicks;

	private HeraldWheelClientState() {
	}

	public static void applyStatus(HeraldStatusPayload payload) {
		if (payload == null) {
			return;
		}
		if (payload.selectedSummonId() != null
				&& !payload.selectedSummonId().isEmpty()) {
			selectedSummonId = payload.selectedSummonId();
		}
		golemCooldownTicks = Math.max(0, payload.golemCooldownTicks());
		fortressCooldownTicks = Math.max(0, payload.fortressCooldownTicks());
		antennaBriefCooldownTicks = Math.max(0, payload.antennaBriefCooldownTicks());
	}

	public static void tick(Minecraft client) {
		if (golemCooldownTicks > 0) {
			golemCooldownTicks--;
		}
		if (fortressCooldownTicks > 0) {
			fortressCooldownTicks--;
		}
		if (antennaBriefCooldownTicks > 0) {
			antennaBriefCooldownTicks--;
		}
		if (!open) {
			return;
		}
		if (client == null || client.player == null || client.level == null
				|| client.screen != null
				|| !ArmorUpgradeData.hasHeraldAntenna(client.player)) {
			cancelClose(client);
			return;
		}
		updateHover(client);
	}

	public static boolean isOpen() {
		return open;
	}

	public static long openElapsedMs() {
		return open ? Math.max(0L, System.currentTimeMillis() - openedAtMs) : 0L;
	}

	public static boolean isClosing() {
		return closing;
	}

	public static long closeElapsedMs() {
		return closing ? Math.max(0L, System.currentTimeMillis() - closedAtMs) : 0L;
	}

	public static long closeStartElapsedMs() {
		return closeStartElapsedMs;
	}

	public static void finishClosing() {
		closing = false;
		closedAtMs = 0L;
		closeStartElapsedMs = 0L;
	}

	public static int hoveredSlot() {
		return hoveredSlot;
	}

	public static String selectedSummonId(Minecraft client) {
		if (client != null && client.player != null) {
			ItemStack suit = BackpackPlatform.stack(client.player);
			String persisted = ArmorUpgradeData.heraldSelectedSummon(suit);
			if (!persisted.isEmpty() && isSummonUnlocked(client, persisted)) {
				selectedSummonId = persisted;
			}
		}
		if (client != null && !isSummonUnlocked(client, selectedSummonId)) {
			if (isSummonUnlocked(client, SUMMON_GOLEM)) {
				return SUMMON_GOLEM;
			}
			if (isSummonUnlocked(client, SUMMON_FORTRESS)) {
				return SUMMON_FORTRESS;
			}
		}
		return selectedSummonId;
	}

	public static int cooldownTicksFor(String summonId) {
		if (SUMMON_GOLEM.equals(summonId)) {
			return golemCooldownTicks;
		}
		if (SUMMON_FORTRESS.equals(summonId)) {
			return fortressCooldownTicks;
		}
		return 0;
	}

	public static int antennaBriefCooldownTicks() {
		return antennaBriefCooldownTicks;
	}

	public static String slotSummonId(int slot) {
		return switch (slot) {
			case 0 -> SUMMON_GOLEM;
			case 1 -> SUMMON_FORTRESS;
			default -> "";
		};
	}

	public static boolean isSlotUnlocked(Minecraft client, int slot) {
		String id = slotSummonId(slot);
		return !id.isEmpty() && isSummonUnlocked(client, id);
	}

	public static boolean isSummonUnlocked(Minecraft client, String id) {
		if (client == null || client.player == null || id == null || id.isEmpty()) {
			return false;
		}
		if (SUMMON_GOLEM.equals(id)) {
			return ArmorUpgradeData.hasHeraldGolem(client.player);
		}
		if (SUMMON_FORTRESS.equals(id)) {
			return ArmorUpgradeData.hasHeraldFortress(client.player);
		}
		return false;
	}

	public static void open(Minecraft client) {
		if (open || client == null || client.player == null
				|| client.screen != null) {
			return;
		}
		open = true;
		openedAtMs = System.currentTimeMillis();
		finishClosing();
		hoveredSlot = -1;
		if (client.mouseHandler != null) {
			client.mouseHandler.releaseMouse();
		}
		if (client.getSoundManager() != null) {
			client.getSoundManager().play(SimpleSoundInstance.forUI(
					SoundEvents.UI_BUTTON_CLICK.value(), 1.2F, 0.45F));
		}
	}

	/**
	 * Closes the wheel on X release and commits whichever unlocked slot is
	 * currently hovered (switching active summon without firing immediately).
	 */
	public static void confirmAndClose(Minecraft client) {
		if (!open) {
			return;
		}
		if (client != null) {
			updateHover(client);
		}
		int chosen = hoveredSlot;
		long elapsedOnClose = openElapsedMs();
		open = false;
		hoveredSlot = -1;
		if (client != null && client.screen == null
				&& client.mouseHandler != null) {
			client.mouseHandler.grabMouse();
		}
		if (chosen >= 0 && isSlotUnlocked(client, chosen)) {
			String summonId = slotSummonId(chosen);
			selectedSummonId = summonId;
			ClientNetwork.send(new HeraldSummonSelectPayload(summonId));
			if (client != null && client.getSoundManager() != null) {
				client.getSoundManager().play(SimpleSoundInstance.forUI(
						SoundEvents.NOTE_BLOCK_CHIME.value(), 1.25F, 0.5F));
			}
			closing = true;
			closedAtMs = System.currentTimeMillis();
			closeStartElapsedMs = elapsedOnClose;
		} else {
			finishClosing();
		}
	}

	public static void cancelClose(Minecraft client) {
		boolean wasOpen = open;
		open = false;
		finishClosing();
		hoveredSlot = -1;
		if (wasOpen && client != null && client.screen == null
				&& client.mouseHandler != null) {
			client.mouseHandler.grabMouse();
		}
	}

	public static void reset() {
		open = false;
		finishClosing();
		hoveredSlot = -1;
		selectedSummonId = SUMMON_GOLEM;
		golemCooldownTicks = 0;
		fortressCooldownTicks = 0;
		antennaBriefCooldownTicks = 0;
	}

	private static void updateHover(Minecraft client) {
		if (client.mouseHandler == null || client.getWindow() == null) {
			hoveredSlot = -1;
			return;
		}
		int fbWidth = Math.max(1, client.getWindow().getWidth());
		int fbHeight = Math.max(1, client.getWindow().getHeight());
		int scaledWidth = client.getWindow().getGuiScaledWidth();
		int scaledHeight = client.getWindow().getGuiScaledHeight();
		double mouseX = client.mouseHandler.xpos() * scaledWidth / (double) fbWidth;
		double mouseY = client.mouseHandler.ypos() * scaledHeight / (double) fbHeight;
		double centerX = scaledWidth / 2.0D;
		double centerY = scaledHeight / 2.0D;
		double dx = mouseX - centerX;
		double dy = mouseY - centerY;
		double distSq = dx * dx + dy * dy;
		int nextHover = -1;
		// Deadzone around the center hub so merely opening the wheel without
		// moving the cursor keeps the previous summon unchanged.
		if (distSq >= 12.0D * 12.0D) {
			// Angle clockwise from 12 o'clock (top = 0 deg, right = 90 deg).
			double angleDeg = Math.toDegrees(Math.atan2(dx, -dy));
			if (angleDeg < 0.0D) {
				angleDeg += 360.0D;
			}
			int sector = (int) Math.floor(((angleDeg + 22.5D) % 360.0D) / 45.0D);
			if (sector >= 0 && sector < SLOT_COUNT
					&& isSlotUnlocked(client, sector)) {
				nextHover = sector;
			}
		}
		if (nextHover != hoveredSlot) {
			hoveredSlot = nextHover;
			if (nextHover >= 0 && client.getSoundManager() != null) {
				client.getSoundManager().play(SimpleSoundInstance.forUI(
						SoundEvents.UI_BUTTON_CLICK.value(), 1.5F, 0.35F));
			}
		}
	}
}
