package com.mechaniciancombat.client;

import com.mechaniciancombat.entity.WarBannerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.debug.DebugRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** F3+B locator marker for War Banner entities. */
public final class WarBannerDebugRenderer {
	private static final float[] AXIS_X = {0.2F, 0.9F, 1.0F, 0.9F};
	private static final float[] AXIS_Y = {1.0F, 0.9F, 0.2F, 0.9F};
	private static final float[] AXIS_Z = {1.0F, 0.35F, 0.35F, 0.9F};
	private static final float[] DIRECTION = {0.7F, 1.0F, 0.7F, 0.9F};

	private WarBannerDebugRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			Minecraft client = Minecraft.getInstance();
			if (context.world() == null || context.consumers() == null
					|| !client.getEntityRenderDispatcher().shouldRenderHitBoxes()) {
				return;
			}
			PoseStack matrices = context.matrixStack();
			Vec3 camera = context.camera().position();
			matrices.pushPose();
			try {
				matrices.translate(-camera.x, -camera.y, -camera.z);
				for (Entity entity : context.world().getEntities()) {
					if (!(entity instanceof WarBannerEntity banner)
							|| !banner.isAlive()) {
						continue;
					}
					drawLocator(matrices, context, banner);
				}
			} finally {
				matrices.popPose();
			}
		});
	}

	private static void drawLocator(PoseStack matrices,
			WorldRenderContext context,
			WarBannerEntity banner) {
		double x = banner.getX();
		double y = banner.getY() + WarBannerEntity.LOCATOR_HEIGHT;
		double z = banner.getZ();
		drawBox(matrices, context.consumers(),
				box(x, y, z, 0.2D, 0.035D, 0.035D), AXIS_X[0],
				AXIS_X[1], AXIS_X[2], AXIS_X[3]);
		drawBox(matrices, context.consumers(),
				box(x, y, z, 0.035D, 0.2D, 0.035D), AXIS_Y[0],
				AXIS_Y[1], AXIS_Y[2], AXIS_Y[3]);
		drawBox(matrices, context.consumers(),
				box(x, y, z, 0.035D, 0.035D, 0.2D), AXIS_Z[0],
				AXIS_Z[1], AXIS_Z[2], AXIS_Z[3]);

		double yaw = Math.toRadians(banner.visualYaw());
		Vec3 forward = new Vec3(-Math.sin(yaw), 0.0D, Math.cos(yaw));
		for (int index = 1; index <= 5; index++) {
			Vec3 point = new Vec3(x, y, z).add(forward.scale(index * 0.16D));
			drawBox(matrices, context.consumers(),
					box(point.x, point.y, point.z,
							0.055D, 0.055D, 0.055D),
					DIRECTION[0], DIRECTION[1],
					DIRECTION[2], DIRECTION[3]);
		}
		DebugRenderer.renderFloatingText(matrices, context.consumers(),
				"WarBanner locator", x + 0.15D, y + 0.25D, z,
				0x55FFFFFF);
	}

	private static void drawBox(PoseStack matrices, MultiBufferSource consumers,
			AABB bounds, float red, float green, float blue, float alpha) {
		VertexConsumer lines = consumers.getBuffer(RenderType.lines());
		LevelRenderer.renderLineBox(matrices, lines, bounds,
				red, green, blue, alpha);
		if (consumers instanceof MultiBufferSource.BufferSource immediate) {
			immediate.endBatch(RenderType.lines());
		}
	}

	private static AABB box(double x, double y, double z,
			double halfX, double halfY, double halfZ) {
		return new AABB(x - halfX, y - halfY, z - halfZ,
				x + halfX, y + halfY, z + halfZ);
	}
}
