package com.tk.gun.client.screen;

import com.tk.gun.client.ArmorDressingClientState;
import com.tk.gun.client.ModGuiFadeOverlay;
import com.tk.gun.client.PlayerLocomotionAnimation;
import com.tk.gun.client.TkGunClient;
import com.tk.gun.net.EquipmentTreeActionPayload;
import com.tk.gun.screen.EquipmentModificationScreenHandler;
import com.tk.gun.screen.EquipmentTreeNode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Unified draggable armor/backpack skill tree with a fixed player preview. */
public final class EquipmentModificationScreen
		extends HandledScreen<EquipmentModificationScreenHandler> {
	private static final Identifier FRAME_TEXTURE = Identifier.of(
			"mechaniciancombat",
			"textures/gui/container/equipment_modification_frame.png");
	private static final Identifier TREE_TEXTURE = Identifier.of(
			"mechaniciancombat",
			"textures/gui/container/equipment_skill_tree.png");
	private static final int TEXTURE_SIZE = 256;
	private static final int VIEW_X = 7;
	private static final int VIEW_Y = 7;
	private static final int VIEW_WIDTH = 80;
	private static final int VIEW_HEIGHT = 70;
	private static final int PLAYER_X = 98;
	private static final int PLAYER_Y = 7;
	private static final int PLAYER_WIDTH = 70;
	private static final int PLAYER_HEIGHT = 70;
	private static final int TREE_WIDTH = 240;
	private static final int TREE_HEIGHT = 176;
	private static final int NODE_SIZE = 16;

	private int treeOffsetX = VIEW_X;
	private int treeOffsetY = VIEW_Y;
	private boolean draggingTree;
	private double dragDistance;
	private EquipmentTreeNode pressedNode;

	public EquipmentModificationScreen(
			EquipmentModificationScreenHandler handler,
			PlayerInventory inventory, Text title) {
		super(handler, inventory, title);
		backgroundWidth = 176;
		backgroundHeight = 198;
	}

	@Override
	protected void init() {
		super.init();
		if (client != null && client.player != null) {
			PlayerLocomotionAnimation.beginFixedIdlePreview(
					client.player.getId());
		}
	}

	@Override
	public void removed() {
		if (client != null && client.player != null) {
			PlayerLocomotionAnimation.endFixedIdlePreview(
					client.player.getId());
		}
		super.removed();
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (client != null && client.player != null
				&& client.options.inventoryKey.matchesKey(
						keyCode, scanCode)) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		EquipmentTreeNode node = nodeAt(mouseX, mouseY);
		if (button == 0 && insideTreeViewport(mouseX, mouseY)) {
			draggingTree = true;
			dragDistance = 0.0D;
			pressedNode = node;
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button,
			double deltaX, double deltaY) {
		if (draggingTree && button == 0) {
			dragDistance += Math.abs(deltaX) + Math.abs(deltaY);
			treeOffsetX = clamp(treeOffsetX + (int) Math.round(deltaX),
					VIEW_X - TREE_WIDTH + VIEW_WIDTH, VIEW_X);
			treeOffsetY = clamp(treeOffsetY + (int) Math.round(deltaY),
					VIEW_Y - TREE_HEIGHT + VIEW_HEIGHT, VIEW_Y);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (draggingTree && button == 0) {
			boolean click = dragDistance < 3.0D;
			EquipmentTreeNode node = pressedNode;
			draggingTree = false;
			pressedNode = null;
			if (click && node != null) {
				ClientPlayNetworking.send(new EquipmentTreeActionPayload(
						handler.pos(), node.id()));
			}
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	protected void drawBackground(DrawContext context, float delta,
			int mouseX, int mouseY) {
		EquipmentTreeNode hovered = nodeAt(mouseX, mouseY);
		context.enableScissor(
				x + VIEW_X, y + VIEW_Y,
				x + VIEW_X + VIEW_WIDTH,
				y + VIEW_Y + VIEW_HEIGHT);
		try {
			int drawX = x + treeOffsetX;
			int drawY = y + treeOffsetY;
			context.drawTexture(TREE_TEXTURE, drawX, drawY,
					0.0F, 0.0F, TREE_WIDTH, TREE_HEIGHT,
					TEXTURE_SIZE, TEXTURE_SIZE);
			for (EquipmentTreeNode node : EquipmentTreeNode.values()) {
				drawNode(context, node, drawX, drawY, node == hovered);
			}
		} finally {
			context.disableScissor();
		}

		context.drawTexture(FRAME_TEXTURE, x, y,
				0.0F, 0.0F, backgroundWidth, backgroundHeight,
				TEXTURE_SIZE, TEXTURE_SIZE);
		drawPlayerPreview(context);
	}

	private void drawNode(DrawContext context, EquipmentTreeNode node,
			int drawX, int drawY, boolean hovered) {
		int nodeX = drawX + node.cellX();
		int nodeY = drawY + node.cellY();
		boolean active = client != null && client.player != null
				&& node.isActive(client.player);
		if (!node.bakedIcon()) {
			ItemStack stack = node.iconStack();
			if (!stack.isEmpty()) {
				context.drawItem(stack, nodeX, nodeY);
			}
		}
		if (active) {
			context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
					nodeY + NODE_SIZE, 0x2200FF88);
			context.drawBorder(nodeX, nodeY, NODE_SIZE, NODE_SIZE,
					0xFFACFF1A);
		} else if (client != null && client.player != null
				&& !node.parentActive(client.player)) {
			context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
					nodeY + NODE_SIZE, 0x66000000);
		}
		if (hovered) {
			context.drawBorder(nodeX - 1, nodeY - 1,
					NODE_SIZE + 2, NODE_SIZE + 2, 0xFFFFFFFF);
		}
	}

	private void drawPlayerPreview(DrawContext context) {
		if (client == null || client.player == null) {
			return;
		}
		var player = client.player;
		int previous = ArmorDressingClientState.beginPlayerPreview(
				player.getId());
		context.enableScissor(
				x + PLAYER_X + 1, y + PLAYER_Y + 1,
				x + PLAYER_X + PLAYER_WIDTH - 1,
				y + PLAYER_Y + PLAYER_HEIGHT - 1);
		float oldBodyYaw = player.bodyYaw;
		float oldYaw = player.getYaw();
		float oldPitch = player.getPitch();
		float oldPreviousHeadYaw = player.prevHeadYaw;
		float oldHeadYaw = player.headYaw;
		try {
			player.bodyYaw = 180.0F;
			player.setYaw(180.0F);
			player.setPitch(0.0F);
			player.prevHeadYaw = 180.0F;
			player.headYaw = 180.0F;
			float spin = (Util.getMeasuringTimeMs() % 12000L)
					/ 12000.0F * 360.0F;
			float scale = ArmorPreviewConfig.scale() / player.getScale();
			Vector3f translation = new Vector3f(
					0.0F,
					player.getHeight() / 2.0F + 0.0625F * scale,
					0.0F);
			Quaternionf rotation = new Quaternionf()
					.rotateZ((float) Math.PI)
					.rotateY((float) Math.toRadians(spin));
			Quaternionf camera = new Quaternionf()
					.rotateX((float) Math.toRadians(8.0F));
			InventoryScreen.drawEntity(
					context,
					x + PLAYER_X + PLAYER_WIDTH / 2.0F
							+ ArmorPreviewConfig.x(),
					y + PLAYER_Y + PLAYER_HEIGHT / 2.0F
							+ ArmorPreviewConfig.y(),
					scale,
					translation,
					rotation,
					camera,
					player);
		} finally {
			player.bodyYaw = oldBodyYaw;
			player.setYaw(oldYaw);
			player.setPitch(oldPitch);
			player.prevHeadYaw = oldPreviousHeadYaw;
			player.headYaw = oldHeadYaw;
			ArmorDressingClientState.endPlayerPreview(previous);
			context.disableScissor();
		}
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY,
			float delta) {
		super.render(context, mouseX, mouseY, delta);
		EquipmentTreeNode hovered = nodeAt(mouseX, mouseY);
		if (hovered != null) {
			List<Text> tooltip = new ArrayList<>();
			tooltip.add(hovered.iconStack().getName());
			boolean active = client != null && client.player != null
					&& hovered.isActive(client.player);
			tooltip.add(Text.translatable(active
					? "equipment_tree.mechaniciancombat.selected"
					: "equipment_tree.mechaniciancombat.unselected"));
			EquipmentTreeNode parent = hovered.parent();
			if (parent != null) {
				tooltip.add(Text.translatable(
						"equipment_tree.mechaniciancombat.parent",
						parent.iconStack().getName()));
			}
			tooltip.add(Text.translatable(
					"equipment_tree.mechaniciancombat.drag_hint"));
			context.drawTooltip(textRenderer, tooltip, mouseX, mouseY);
		}
		ModGuiFadeOverlay.render(this, context);
	}

	@Override
	protected void drawForeground(DrawContext context,
			int mouseX, int mouseY) {
	}

	private EquipmentTreeNode nodeAt(double mouseX, double mouseY) {
		if (!insideTreeViewport(mouseX, mouseY)) {
			return null;
		}
		int localX = (int) Math.floor(mouseX) - x - treeOffsetX;
		int localY = (int) Math.floor(mouseY) - y - treeOffsetY;
		for (EquipmentTreeNode node : EquipmentTreeNode.values()) {
			if (localX >= node.cellX()
					&& localX < node.cellX() + NODE_SIZE
					&& localY >= node.cellY()
					&& localY < node.cellY() + NODE_SIZE) {
				return node;
			}
		}
		return null;
	}

	private boolean insideTreeViewport(double mouseX, double mouseY) {
		return mouseX >= x + VIEW_X && mouseX < x + VIEW_X + VIEW_WIDTH
				&& mouseY >= y + VIEW_Y
				&& mouseY < y + VIEW_Y + VIEW_HEIGHT;
	}

	private static int clamp(int value, int minimum, int maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}

	public static void registerClientScreen() {
		try {
			Class<?> providerType = Arrays.stream(
							HandledScreens.class.getDeclaredClasses())
					.filter(Class::isInterface)
					.filter(type -> Arrays.stream(type.getDeclaredMethods())
							.anyMatch(method -> "create".equals(method.getName())
									|| method.getParameterCount() == 3))
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"HandledScreens.Provider not found"));
			Object provider = Proxy.newProxyInstance(
					EquipmentModificationScreen.class.getClassLoader(),
					new Class<?>[]{providerType},
					(proxy, method, args) -> {
						if ("create".equals(method.getName())) {
							return new EquipmentModificationScreen(
									(EquipmentModificationScreenHandler) args[0],
									(PlayerInventory) args[1],
									(Text) args[2]);
						}
						return null;
					});
			Method register = Arrays.stream(
							HandledScreens.class.getDeclaredMethods())
					.filter(method -> method.getParameterCount() == 2)
					.filter(method -> method.getParameterTypes()[0]
							.isAssignableFrom(
									net.minecraft.screen.ScreenHandlerType.class))
					.filter(method -> method.getParameterTypes()[1]
							== providerType)
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"HandledScreens.register not found"));
			register.setAccessible(true);
			register.invoke(null, EquipmentModificationScreenHandler.TYPE,
					provider);
		} catch (Throwable error) {
			com.tk.gun.TkGun.LOGGER.error(
					"[mechaniciancombat] Unable to register equipment modification screen",
					error);
		}
	}
}
