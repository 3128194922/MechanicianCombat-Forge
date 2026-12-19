package com.mechaniciancombat.client;

import com.mechaniciancombat.MortarTrajectory;
import com.mechaniciancombat.TkGun;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.client.event.RenderLevelStageEvent;

/** 迫击模式下的弹道预览线与落点标记。 */
public final class MortarTrajectoryRenderer {
	private MortarTrajectoryRenderer() {
	}

	public static void onRenderLevelStage(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.player == null || client.level == null || client.screen != null
				|| !TkGun.holdingGun(client.player)
				|| !client.player.getMainHandItem().is(
						com.mechaniciancombat.registry.ModRegistries.BOWGUN.get())) {
			return;
		}
		GunClientState.Entry entry = GunClientState.get(client.player.getId());
		if (entry == null || !entry.state.isMortar()) {
			return;
		}
		var poseStack = event.getPoseStack();
		var camera = event.getCamera();
		var cameraPos = camera.getPosition();
		var eye = client.player.getEyePosition();
		var look = client.player.getViewVector(event.getPartialTick());
		var target = MortarTrajectory.findAimTarget(client.level, client.player, eye, look);
		var solved = MortarTrajectory.solve(client.level, client.player,
				eye.add(look.scale(0.5D)), target);
		poseStack.pushPose();
		poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
		MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
		VertexConsumer lines = buffers.getBuffer(RenderType.lines());
		var points = solved.points();
		for (int i = 1; i < points.size(); i++) {
			var a = points.get(i - 1);
			var b = points.get(i);
			float alpha = 0.35F + 0.55F * (i / (float) points.size());
			lines.vertex(poseStack.last().pose(), (float) a.x, (float) a.y, (float) a.z)
					.color(0.45F, 0.85F, 1.0F, alpha).normal(0.0F, 1.0F, 0.0F).endVertex();
			lines.vertex(poseStack.last().pose(), (float) b.x, (float) b.y, (float) b.z)
					.color(0.45F, 0.85F, 1.0F, alpha).normal(0.0F, 1.0F, 0.0F).endVertex();
		}
		var hit = solved.hitPos();
		float r = 0.45F;
		float y = (float) hit.y + 0.03F;
		lines.vertex(poseStack.last().pose(), (float) hit.x - r, y, (float) hit.z)
				.color(1.0F, 0.8F, 0.25F, 0.9F).normal(0.0F, 1.0F, 0.0F).endVertex();
		lines.vertex(poseStack.last().pose(), (float) hit.x + r, y, (float) hit.z)
				.color(1.0F, 0.8F, 0.25F, 0.9F).normal(0.0F, 1.0F, 0.0F).endVertex();
		lines.vertex(poseStack.last().pose(), (float) hit.x, y, (float) hit.z - r)
				.color(1.0F, 0.8F, 0.25F, 0.9F).normal(0.0F, 1.0F, 0.0F).endVertex();
		lines.vertex(poseStack.last().pose(), (float) hit.x, y, (float) hit.z + r)
				.color(1.0F, 0.8F, 0.25F, 0.9F).normal(0.0F, 1.0F, 0.0F).endVertex();
		buffers.endBatch(RenderType.lines());
		poseStack.popPose();
	}
}
