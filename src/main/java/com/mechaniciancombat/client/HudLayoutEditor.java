package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Mouse-unlocked editor for the two floating information panels. */
public final class HudLayoutEditor extends Screen {
	private static final String CONFIG_FILE =
			"mechaniciancombat-hud-layout.properties";
	private static final String AMMO_X = "ammo.offsetX";
	private static final String AMMO_Y = "ammo.offsetY";
	private static final String BACKPACK_X = "backpack.offsetX";
	private static final String BACKPACK_Y = "backpack.offsetY";

	private enum Target {
		NONE,
		AMMO,
		BACKPACK
	}

	private static boolean loaded;
	private static boolean toggleHeld;
	private static int ammoOffsetX;
	private static int ammoOffsetY;
	private static int backpackOffsetX;
	private static int backpackOffsetY;

	private Target dragging = Target.NONE;
	private double dragStartMouseX;
	private double dragStartMouseY;
	private int dragStartOffsetX;
	private int dragStartOffsetY;

	private HudLayoutEditor() {
		super(Component.translatable("screen.mechaniciancombat.hud_layout"));
	}

	public static void pollToggle(Minecraft client) {
		boolean below = client.getWindow() != null
				&& InputConstants.isKeyDown(client.getWindow().getWindow(),
						GLFW.GLFW_KEY_KP_5);
		boolean pressed = below && !toggleHeld;
		toggleHeld = below;
		if (!pressed) {
			return;
		}
		if (client.screen instanceof HudLayoutEditor) {
			client.setScreen(null);
		} else if (client.screen == null
				&& client.player != null && client.level != null) {
			ensureLoaded(client);
			client.setScreen(new HudLayoutEditor());
		}
	}

	public static boolean isActive(Screen screen) {
		return screen instanceof HudLayoutEditor;
	}

	public static int ammoOffsetX() {
		ensureLoaded(Minecraft.getInstance());
		return ammoOffsetX;
	}

	public static int ammoOffsetY() {
		ensureLoaded(Minecraft.getInstance());
		return ammoOffsetY;
	}

	public static int backpackOffsetX() {
		ensureLoaded(Minecraft.getInstance());
		return backpackOffsetX;
	}

