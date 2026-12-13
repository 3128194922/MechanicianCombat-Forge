package com.tk.gun.client.screen;

import com.tk.gun.client.ArmorDressingClientState;
import com.tk.gun.client.ModGuiFadeOverlay;
import com.tk.gun.client.PlayerLocomotionAnimation;
import com.tk.gun.net.EquipmentTreeActionPayload;
import com.tk.gun.screen.EquipmentModificationScreenHandler;
import com.tk.gun.screen.EquipmentTreeNode;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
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
	private static final int NODE_SIZE = 16;
	private static final int TREE_PAN_STEP = 16;
	private static final int MAX_TREE_PAN_X = TEXTURE_SIZE - VIEW_WIDTH;
	private static final int LOCK_U = 116;
	private static final int LOCK_V = 18;
	private static final int LOCK_WIDTH = 8;
	private static final int LOCK_HEIGHT = 12;
	private static final int UNEQUIP_BUTTON_X = 151;
	private static final int UNEQUIP_BUTTON_Y = 79;
	private static final int UNEQUIP_BUTTON_SIZE = 17;
	private static final Identifier ACTION_TEXTURE = Identifier.of(
			"mechaniciancombat",
			"textures/gui/container/armor_modification_table.png");

	private EquipmentTreeNode pressedNode;
	private int horizontalScroll;
	private ButtonWidget unequipButton;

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
		unequipButton = addDrawableChild(new ButtonWidget(
				x + UNEQUIP_BUTTON_X, y + UNEQUIP_BUTTON_Y,
				UNEQUIP_BUTTON_SIZE, UNEQUIP_BUTTON_SIZE,
				Text.empty(), button -> ClientPlayNetworking.send(
						new com.tk.gun.net.ArmorDressingUnequipPayload(
								handler.pos())),
				button -> Text.empty()) {
			@Override
			protected void renderWidget(DrawContext context, int mouseX,
					int mouseY, float delta) {
				int u = isHovered() ? 192 : 224;
				context.drawTexture(ACTION_TEXTURE, getX(), getY(),
						u, 48, UNEQUIP_BUTTON_SIZE,
						UNEQUIP_BUTTON_SIZE, TEXTURE_SIZE, TEXTURE_SIZE);
			}
		});
		unequipButton.setTooltip(Tooltip.of(Text.translatable(
				"screen.mechaniciancombat.armor_dressing.unequip")));
		updateUnequipButton();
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
		if (button == 0 && insideTreeViewport(mouseX, mouseY)) {
			pressedNode = nodeAt(mouseX, mouseY);
			return pressedNode != null;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
			double horizontalAmount, double verticalAmount) {
		if (insideTreeViewport(mouseX, mouseY)) {
			double amount = verticalAmount != 0.0D
					? verticalAmount : horizontalAmount;
			if (amount != 0.0D) {
				horizontalScroll = clamp(horizontalScroll
								- (int) Math.round(amount * TREE_PAN_STEP),
						0, MAX_TREE_PAN_X);
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY,
				horizontalAmount, verticalAmount);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (pressedNode != null && button == 0) {
			EquipmentTreeNode node = pressedNode;
			pressedNode = null;
			if (node != null && nodeAt(mouseX, mouseY) == node) {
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
			int drawX = x - horizontalScroll;
			int drawY = y;
			EquipmentTreeNode.ArmorDisplay armorDisplay =
					armorDisplay();
			context.drawTexture(TREE_TEXTURE, drawX, drawY,
					0.0F, 0.0F, TEXTURE_SIZE, TEXTURE_SIZE,
					TEXTURE_SIZE, TEXTURE_SIZE);
			for (EquipmentTreeNode node : EquipmentTreeNode.values()) {
				if (node.category() == EquipmentTreeNode.Category.WARDEN) {
					drawNode(context, node, drawX, drawY,
							node == hovered, armorDisplay);
				}
			}
		} finally {
			context.disableScissor();
		}

		context.drawTexture(FRAME_TEXTURE, x, y,
				0.0F, 0.0F, backgroundWidth, backgroundHeight,
				TEXTURE_SIZE, TEXTURE_SIZE);
		drawPlayerPreview(context);
	}

	private EquipmentTreeNode.ArmorDisplay armorDisplay() {
		return new EquipmentTreeNode.ArmorDisplay(
				handler.armorDisplayStack(3),
				handler.armorDisplayStack(0),
				handler.armorDisplayStack(1),
				handler.armorDisplayStack(2),
				handler.armorDisplayStack(4));
	}

	private void drawNode(DrawContext context, EquipmentTreeNode node,
			int drawX, int drawY, boolean hovered,
			EquipmentTreeNode.ArmorDisplay armorDisplay) {
		int nodeX = drawX + node.cellX();
		int nodeY = drawY + node.cellY();
		EquipmentTreeNode.InstallationState state =
				client == null || client.player == null
						? EquipmentTreeNode.InstallationState.MISSING_RECEIVER
						: node.installationState(
								client.player, armorDisplay);
		boolean active = state == EquipmentTreeNode.InstallationState.ACTIVE;
		boolean ready = state == EquipmentTreeNode.InstallationState.READY;
		if (active) {
			if (node != EquipmentTreeNode.WARDEN_CORE) {
				drawNormalNodeIcon(context, node, nodeX, nodeY);
			}
		} else if (ready && hovered) {
			drawInstallableNodeIcon(context, node, nodeX, nodeY);
		} else {
			drawLockIcon(context, nodeX, nodeY);
		}
		if (!active && !ready) {
			context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
					nodeY + NODE_SIZE, 0x66000000);
		}
		if (node != EquipmentTreeNode.WARDEN_CORE) {
			drawInventoryCount(context, node, nodeX, nodeY);
		}
		if (hovered) {
			context.drawBorder(nodeX - 1, nodeY - 1,
					NODE_SIZE + 2, NODE_SIZE + 2, 0xFFFFFFFF);
		}
	}

	private static void drawLockIcon(DrawContext context,
			int nodeX, int nodeY) {
		context.fill(nodeX + 1, nodeY + 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xFF000000);
		context.drawTexture(TREE_TEXTURE,
				nodeX + 4, nodeY + 2,
				LOCK_U, LOCK_V, LOCK_WIDTH, LOCK_HEIGHT,
				TEXTURE_SIZE, TEXTURE_SIZE);
	}

	private void drawInventoryCount(DrawContext context,
			EquipmentTreeNode node, int nodeX, int nodeY) {
		if (client == null || client.player == null) {
			return;
		}
		int count = node.inventoryCount(client.player);
		if (count <= 0) {
			return;
		}
		String label = count > 99 ? "99+" : Integer.toString(count);
		int textX = nodeX + NODE_SIZE - textRenderer.getWidth(label);
		int textY = nodeY + 7;
		context.fill(textX - 1, textY - 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xB0000000);
		context.drawText(textRenderer, label, textX, textY,
				0xFFFFFFFF, true);
	}

	private void drawNormalNodeIcon(DrawContext context,
			EquipmentTreeNode node, int nodeX, int nodeY) {
		ItemStack stack = node.iconStack();
		if (stack.isEmpty()) {
			return;
		}
		context.fill(nodeX + 1, nodeY + 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xFF000000);
		context.drawItem(stack, nodeX, nodeY);
	}

	private void drawInstallableNodeIcon(DrawContext context,
			EquipmentTreeNode node, int nodeX, int nodeY) {
		ItemStack stack = node.iconStack();
		if (stack.isEmpty()) {
			return;
		}
		context.fill(nodeX + 1, nodeY + 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xFF000000);
		context.setShaderColor(
				172.0F / 255.0F, 255.0F / 255.0F,
				26.0F / 255.0F, 1.0F);
		try {
			context.drawItem(stack, nodeX, nodeY);
		} finally {
			context.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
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
		updateUnequipButton();
		super.render(context, mouseX, mouseY, delta);
		EquipmentTreeNode hovered = nodeAt(mouseX, mouseY);
		if (hovered != null) {
			List<Text> tooltip = new ArrayList<>();
			tooltip.add(hovered.iconStack().getName());
			tooltip.add(Text.translatable(
					"equipment_tree.mechaniciancombat.role."
							+ hovered.skillRole().name()
									.toLowerCase(java.util.Locale.ROOT)));
			if (client != null && client.player != null) {
				EquipmentTreeNode.InstallationState state =
						hovered.installationState(
								client.player, armorDisplay());
				tooltip.add(installationStateText(hovered, state));
				int count = hovered.inventoryCount(client.player);
				if (count > 0) {
					tooltip.add(Text.translatable(
							"equipment_tree.mechaniciancombat.inventory_count",
							count));
				}
			}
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

	private static Text installationStateText(EquipmentTreeNode node,
			EquipmentTreeNode.InstallationState state) {
		return switch (state) {
			case ACTIVE -> Text.translatable(
					"equipment_tree.mechaniciancombat.selected");
			case READY -> Text.translatable(
					"equipment_tree.mechaniciancombat.ready");
			case MISSING_PARENT -> Text.translatable(
					"equipment_tree.mechaniciancombat.missing_parent",
					node.parent() == null ? Text.empty()
							: node.parent().iconStack().getName());
			case MISSING_RECEIVER -> Text.translatable(
					node.receiverRequirementKey());
			case MISSING_ITEM -> Text.translatable(
					"equipment_tree.mechaniciancombat.missing_item",
					node.iconStack().getName());
		};
	}

	@Override
	protected void drawForeground(DrawContext context,
			int mouseX, int mouseY) {
	}

	private void updateUnequipButton() {
		if (unequipButton == null || client == null || client.player == null) {
			return;
		}
		boolean canUnequip = com.tk.gun.item.MechanicianUndersuitItem
				.isWearingOuterSet(client.player);
		unequipButton.visible = canUnequip;
		unequipButton.active = canUnequip;
	}

	private EquipmentTreeNode nodeAt(double mouseX, double mouseY) {
		if (!insideTreeViewport(mouseX, mouseY)) {
			return null;
		}
		int localX = (int) Math.floor(mouseX) - x + horizontalScroll;
		int localY = (int) Math.floor(mouseY) - y;
		for (EquipmentTreeNode node : EquipmentTreeNode.values()) {
			if (node.category() == EquipmentTreeNode.Category.WARDEN
					&& localX >= node.cellX()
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
