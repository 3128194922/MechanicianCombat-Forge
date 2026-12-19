package com.mechaniciancombat.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 1.21 GUI helpers expressed with 1.20.1 GuiGraphics methods. */
public final class GuiCompat {
	private static final ResourceLocation VANILLA_ICONS =
			new ResourceLocation("minecraft", "textures/gui/icons.png");
	private static final ResourceLocation VANILLA_WIDGETS =
			new ResourceLocation("minecraft", "textures/gui/widgets.png");

	private GuiCompat() {
	}

	public static void drawBorder(GuiGraphics graphics, int x, int y,
			int width, int height, int color) {
		graphics.fill(x, y, x + width, y + 1, color);
		graphics.fill(x, y + height - 1, x + width, y + height, color);
		graphics.fill(x, y, x + 1, y + height, color);
		graphics.fill(x + width - 1, y, x + width, y + height, color);
	}

	public static void blitSprite(GuiGraphics graphics, ResourceLocation sprite,
			int x, int y, int width, int height) {
		if ("minecraft".equals(sprite.getNamespace())) {
			if (sprite.getPath().equals("hud/hotbar_selection")) {
				graphics.blit(VANILLA_WIDGETS, x, y,
						0, 22, 24, 23);
				return;
			}
			int[] uv = vanillaIcon(sprite.getPath());
			if (uv != null) {
				graphics.blit(VANILLA_ICONS, x, y, uv[0], uv[1],
						width, height);
				return;
			}
		}
		ResourceLocation texture = new ResourceLocation(sprite.getNamespace(),
				"textures/gui/sprites/" + sprite.getPath() + ".png");
		graphics.blit(texture, x, y, 0.0F, 0.0F, width, height,
				width, height);
	}

	public static void drawEntity(GuiGraphics graphics, float x, float y,
			float scale, Vector3f translation, Quaternionf rotation,
			Quaternionf camera, LivingEntity entity) {
		float entityScale = entity.getScale();
		Vector3f scaledTranslation = new Vector3f(translation)
				.mul(entityScale);
		float renderScale = scale * entityScale;
		PoseStack poseStack = graphics.pose();
		poseStack.pushPose();
		poseStack.translate(x, y, 50.0F);
		poseStack.scale(renderScale, renderScale, -renderScale);
		poseStack.translate(scaledTranslation.x, scaledTranslation.y,
				scaledTranslation.z);
		poseStack.mulPose(rotation);
		Lighting.setupForEntityInInventory();
		EntityRenderDispatcher dispatcher =
				Minecraft.getInstance().getEntityRenderDispatcher();
		if (camera != null) {
			camera.conjugate();
			dispatcher.overrideCameraOrientation(camera);
		}
		dispatcher.setRenderShadow(false);
		RenderSystem.runAsFancy(() -> dispatcher.render(entity,
				0.0D, 0.0D, 0.0D, 0.0F, 1.0F, poseStack,
				graphics.bufferSource(), 15728880));
		graphics.flush();
		dispatcher.setRenderShadow(true);
		poseStack.popPose();
		Lighting.setupFor3DItems();
	}

	public static void drawEntity(GuiGraphics graphics, int x1, int y1,
			int x2, int y2, int scale, float yOffset, float mouseX,
			float mouseY, LivingEntity entity) {
		graphics.enableScissor(x1, y1, x2, y2);
		try {
			float centerX = (x1 + x2) / 2.0F;
			float centerY = (y1 + y2) / 2.0F;
			float yaw = (float) Math.atan((mouseX - centerX) / 40.0F);
			float pitch = (float) Math.atan((mouseY - centerY) / 40.0F);
			Quaternionf rotation = new Quaternionf()
					.rotateZ((float) Math.PI);
			Quaternionf camera = new Quaternionf()
					.rotateX(pitch * 20.0F * ((float) Math.PI / 180.0F));
			rotation.mul(camera);
			float entityScale = entity.getScale();
			Vector3f translation = new Vector3f(0.0F,
					entity.getBbHeight() / 2.0F + yOffset * entityScale,
					0.0F);
			drawEntity(graphics, centerX, centerY,
					(float) scale / entityScale, translation,
					rotation, camera, entity);
		} finally {
			graphics.disableScissor();
		}
	}

	private static int[] vanillaIcon(String path) {
		if (path.startsWith("hud/heart/")) {
			String name = path.substring("hud/heart/".length());
			int row = name.contains("withered") ? 18
					: name.contains("poisoned") ? 9 : 0;
			if (name.contains("absorbing") || name.contains("boosted")) {
				row = 27;
			}
			boolean half = name.contains("half");
			int col = half ? 18 : 9;
			return new int[]{col, row};
		}
		if (path.startsWith("hud/food_")) {
			String name = path.substring("hud/food_".length());
			int row = name.contains("hunger") ? 45 : 36;
			int col = name.contains("half") ? 18
					: name.contains("empty") ? 0 : 9;
			return new int[]{col, row};
		}
		if (path.equals("hud/heart/container")) {
			return new int[]{0, 0};
		}
		return null;
	}
}
