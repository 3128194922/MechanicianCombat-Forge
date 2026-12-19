package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Foreground 3x3-block melee slash hit, matching the authored 48x48 pixels. */
public final class SlashHitForegroundRenderer {
    private static final float SIZE = 3.0F;
    private static final RenderType[][] LAYERS =
            new RenderType[SlashHitClientState.PATTERN_COUNT][SlashHitClientState.FRAME_COUNT];

    static {
        for (int pattern = 0; pattern < SlashHitClientState.PATTERN_COUNT; pattern++) {
            for (int frame = 0; frame < SlashHitClientState.FRAME_COUNT; frame++) {
                ResourceLocation texture = TkGun.id("textures/particle/slash_hit_"
                        + (pattern + 1) + "_" + frame + ".png");
                LAYERS[pattern][frame] = RenderType.entityTranslucentEmissive(texture);
            }
        }
    }

    private SlashHitForegroundRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        List<SlashHitClientState.Effect> effects = SlashHitClientState.effects();
        if (effects.isEmpty()) {
            return;
        }
        long now = client.level.getGameTime();
        List<PreparedEffect> prepared = new ArrayList<>();
        for (SlashHitClientState.Effect effect : effects) {
            int frame = effect.age(now);
            if (frame >= SlashHitClientState.FRAME_COUNT) {
                continue;
            }
            Entity target = client.level.getEntity(effect.targetEntityId());
            if (target == null || !target.isAlive()) {
                continue;
            }
            prepared.add(new PreparedEffect(effect, target, frame));
        }
        if (prepared.isEmpty()) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        Matrix4f matrix = poseStack.last().pose();
        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).mul(-1.0F);
        Vector3f up = new Vector3f(camera.getUpVector());

        for (PreparedEffect effect : prepared) {
            RenderType layer = LAYERS[effect.effect().pattern()][effect.frame()];
            VertexConsumer buffer = buffers.getBuffer(layer);
            drawBillboard(matrix, buffer,
                    SlashHitClientState.position(effect.effect(), effect.target())
                            .subtract(cameraPos),
                    right, up);
            buffers.endBatch(layer);
        }
    }

    private record PreparedEffect(SlashHitClientState.Effect effect, Entity target, int frame) {
    }

    private static void drawBillboard(Matrix4f matrix, VertexConsumer buffer,
                                      Vec3 center, Vector3f right, Vector3f up) {
        float half = SIZE * 0.5F;
        Vector3f left = new Vector3f(right).mul(-half);
        Vector3f rightSide = new Vector3f(right).mul(half);
        Vector3f down = new Vector3f(up).mul(-half);
        Vector3f top = new Vector3f(up).mul(half);
        Vec3 bottomLeft = center.add(left.x + down.x, left.y + down.y, left.z + down.z);
        Vec3 bottomRight = center.add(rightSide.x + down.x, rightSide.y + down.y, rightSide.z + down.z);
        Vec3 topRight = center.add(rightSide.x + top.x, rightSide.y + top.y, rightSide.z + top.z);
        Vec3 topLeft = center.add(left.x + top.x, left.y + top.y, left.z + top.z);
        vertex(matrix, buffer, bottomLeft, 0.0F, 1.0F);
        vertex(matrix, buffer, bottomRight, 1.0F, 1.0F);
        vertex(matrix, buffer, topRight, 1.0F, 0.0F);
        vertex(matrix, buffer, topLeft, 0.0F, 0.0F);
    }

    private static void vertex(Matrix4f matrix, VertexConsumer buffer,
                               Vec3 point, float u, float v) {
        buffer.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }
}
