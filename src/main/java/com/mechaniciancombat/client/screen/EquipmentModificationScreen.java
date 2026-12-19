package com.mechaniciancombat.client.screen;

import com.mechaniciancombat.client.ArmorDressingClientState;
import com.mechaniciancombat.client.BackpackPlatformClientState;
import com.mechaniciancombat.client.CombatBackpackGeoRenderer;
import com.mechaniciancombat.client.ModGuiFadeOverlay;
import com.mechaniciancombat.client.PlayerLocomotionAnimation;
import com.mechaniciancombat.item.BackpackPlatform;
import com.mechaniciancombat.item.SuitProfession;
import com.mechaniciancombat.net.EquipmentTreeActionPayload;
import com.mechaniciancombat.screen.EquipmentModificationScreenHandler;
import com.mechaniciancombat.screen.EquipmentTreeNode;
import com.mechaniciancombat.client.ClientNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Unified draggable armor/backpack skill tree with a fixed player preview. */
public final class EquipmentModificationScreen
		extends AbstractContainerScreen<EquipmentModificationScreenHandler> {
	private static final ResourceLocation FRAME_TEXTURE = new ResourceLocation(
			"tkgun",
			"textures/gui/container/equipment_modification_frame.png");
	private static final ResourceLocation TREE_TEXTURE = new ResourceLocation(
			"tkgun",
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
	private static final int TREE_RIGHT_PADDING = 12;
	private static final double DRAG_THRESHOLD_PX = 3.0D;
	private static final int LOCK_U = 116;
	private static final int LOCK_V = 18;
	private static final int LOCK_WIDTH = 8;
	private static final int LOCK_HEIGHT = 12;
	private static final int BACKPACK_TOGGLE_BUTTON_X = 97;
	private static final int BACKPACK_TOGGLE_BUTTON_Y = 79;
	private static final int BACKPACK_TOGGLE_BUTTON_WIDTH = 18;
	private static final int BACKPACK_TOGGLE_BUTTON_HEIGHT = 18;
	private static final int UNEQUIP_BUTTON_X = 115;
	private static final int UNEQUIP_BUTTON_Y = 79;
	private static final int UNEQUIP_BUTTON_WIDTH = 36;
	private static final int UNEQUIP_BUTTON_HEIGHT = 18;

	private EquipmentTreeNode pressedNode;
	private int horizontalScroll;
	private boolean draggingTree;
	private double dragStartX;
	private int dragStartScroll;
	private boolean draggedPastThreshold;
	private ResourceLocation lastProfessionId;
	private Button backpackToggleButton;
	private Button unequipButton;
	private int lastBackpackTooltipState = -1;

	public EquipmentModificationScreen(
			EquipmentModificationScreenHandler menu,
			Inventory inventory, Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 198;
	}

	@Override
	protected void init() {
		super.init();
		if (minecraft != null && minecraft.player != null) {
			PlayerLocomotionAnimation.beginFixedIdlePreview(
					minecraft.player.getId());
		}
		lastBackpackTooltipState = -1;
		backpackToggleButton = addRenderableWidget(new Button(
				leftPos + BACKPACK_TOGGLE_BUTTON_X, topPos + BACKPACK_TOGGLE_BUTTON_Y,
				BACKPACK_TOGGLE_BUTTON_WIDTH, BACKPACK_TOGGLE_BUTTON_HEIGHT,
				Component.empty(), button -> {
					if (minecraft == null || minecraft.player == null) {
						return;
					}
					boolean currentlyVisible = isBackpackDisplayVisible();
					BackpackPlatformClientState.requestVisibility(
							menu.pos(), !currentlyVisible);
				},
				button -> Component.empty()) {
			@Override
			protected void renderWidget(GuiGraphics context, int mouseX,
					int mouseY, float delta) {
				int capLeft = getX() + 3;
				int capTop = getY() + 4;
				int capRight = getX() + 15;
				int capBottom = getY() + 15;
				if (!active) {
					context.fill(capLeft, capTop, capRight, capBottom,
							0x80000000);
				} else if (!isBackpackDisplayVisible()) {
					context.fill(capLeft, capTop, capRight, capBottom,
							isHovered() ? 0x48000000 : 0x70000000);
					if (isHovered()) {
						context.renderOutline(capLeft, capTop,
								capRight - capLeft, capBottom - capTop,
								0xAAFFF2B0);
					}
				} else if (isHovered()) {
					context.fill(capLeft, capTop, capRight, capBottom,
							0x33FFFFFF);
					context.renderOutline(capLeft, capTop,
							capRight - capLeft, capBottom - capTop,
							0xCCFFF2B0);
				}
			}
		});
		unequipButton = addRenderableWidget(new Button(
				leftPos + UNEQUIP_BUTTON_X, topPos + UNEQUIP_BUTTON_Y,
				UNEQUIP_BUTTON_WIDTH, UNEQUIP_BUTTON_HEIGHT,
				Component.empty(), button -> ClientNetwork.send(
						new com.mechaniciancombat.net.ArmorDressingUnequipPayload(
								menu.pos())),
				button -> Component.empty()) {
			@Override
			protected void renderWidget(GuiGraphics context, int mouseX,
					int mouseY, float delta) {
				int capLeft = getX() + 4;
				int capTop = getY() + 4;
				int capRight = getX() + 32;
				int capBottom = getY() + 15;
				if (!active) {
					context.fill(capLeft, capTop, capRight, capBottom,
							0x80000000);
				} else if (isHovered()) {
					context.fill(capLeft, capTop, capRight, capBottom,
							0x33FFFFFF);
					context.renderOutline(capLeft, capTop,
							capRight - capLeft, capBottom - capTop,
							0xCCFFF2B0);
				}
			}
		});
		unequipButton.setTooltip(Tooltip.create(Component.translatable(
				"screen.mechaniciancombat.armor_dressing.unequip")));
		updateActionButtons();
	}

	@Override
	public void removed() {
		if (minecraft != null && minecraft.player != null) {
			PlayerLocomotionAnimation.endFixedIdlePreview(
					minecraft.player.getId());
		}
		super.removed();
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (minecraft != null && minecraft.player != null
				&& com.mechaniciancombat.client.TkGunClient.matchesInventoryKey(
						minecraft, keyCode, scanCode)) {
			com.mechaniciancombat.client.TkGunClient.suppressMountedStationUiKey(0);
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && insideTreeViewport(mouseX, mouseY)) {
			pressedNode = nodeAt(mouseX, mouseY);
			draggingTree = true;
			dragStartX = mouseX;
			dragStartScroll = horizontalScroll;
			draggedPastThreshold = false;
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button,
			double deltaX, double deltaY) {
		if (draggingTree && button == 0) {
			double dx = mouseX - dragStartX;
			if (!draggedPastThreshold && Math.abs(dx) >= DRAG_THRESHOLD_PX) {
				draggedPastThreshold = true;
				pressedNode = null;
			}
			int maxPanX = maxTreePanX(armorDisplay().profession());
			if (draggedPastThreshold && maxPanX > 0) {
				horizontalScroll = clamp(
						dragStartScroll - (int) Math.round(dx),
						0, maxPanX);
			}
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
			double verticalAmount) {
		if (insideTreeViewport(mouseX, mouseY)) {
			double amount = verticalAmount;
			int maxPanX = maxTreePanX(armorDisplay().profession());
			if (amount != 0.0D && maxPanX > 0) {
				horizontalScroll = clamp(horizontalScroll
								- (int) Math.round(amount * TREE_PAN_STEP),
						0, maxPanX);
				return true;
			}
		}
		return super.mouseScrolled(mouseX, mouseY, verticalAmount);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (draggingTree && button == 0) {
			EquipmentTreeNode node = pressedNode;
			boolean wasDrag = draggedPastThreshold;
			pressedNode = null;
			draggingTree = false;
			draggedPastThreshold = false;
			if (!wasDrag && node != null && nodeAt(mouseX, mouseY) == node) {
				playNodeClickSound(node);
				ClientNetwork.send(new EquipmentTreeActionPayload(
						menu.pos(), node.id()));
			}
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	private void playNodeClickSound(EquipmentTreeNode node) {
		if (minecraft == null || minecraft.getSoundManager() == null) {
			return;
		}
		float pitch = 0.7F;
		if (minecraft.player != null && !node.isCoreNode()
				&& !node.isReservedNode()) {
			EquipmentTreeNode.ArmorDisplay display = armorDisplay();
			EquipmentTreeNode.InstallationState state =
					node.installationState(minecraft.player, display);
			if (state == EquipmentTreeNode.InstallationState.READY
					|| (state == EquipmentTreeNode.InstallationState.ACTIVE
							&& node.unlockRequirement()
									.canClear(minecraft.player, node, display)
									.allowed())) {
				pitch = 1.1F;
			}
		}
		minecraft.getSoundManager().play(SimpleSoundInstance.forUI(
				SoundEvents.WOODEN_BUTTON_CLICK_ON, pitch));
	}

	private SuitProfession syncProfessionViewport(
			EquipmentTreeNode.ArmorDisplay armorDisplay) {
		SuitProfession profession = armorDisplay.profession();
		if (lastProfessionId != null
				&& !lastProfessionId.equals(profession.id())) {
			horizontalScroll = 0;
			pressedNode = null;
			draggingTree = false;
			draggedPastThreshold = false;
			BackpackPlatform.clearRenderCache();
			if (minecraft != null && minecraft.player != null) {
				CombatBackpackGeoRenderer.evictPlayer(minecraft.player.getId());
			}
		}
		lastProfessionId = profession.id();
		horizontalScroll = clamp(horizontalScroll, 0, maxTreePanX(profession));
		return profession;
	}

	@Override
	protected void renderBg(GuiGraphics context, float delta,
			int mouseX, int mouseY) {
		EquipmentTreeNode.ArmorDisplay armorDisplay = armorDisplay();
		SuitProfession profession = syncProfessionViewport(armorDisplay);
		EquipmentTreeNode hovered = nodeAt(mouseX, mouseY);
		context.enableScissor(
				leftPos + VIEW_X, topPos + VIEW_Y,
				leftPos + VIEW_X + VIEW_WIDTH,
				topPos + VIEW_Y + VIEW_HEIGHT);
		try {
			int drawX = leftPos - horizontalScroll;
			int drawY = topPos;
			context.blit(profession.treeTexture(), drawX, drawY,
					0.0F, 0.0F, TEXTURE_SIZE, TEXTURE_SIZE,
					TEXTURE_SIZE, TEXTURE_SIZE);
			for (EquipmentTreeNode node : EquipmentTreeNode.nodesFor(profession)) {
				drawNode(context, node, drawX, drawY,
						node == hovered, armorDisplay);
			}
			drawTreeScrollbar(context, profession);
		} finally {
			context.disableScissor();
		}

		context.blit(FRAME_TEXTURE, leftPos, topPos,
				0.0F, 0.0F, imageWidth, imageHeight,
				TEXTURE_SIZE, TEXTURE_SIZE);
		drawPlayerPreview(context);
	}

	private EquipmentTreeNode.ArmorDisplay armorDisplay() {
		return new EquipmentTreeNode.ArmorDisplay(
				menu.armorDisplayStack(
						EquipmentModificationScreenHandler.UNDERSUIT_SLOT_INDEX),
				menu.armorDisplayStack(0),
				menu.armorDisplayStack(1),
				menu.armorDisplayStack(2),
				menu.armorDisplayStack(4));
	}

	private void drawNode(GuiGraphics context, EquipmentTreeNode node,
			int drawX, int drawY, boolean hovered,
			EquipmentTreeNode.ArmorDisplay armorDisplay) {
		int nodeX = drawX + node.cellX();
		int nodeY = drawY + node.cellY();
		EquipmentTreeNode.InstallationState state =
				minecraft == null || minecraft.player == null
						? EquipmentTreeNode.InstallationState.MISSING_RECEIVER
						: node.installationState(
								minecraft.player, armorDisplay);
		boolean active = state == EquipmentTreeNode.InstallationState.ACTIVE;
		boolean ready = state == EquipmentTreeNode.InstallationState.READY;
		boolean missingItem =
				state == EquipmentTreeNode.InstallationState.MISSING_ITEM;
		if (node.usesBakedTreeIcon()) {
			if (node.isReservedNode()) {
				context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
						nodeY + NODE_SIZE, 0x55000000);
			} else if (active) {
				// Full brightness shows the authored baked icon directly.
			} else if (ready) {
				context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
						nodeY + NODE_SIZE, hovered ? 0x22000000 : 0x55000000);
			} else {
				context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
						nodeY + NODE_SIZE, 0x99000000);
			}
		} else if (active) {
			if (!node.isCoreNode()) {
				drawTintedNodeIcon(context, node, nodeX, nodeY, 1.0F);
			}
		} else if (ready) {
			drawTintedNodeIcon(context, node, nodeX, nodeY,
					hovered ? 1.0F : 0.85F);
		} else if (missingItem && node.usesInventoryItem()) {
			drawTintedNodeIcon(context, node, nodeX, nodeY, 0.45F);
			context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
					nodeY + NODE_SIZE, 0x55000000);
		} else {
			drawLockIcon(context, nodeX, nodeY);
			context.fill(nodeX, nodeY, nodeX + NODE_SIZE,
					nodeY + NODE_SIZE, 0x66000000);
		}
		if (node.usesInventoryItem()) {
			drawInventoryCount(context, node, nodeX, nodeY);
		}
		if (hovered) {
			context.renderOutline(nodeX - 1, nodeY - 1,
					NODE_SIZE + 2, NODE_SIZE + 2, 0xFFFFFFFF);
		}
	}

	private void drawTreeScrollbar(GuiGraphics context,
			SuitProfession profession) {
		int maxPanX = maxTreePanX(profession);
		if (maxPanX <= 0) {
			return;
		}
		int trackLeft = leftPos + VIEW_X + 2;
		int trackRight = leftPos + VIEW_X + VIEW_WIDTH - 2;
		int trackWidth = trackRight - trackLeft;
		int trackY = topPos + VIEW_Y + VIEW_HEIGHT - 3;
		context.fill(trackLeft, trackY, trackRight, trackY + 2, 0x66000000);
		int contentWidth = VIEW_WIDTH + maxPanX;
		int thumbWidth = Math.max(12,
				Math.round((float) VIEW_WIDTH / contentWidth * trackWidth));
		int thumbTravel = Math.max(1, trackWidth - thumbWidth);
		int thumbX = trackLeft + Math.round(
				(float) horizontalScroll / maxPanX * thumbTravel);
		context.fill(thumbX, trackY, thumbX + thumbWidth, trackY + 2,
				0xB8DCE4EE);
	}

	private static void drawLockIcon(GuiGraphics context,
			int nodeX, int nodeY) {
		context.fill(nodeX + 1, nodeY + 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xFF000000);
		context.blit(TREE_TEXTURE,
				nodeX + 4, nodeY + 2,
				LOCK_U, LOCK_V, LOCK_WIDTH, LOCK_HEIGHT,
				TEXTURE_SIZE, TEXTURE_SIZE);
	}

	private void drawInventoryCount(GuiGraphics context,
			EquipmentTreeNode node, int nodeX, int nodeY) {
		if (minecraft == null || minecraft.player == null) {
			return;
		}
		int count = node.inventoryCount(minecraft.player);
		if (count <= 0) {
			return;
		}
		String label = count > 99 ? "99+" : Integer.toString(count);
		int textX = nodeX + NODE_SIZE - font.width(label);
		int textY = nodeY + 7;
		context.fill(textX - 1, textY - 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xB0000000);
		context.drawString(font, label, textX, textY,
				0xFFFFFFFF, true);
	}

	private void drawTintedNodeIcon(GuiGraphics context,
			EquipmentTreeNode node, int nodeX, int nodeY, float brightness) {
		ItemStack stack = node.iconStack();
		if (stack.isEmpty()) {
			return;
		}
		context.fill(nodeX + 1, nodeY + 1,
				nodeX + NODE_SIZE - 1, nodeY + NODE_SIZE - 1,
				0xFF000000);
		if (brightness < 0.999F) {
			context.setColor(brightness, brightness, brightness, 1.0F);
		}
		try {
			context.renderItem(stack, nodeX, nodeY);
		} finally {
			if (brightness < 0.999F) {
				context.setColor(1.0F, 1.0F, 1.0F, 1.0F);
			}
		}
	}

	private void drawPlayerPreview(GuiGraphics context) {
		if (minecraft == null || minecraft.player == null) {
			return;
		}
		var player = minecraft.player;
		int previous = ArmorDressingClientState.beginPlayerPreview(
				player.getId());
		context.enableScissor(
				leftPos + PLAYER_X + 1, topPos + PLAYER_Y + 1,
				leftPos + PLAYER_X + PLAYER_WIDTH - 1,
				topPos + PLAYER_Y + PLAYER_HEIGHT - 1);
		float oldBodyYaw = player.yBodyRot;
		float oldYaw = player.getYRot();
		float oldPitch = player.getXRot();
		float oldPreviousHeadYaw = player.yHeadRotO;
		float oldHeadYaw = player.yHeadRot;
		try {
			player.yBodyRot = 180.0F;
			player.setYRot(180.0F);
			player.setXRot(0.0F);
			player.yHeadRotO = 180.0F;
			player.yHeadRot = 180.0F;
			float spin = (Util.getMillis() % 12000L)
					/ 12000.0F * 360.0F;
			float scale = ArmorPreviewConfig.scale() / 1.0F;
			Vector3f translation = new Vector3f(
					0.0F,
					player.getBbHeight() / 2.0F + 0.0625F * scale,
					0.0F);
			Quaternionf rotation = new Quaternionf()
					.rotateZ((float) Math.PI)
					.rotateY((float) Math.toRadians(spin));
			Quaternionf camera = new Quaternionf()
					.rotateX((float) Math.toRadians(8.0F));
			com.mechaniciancombat.client.GuiCompat.drawEntity(
					context,
					leftPos + PLAYER_X + PLAYER_WIDTH / 2.0F
							+ ArmorPreviewConfig.x(),
					topPos + PLAYER_Y + PLAYER_HEIGHT / 2.0F
							+ ArmorPreviewConfig.y(),
					scale,
					translation,
					rotation,
					camera,
					player);
		} finally {
			player.yBodyRot = oldBodyYaw;
			player.setYRot(oldYaw);
			player.setXRot(oldPitch);
			player.yHeadRotO = oldPreviousHeadYaw;
			player.yHeadRot = oldHeadYaw;
			ArmorDressingClientState.endPlayerPreview(previous);
			context.disableScissor();
		}
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY,
			float delta) {
		updateActionButtons();
		syncProfessionViewport(armorDisplay());
		super.render(context, mouseX, mouseY, delta);
		EquipmentTreeNode hovered = nodeAt(mouseX, mouseY);
		if (hovered != null) {
			EquipmentTreeNode.ArmorDisplay armorDisplay = armorDisplay();
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(hovered.displayName());
			ChatFormatting roleColor =
					hovered.skillRole() == EquipmentTreeNode.SkillRole.RESERVED
							? ChatFormatting.DARK_GRAY : ChatFormatting.AQUA;
			tooltip.add(Component.translatable(
					"equipment_tree.mechaniciancombat.role."
							+ hovered.skillRole().name()
									.toLowerCase(java.util.Locale.ROOT))
					.withStyle(roleColor));
			tooltip.add(Component.translatable(hovered.descriptionKey())
					.withStyle(ChatFormatting.GRAY));
			if (minecraft != null && minecraft.player != null) {
				EquipmentTreeNode.InstallationState state =
						hovered.installationState(
								minecraft.player, armorDisplay);
				tooltip.add(installationStateText(
						minecraft.player, hovered, armorDisplay, state));
				if (hovered.usesInventoryItem()) {
					int count = hovered.inventoryCount(minecraft.player);
					if (count > 0) {
						tooltip.add(Component.translatable(
								"equipment_tree.mechaniciancombat.inventory_count",
								count).withStyle(ChatFormatting.GRAY));
					}
				}
				if (state == EquipmentTreeNode.InstallationState.ACTIVE) {
					List<EquipmentTreeNode> activeChildren =
							hovered.activeDescendants(minecraft.player, armorDisplay);
					if (!activeChildren.isEmpty()) {
						MutableComponent joined = Component.empty();
						for (int i = 0; i < activeChildren.size(); i++) {
							if (i > 0) {
								joined.append(Component.literal(" / "));
							}
							joined.append(activeChildren.get(i).displayName());
						}
						tooltip.add(Component.translatable(
								hovered.usesSkillUnlockPolicy()
										? "equipment_tree.mechaniciancombat.cascade_clear"
										: "equipment_tree.mechaniciancombat.cascade_uninstall",
								joined).withStyle(ChatFormatting.GOLD));
					}
				}
			}
			if (hovered == EquipmentTreeNode.HERALD_FORTRESS) {
				String boundCode = com.mechaniciancombat.item.BackpackUpgradeData
						.fortressCapsuleCode(armorDisplay.backpack());
				if (!boundCode.isEmpty()) {
					tooltip.add(Component.translatable(
							"tooltip.mechaniciancombat.fortress_capsule.bound",
							boundCode).withStyle(ChatFormatting.AQUA));
				} else {
					tooltip.add(Component.translatable(
							"equipment_tree.mechaniciancombat.herald_fortress_bind_hint")
							.withStyle(ChatFormatting.YELLOW));
				}
			}
			EquipmentTreeNode parent = hovered.parent();
			if (parent != null) {
				tooltip.add(Component.translatable(
						"equipment_tree.mechaniciancombat.parent",
						parent.displayName()).withStyle(ChatFormatting.DARK_GRAY));
			}
			if (hovered.isCoreNode()) {
				tooltip.add(Component.translatable(
						"equipment_tree.mechaniciancombat.core_hint")
						.withStyle(ChatFormatting.DARK_GRAY));
			} else if (minecraft != null && minecraft.player != null) {
				tooltip.addAll(hovered.unlockRequirement()
						.tooltipLines(minecraft.player, hovered, armorDisplay));
			}
			context.renderComponentTooltip(font, tooltip, mouseX, mouseY);
		} else {
			renderTooltip(context, mouseX, mouseY);
		}
		ModGuiFadeOverlay.render(this, context);
	}

	private static Component installationStateText(
			net.minecraft.world.entity.player.Player player,
			EquipmentTreeNode node,
			EquipmentTreeNode.ArmorDisplay armorDisplay,
			EquipmentTreeNode.InstallationState state) {
		return switch (state) {
			case ACTIVE -> Component.translatable(
					node.usesSkillUnlockPolicy()
							? "equipment_tree.mechaniciancombat.unlocked"
							: "equipment_tree.mechaniciancombat.selected")
					.withStyle(ChatFormatting.GREEN);
			case READY -> Component.translatable(
					node.usesSkillUnlockPolicy()
							? "equipment_tree.mechaniciancombat.ready_unlock"
							: "equipment_tree.mechaniciancombat.ready")
					.withStyle(ChatFormatting.YELLOW);
			case MISSING_PARENT -> Component.translatable(
					node.usesSkillUnlockPolicy()
							? "equipment_tree.mechaniciancombat.missing_parent_skill"
							: "equipment_tree.mechaniciancombat.missing_parent",
					node.parent() == null ? Component.empty()
							: node.parent().displayName())
					.withStyle(ChatFormatting.RED);
			case MISSING_RECEIVER -> Component.translatable(
					node.receiverRequirementKey())
					.withStyle(ChatFormatting.RED);
			case MISSING_ITEM -> {
				Component reason = node.unlockRequirement()
						.canUnlock(player, node, armorDisplay).reason();
				yield !reason.getString().isEmpty()
						? reason
						: Component.translatable(
								"equipment_tree.mechaniciancombat.missing_item",
								node.displayName()).withStyle(ChatFormatting.GOLD);
			}
		};
	}

	@Override
	protected void renderLabels(GuiGraphics context,
			int mouseX, int mouseY) {
	}

	private boolean isBackpackDisplayVisible() {
		if (minecraft == null || minecraft.player == null) {
			return false;
		}
		return BackpackPlatformClientState.isVisible(minecraft.player);
	}

	private void updateActionButtons() {
		if (minecraft == null || minecraft.player == null) {
			return;
		}
		if (backpackToggleButton != null) {
			boolean canToggle = BackpackPlatformClientState.isUnlocked(
					minecraft.player.getId())
					|| BackpackPlatform.isUnlocked(minecraft.player);
			backpackToggleButton.visible = true;
			backpackToggleButton.active = canToggle;
			int tooltipState = !canToggle ? 0
					: (isBackpackDisplayVisible() ? 1 : 2);
			if (tooltipState != lastBackpackTooltipState) {
				lastBackpackTooltipState = tooltipState;
				String key = switch (tooltipState) {
					case 1 -> "screen.mechaniciancombat.equipment_tree.backpack_toggle.shown";
					case 2 -> "screen.mechaniciancombat.equipment_tree.backpack_toggle.hidden";
					default -> "screen.mechaniciancombat.equipment_tree.backpack_toggle.unavailable";
				};
				backpackToggleButton.setTooltip(Tooltip.create(
						Component.translatable(key)));
			}
		}
		if (unequipButton != null) {
			boolean canUnequip = com.mechaniciancombat.item.MechanicianUndersuitItem
					.isWearingOuterSet(minecraft.player);
			unequipButton.visible = true;
			unequipButton.active = canUnequip;
		}
	}

	private EquipmentTreeNode nodeAt(double mouseX, double mouseY) {
		if (!insideTreeViewport(mouseX, mouseY)) {
			return null;
		}
		SuitProfession profession = armorDisplay().profession();
		int localX = (int) Math.floor(mouseX) - leftPos + horizontalScroll;
		int localY = (int) Math.floor(mouseY) - topPos;
		for (EquipmentTreeNode node : EquipmentTreeNode.nodesFor(profession)) {
			if (localX >= node.cellX()
					&& localX < node.cellX() + NODE_SIZE
					&& localY >= node.cellY()
					&& localY < node.cellY() + NODE_SIZE) {
				return node;
			}
		}
		return null;
	}

	private static int maxTreePanX(SuitProfession profession) {
		int maxRight = 0;
		for (EquipmentTreeNode node : EquipmentTreeNode.nodesFor(profession)) {
			maxRight = Math.max(maxRight, node.cellX() + NODE_SIZE);
		}
		int needed = maxRight + TREE_RIGHT_PADDING - (VIEW_X + VIEW_WIDTH);
		return clamp(needed, 0, Math.max(0, TEXTURE_SIZE - (VIEW_X + VIEW_WIDTH)));
	}

	private boolean insideTreeViewport(double mouseX, double mouseY) {
		return mouseX >= leftPos + VIEW_X && mouseX < leftPos + VIEW_X + VIEW_WIDTH
				&& mouseY >= topPos + VIEW_Y
				&& mouseY < topPos + VIEW_Y + VIEW_HEIGHT;
	}

	private static int clamp(int value, int minimum, int maximum) {
		return Math.max(minimum, Math.min(maximum, value));
	}

	public static void registerClientScreen() {
		try {
			Class<?> providerType = Arrays.stream(
							MenuScreens.class.getDeclaredClasses())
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
									(Inventory) args[1],
									(Component) args[2]);
						}
						return null;
					});
			Method register = Arrays.stream(
							MenuScreens.class.getDeclaredMethods())
					.filter(method -> method.getParameterCount() == 2)
					.filter(method -> method.getParameterTypes()[0]
							.isAssignableFrom(
									net.minecraft.world.inventory.MenuType.class))
					.filter(method -> method.getParameterTypes()[1]
							== providerType)
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"HandledScreens.register not found"));
			register.setAccessible(true);
			register.invoke(null, EquipmentModificationScreenHandler.TYPE,
					provider);
		} catch (Throwable error) {
			com.mechaniciancombat.TkGun.LOGGER.error(
					"[mechaniciancombat] Unable to register equipment modification screen",
					error);
		}
	}
}