	public static int backpackOffsetY() {
		ensureLoaded(Minecraft.getInstance());
		return backpackOffsetY;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return super.mouseClicked(mouseX, mouseY, button);
		}
		Minecraft client = Minecraft.getInstance();
		int width = client.getWindow().getGuiScaledWidth();
		int height = client.getWindow().getGuiScaledHeight();
		Target target = hitTarget(width, height, mouseX, mouseY);
		if (target == Target.NONE) {
			return false;
		}
		dragging = target;
		dragStartMouseX = mouseX;
		dragStartMouseY = mouseY;
		if (target == Target.AMMO) {
			dragStartOffsetX = ammoOffsetX;
			dragStartOffsetY = ammoOffsetY;
		} else {
			dragStartOffsetX = backpackOffsetX;
			dragStartOffsetY = backpackOffsetY;
		}
		return true;
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button,
			double deltaX, double deltaY) {
		if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT
				|| dragging == Target.NONE) {
			return super.mouseDragged(mouseX, mouseY, button,
					deltaX, deltaY);
		}
		Minecraft client = Minecraft.getInstance();
		int width = client.getWindow().getGuiScaledWidth();
		int height = client.getWindow().getGuiScaledHeight();
		int nextX = (int) Math.round(dragStartOffsetX
				+ mouseX - dragStartMouseX);
		int nextY = (int) Math.round(dragStartOffsetY
				+ mouseY - dragStartMouseY);
		if (dragging == Target.AMMO) {
			ammoOffsetX = clamp(nextX,
					-AmmoInfoHud.defaultPanelX(width),
					width - AmmoInfoHud.panelWidth()
							- AmmoInfoHud.defaultPanelX(width));
			ammoOffsetY = clamp(nextY,
					-AmmoInfoHud.defaultPanelY(height),
					height - AmmoInfoHud.panelHeight()
							- AmmoInfoHud.defaultPanelY(height));
		} else {
			backpackOffsetX = clamp(nextX,
					-CombatBackpackHud.defaultPanelX(width),
					width - CombatBackpackHud.panelWidth()
							- CombatBackpackHud.defaultPanelX(width));
			backpackOffsetY = clamp(nextY,
					-CombatBackpackHud.defaultPanelY(height),
					height - CombatBackpackHud.panelHeight()
							- CombatBackpackHud.defaultPanelY(height));
		}
		return true;
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT
				&& dragging != Target.NONE) {
			dragging = Target.NONE;
			save(Minecraft.getInstance());
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
			Minecraft.getInstance().setScreen(null);
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY,
			float delta) {
		super.render(context, mouseX, mouseY, delta);
		Minecraft client = Minecraft.getInstance();
		String hint = "小键盘5：退出  |  拖动枪械/背包信息面板  |  像素吸附";
		int textWidth = client.font.width(hint);
		int left = context.guiWidth() / 2 - textWidth / 2 - 6;
		int top = 8;
		context.fill(left, top, left + textWidth + 12, top + 14,
				0xA0101014);
		context.drawString(client.font, hint,
				left + 6, top + 3, 0xFFE9E6E3, false);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		save(Minecraft.getInstance());
		super.removed();
	}

	private static Target hitTarget(int width, int height,
			double mouseX, double mouseY) {
		int backpackX = CombatBackpackHud.panelX(width);
		int backpackY = CombatBackpackHud.panelY(height);
		if (contains(mouseX, mouseY, backpackX, backpackY,
				CombatBackpackHud.panelWidth(),
				CombatBackpackHud.panelHeight())) {
			return Target.BACKPACK;
		}
		int ammoX = AmmoInfoHud.panelX(width);
		int ammoY = AmmoInfoHud.panelY(height);
		if (contains(mouseX, mouseY, ammoX, ammoY,
				AmmoInfoHud.panelWidth(), AmmoInfoHud.panelHeight())) {
			return Target.AMMO;
		}
		return Target.NONE;
	}

	private static boolean contains(double mouseX, double mouseY,
			int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width
				&& mouseY >= y && mouseY < y + height;
	}

	private static int clamp(int value, int minimum, int maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}

	private static void ensureLoaded(Minecraft client) {
		if (loaded) {
			return;
		}
		loaded = true;
		Path path = configPath(client);
		if (!Files.isRegularFile(path)) {
			return;
		}
		Properties properties = new Properties();
		try (BufferedReader reader = Files.newBufferedReader(
				path, StandardCharsets.UTF_8)) {
			properties.load(reader);
			ammoOffsetX = integer(properties, AMMO_X);
			ammoOffsetY = integer(properties, AMMO_Y);
			backpackOffsetX = integer(properties, BACKPACK_X);
			backpackOffsetY = integer(properties, BACKPACK_Y);
		} catch (Exception exception) {
			TkGun.LOGGER.warn(
					"[mechaniciancombat] Unable to load HUD layout",
					exception);
		}
	}

	private static int integer(Properties properties, String key) {
		try {
			return Integer.parseInt(properties.getProperty(key, "0"));
		} catch (NumberFormatException ignored) {
			return 0;
		}
	}

	private static void save(Minecraft client) {
		Path path = configPath(client);
		Properties properties = new Properties();
		properties.setProperty(AMMO_X, Integer.toString(ammoOffsetX));
		properties.setProperty(AMMO_Y, Integer.toString(ammoOffsetY));
		properties.setProperty(BACKPACK_X, Integer.toString(backpackOffsetX));
		properties.setProperty(BACKPACK_Y, Integer.toString(backpackOffsetY));
		try {
			Files.createDirectories(path.getParent());
			try (BufferedWriter writer = Files.newBufferedWriter(
					path, StandardCharsets.UTF_8)) {
				properties.store(writer,
						"MechanicianCombat HUD pixel offsets");
			}
		} catch (Exception exception) {
			TkGun.LOGGER.warn(
					"[mechaniciancombat] Unable to save HUD layout",
					exception);
		}
	}

	private static Path configPath(Minecraft client) {
		return client.gameDirectory.toPath().resolve("config")
				.resolve(CONFIG_FILE);
	}
}
