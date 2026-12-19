package com.mechaniciancombat.client.screen;

import com.mechaniciancombat.screen.ArmorModificationTableScreenHandler;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button;
import com.mechaniciancombat.client.ClientNetwork;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;

/** Authored armor-maintenance interface with a fixed player preview. */
public final class ArmorModificationTableScreen
		extends AbstractContainerScreen<ArmorModificationTableScreenHandler> {
	private static final ResourceLocation TEXTURE =
			new ResourceLocation("tkgun", "textures/gui/container/armor_modification_table.png");
	private static final int TEXTURE_WIDTH = 256;
	private static final int TEXTURE_HEIGHT = 256;
	private static final int PREVIEW_X = 81;
	private static final int PREVIEW_Y = 6;
	private static final int PREVIEW_WIDTH = 49;
	private static final int PREVIEW_HEIGHT = 70;
	private static final int ACTION_BUTTON_X = 192;
	private static final int ACTION_BUTTON_Y = 48;
	private static final int ACTION_BUTTON_SIZE = 17;
	private static final int ACTION_BUTTON_NORMAL_U = 224;
	private static final int ACTION_BUTTON_HOVER_U = 192;
	private static final int ACTION_BUTTON_V = 48;
	private Button unequipButton;

	public ArmorModificationTableScreen(
			ArmorModificationTableScreenHandler menu,
			Inventory inventory,
			Component title) {
		super(menu, inventory, title);
		imageWidth = 176;
		imageHeight = 166;
	}

	@Override
	protected void init() {
		super.init();
		if (minecraft != null && minecraft.player != null) {
			com.mechaniciancombat.client.PlayerLocomotionAnimation
					.beginFixedIdlePreview(minecraft.player.getId());
		}
		unequipButton = addRenderableWidget(new Button(
				leftPos + ACTION_BUTTON_X, topPos + ACTION_BUTTON_Y,
				ACTION_BUTTON_SIZE, ACTION_BUTTON_SIZE,
				Component.empty(), button -> ClientNetwork.send(
						new com.mechaniciancombat.net.ArmorDressingUnequipPayload(
								menu.pos())),
				button -> Component.empty()) {
			@Override
			protected void renderWidget(GuiGraphics context, int mouseX,
					int mouseY, float delta) {
				int u = isHovered() ? ACTION_BUTTON_HOVER_U
						: ACTION_BUTTON_NORMAL_U;
				context.blit(TEXTURE, getX(), getY(), u,
						ACTION_BUTTON_V, ACTION_BUTTON_SIZE,
						ACTION_BUTTON_SIZE, TEXTURE_WIDTH,
						TEXTURE_HEIGHT);
			}
		});
		unequipButton.setTooltip(Tooltip.create(Component.translatable(
				"screen.mechaniciancombat.armor_dressing.unequip")));
		updateUnequipButton();
	}

	@Override
	public void removed() {
		if (minecraft != null && minecraft.player != null) {
			com.mechaniciancombat.client.PlayerLocomotionAnimation
					.endFixedIdlePreview(minecraft.player.getId());
		}
		super.removed();
	}

	private void updateUnequipButton() {
		if (unequipButton == null || minecraft == null || minecraft.player == null) {
			return;
		}
		boolean canUnequip = com.mechaniciancombat.item.MechanicianUndersuitItem
				.isWearingOuterSet(minecraft.player);
		unequipButton.visible = canUnequip;
		unequipButton.active = canUnequip;
	}

	@Override
	public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
		updateUnequipButton();
		super.render(context, mouseX, mouseY, delta);
		renderTooltip(context, mouseX, mouseY);
		com.mechaniciancombat.client.ModGuiFadeOverlay.render(this, context);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (minecraft != null && minecraft.player != null
				&& com.mechaniciancombat.client.ArmorDressingClientState
						.mounted(minecraft.player.getId())) {
			if (com.mechaniciancombat.client.TkGunClient.matchesInventoryKey(
					minecraft, keyCode, scanCode)) {
				com.mechaniciancombat.client.TkGunClient
						.suppressMountedStationUiKey(0);
				onClose();
				return true;
			}
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
		context.blit(
				TEXTURE,
				leftPos, topPos,
				0.0F, 0.0F,
				imageWidth, imageHeight,
				TEXTURE_WIDTH, TEXTURE_HEIGHT);
		if (minecraft == null || minecraft.player == null) {
			return;
		}
		drawRotatingPlayer(context);
	}

	private void drawRotatingPlayer(GuiGraphics context) {
		var player = minecraft.player;
		if (player == null) {
			return;
		}
		int previousPreviewPlayer = com.mechaniciancombat.client.ArmorDressingClientState
				.beginPlayerPreview(player.getId());
		context.enableScissor(
				leftPos + PREVIEW_X,
				topPos + PREVIEW_Y,
				leftPos + PREVIEW_X + PREVIEW_WIDTH,
				topPos + PREVIEW_Y + PREVIEW_HEIGHT);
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
			float scale = ArmorPreviewConfig.scale();
			Vector3f translation = new Vector3f(
					0.0F,
					player.getBbHeight() / 2.0F + 0.0625F * scale,
					0.0F);
			Quaternionf rotation = new Quaternionf()
					.rotateZ((float) Math.PI)
					.rotateY((float) Math.toRadians(spin));
			Quaternionf camera = new Quaternionf()
					.rotateX((float) Math.toRadians(8.0F));
			InventoryScreen.renderEntityInInventory(
					context,
					(int) Math.round(leftPos + PREVIEW_X + PREVIEW_WIDTH / 2.0F
							+ ArmorPreviewConfig.x()),
					(int) Math.round(topPos + PREVIEW_Y + PREVIEW_HEIGHT / 2.0F
							+ ArmorPreviewConfig.y()),
					Math.max(1, Math.round(scale)),
					rotation,
					camera,
					player);
		} finally {
			player.yBodyRot = oldBodyYaw;
			player.setYRot(oldYaw);
			player.setXRot(oldPitch);
			player.yHeadRotO = oldPreviousHeadYaw;
			player.yHeadRot = oldHeadYaw;
			com.mechaniciancombat.client.ArmorDressingClientState
					.endPlayerPreview(previousPreviewPlayer);
			context.disableScissor();
		}
	}

	@Override
	protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
		// The author-provided texture contains all visible labels.
	}

	public static void registerClientScreen() {
		try {
			Class<?> providerType = Arrays.stream(MenuScreens.class.getDeclaredClasses())
					.filter(Class::isInterface)
					.filter(type -> Arrays.stream(type.getDeclaredMethods())
							.anyMatch(method -> "create".equals(method.getName())
									|| method.getParameterCount() == 3))
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"HandledScreens.Provider not found"));
			Object provider = Proxy.newProxyInstance(
					ArmorModificationTableScreen.class.getClassLoader(),
					new Class<?>[]{providerType},
					(proxy, method, args) -> {
						if ("create".equals(method.getName())) {
							return new ArmorModificationTableScreen(
									(ArmorModificationTableScreenHandler) args[0],
									(Inventory) args[1],
									(Component) args[2]);
						}
						return null;
					});
			Method register = Arrays.stream(MenuScreens.class.getDeclaredMethods())
					.filter(method -> method.getParameterCount() == 2)
					.filter(method -> method.getParameterTypes()[0]
							.isAssignableFrom(net.minecraft.world.inventory.MenuType.class))
					.filter(method -> method.getParameterTypes()[1] == providerType)
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"HandledScreens.register not found"));
			register.setAccessible(true);
			register.invoke(null, ArmorModificationTableScreenHandler.TYPE, provider);
		} catch (Throwable error) {
			com.mechaniciancombat.TkGun.LOGGER.error(
					"[mechaniciancombat] Unable to register armor modification table screen",
					error);
		}
	}
}
