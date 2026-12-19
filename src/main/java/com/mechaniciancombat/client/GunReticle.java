package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Authored r1421 impact reticle. The circle/frame is projected from the real
 * impact point, converges to the crosshair while aiming, and is only shown
 * while aiming or in focus.
 */
public final class GunReticle {
	private static final int ARROW_SIZE = 15;
	private static final int RETICLE_TEXTURE_SIZE = 64;
	private static final int HIT_MARKER_INNER = 18;
	private static final int HIT_CROSS_BAR_LENGTH = 3;
	private static final long HIT_MARKER_NANOS = 180_000_000L;
	private static final long AIM_TRANSITION_NANOS = 200_000_000L;
	private static final ResourceLocation[] AIM_FRAMES = {
			TkGun.id("textures/gui/reticle/frame_0.png"),
			TkGun.id("textures/gui/reticle/frame_1.png"),
			TkGun.id("textures/gui/reticle/frame_2.png"),
			TkGun.id("textures/gui/reticle/frame_3.png"),
			TkGun.id("textures/gui/reticle/frame_4.png")
	};
	private static long hitMarkerUntil;
	private static long lastTransitionNanos;
	private static float transitionProgress;
	private static int reticleScreenX;
	private static int reticleScreenY;
	private static boolean reticleVisible;

	public static void triggerHitMarker() {
		hitMarkerUntil = System.nanoTime() + HIT_MARKER_NANOS;
	}

	public static void render(GuiGraphics context, float partialTick) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || client.options.hideGui
				|| client.screen != null) {
			lastTransitionNanos = 0L;
			return;
		}
		reticleVisible = false;
		GunClientState.Entry state = GunClientState.get(client.player.getId());
		if (!TkGun.holdingGun(client.player)
				|| TkGun.isMeleeWeapon(client.player)
				|| (state != null && state.state.isMortar())
				|| !HelmetClientState.isVisorOccluded(client.player)) {
			transitionProgress = 0.0F;
			lastTransitionNanos = 0L;
			return;
		}
		boolean aiming = GunCamera.aiming(client);
		boolean deploying = state != null && state.state.isAimDeploy();
		updateTransition(aiming && !deploying);
		boolean focused = GunClientState.focusish(client.player.getId());
		if (deploying) {
			return;
		}
		if (client.options.getCameraType().isFirstPerson()) {
			if (aiming && GunCamera.aimOutsideCone() && focused) {
				drawLostDirectionArrow(context, GunCamera.aimOutsideSide());
			}
			return;
		}
		if (!aiming && !focused) {
			return;
		}
		if (aiming && GunCamera.aimOutsideCone()) {
			if (focused) {
				drawLostDirectionArrow(context, GunCamera.aimOutsideSide());
			}
			return;
		}
		drawMuzzleReticle(context);
		drawHitCrossFlash(context);
	}

	private static void updateTransition(boolean aiming) {
		long now = System.nanoTime();
		if (lastTransitionNanos == 0L) {
			lastTransitionNanos = now;
			return;
		}
		long elapsed = Math.max(0L, Math.min(100_000_000L, now - lastTransitionNanos));
		lastTransitionNanos = now;
		float target = aiming ? 1.0F : 0.0F;
		float step = (float) elapsed / AIM_TRANSITION_NANOS;
		if (transitionProgress < target) {
			transitionProgress = Math.min(target, transitionProgress + step);
		} else if (transitionProgress > target) {
			transitionProgress = Math.max(target, transitionProgress - step);
		}
	}

	private static int currentFrame() {
		return Math.max(0, Math.min(AIM_FRAMES.length - 1,
				(int) Math.floor(transitionProgress * (AIM_FRAMES.length - 1))));
	}

	private static void drawMuzzleReticle(GuiGraphics context) {
		Minecraft client = Minecraft.getInstance();
		Vec3 impact = GunCamera.impactPoint();
		if (impact == null) {
			return;
		}
		Camera camera = client.gameRenderer.getMainCamera();
		double fov = GunCamera.renderedFovDegrees();
		Matrix4f proj = client.gameRenderer.getProjectionMatrix(fov);
		Matrix4f viewProj = new Matrix4f(proj).mul(new Matrix4f()
				.rotateX((float) Math.toRadians(camera.getXRot()))
				.rotateY((float) Math.toRadians(camera.getYRot() + 180.0F)));
		Vec3 rel = impact.subtract(camera.getPosition());
		Vector4f v = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1.0F);
		viewProj.transform(v);
		if (v.w() <= 1.0E-4F) {
			return;
		}
		float screenX = (v.x() / v.w() * 0.5F + 0.5F) * context.guiWidth();
		float screenY = (0.5F - v.y() / v.w() * 0.5F) * context.guiHeight();
		int drawX = Math.round(screenX - RETICLE_TEXTURE_SIZE * 0.5F);
		int drawY = Math.round(screenY - RETICLE_TEXTURE_SIZE * 0.5F);
		context.blit(AIM_FRAMES[currentFrame()], drawX, drawY, 0, 0,
				RETICLE_TEXTURE_SIZE, RETICLE_TEXTURE_SIZE,
				RETICLE_TEXTURE_SIZE, RETICLE_TEXTURE_SIZE);
		reticleScreenX = Math.round(screenX);
		reticleScreenY = Math.round(screenY);
		reticleVisible = true;
	}

	private static void drawHitCrossFlash(GuiGraphics context) {
		if (!reticleVisible || System.nanoTime() >= hitMarkerUntil) {
			return;
		}
		int near = HIT_MARKER_INNER;
		int far = near + HIT_CROSS_BAR_LENGTH;
		int white = 0xFFFFFFFF;
		context.fill(reticleScreenX, reticleScreenY - far,
				reticleScreenX + 1, reticleScreenY - near + 1, white);
		context.fill(reticleScreenX, reticleScreenY + near,
				reticleScreenX + 1, reticleScreenY + far + 1, white);
		context.fill(reticleScreenX - far, reticleScreenY,
				reticleScreenX - near + 1, reticleScreenY + 1, white);
		context.fill(reticleScreenX + near, reticleScreenY,
				reticleScreenX + far + 1, reticleScreenY + 1, white);
	}

	private static void drawLostDirectionArrow(GuiGraphics context, int side) {
		if (side == 0) {
			return;
		}
		int cx = context.guiWidth() / 2;
		int cy = context.guiHeight() / 2;
		int x = side < 0 ? cx - 34 : cx + 19;
		int y = cy - ARROW_SIZE / 2;
		int white = 0xFFFFFFFF;
		for (int i = 0; i <= ARROW_SIZE / 2; i++) {
			int px = side < 0 ? x + ARROW_SIZE / 2 - i : x + ARROW_SIZE / 2 + i;
			context.fill(px, y + i, px + 1, y + i + 1, white);
			context.fill(px, y + ARROW_SIZE - 1 - i,
					px + 1, y + ARROW_SIZE - i, white);
		}
	}

	private GunReticle() {
	}
}
