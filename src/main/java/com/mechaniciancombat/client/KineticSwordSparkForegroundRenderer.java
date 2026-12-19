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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** 2x2-block foreground flipbook for the Kinetic Sword's exclusive spark. */
public final class KineticSwordSparkForegroundRenderer {
    private static final float SIZE = 2.0F;
    private static final RenderType[] LAYERS =
            new RenderType[KineticSwordSparkClientState.FRAME_COUNT];

    static {
        for (int frame = 0; frame < KineticSwordSparkClientState.FRAME_COUNT; frame++) {
            ResourceLocation texture = TkGun.id(
                    "textures/particle/kinetic_sword_skill_spark_" + frame + ".png");
            LAYERS[frame] = RenderType.entityTranslucentEmissive(texture);
        }
    }

    private KineticSwordSparkForegroundRenderer() {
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
        List<KineticSwordSparkClientState.Effect> effects =
                KineticSwordSparkClientState.effects();
        if (effects.isEmpty()) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        Matrix4f matrix = poseStack.last().pose();
        Camera camera = event.getCamera();
        Vec3 cameraPos = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).mul(-1.0F);
        Vector3f up = new Vector3f(camera.getUpVector());
        long now = client.level.getGameTime();
        float tickDelta = event.getPartialTick();
        for (int frameIndex = 0;
             frameIndex < KineticSwordSparkClientState.FRAME_COUNT;
             frameIndex++) {
            RenderType layer = LAYERS[frameIndex];
            VertexConsumer buffer = buffers.getBuffer(layer);
            boolean drew = false;
            for (KineticSwordSparkClientState.Effect effect : effects) {
                float elapsed = effect.age(now) + tickDelta;
                if (elapsed >= KineticSwordSparkClientState.LIFETIME_TICKS) {
                    continue;
                }
                int frame = Math.min(
                        KineticSwordSparkClientState.FRAME_COUNT - 1,
                        (int) (elapsed * KineticSwordSparkClientState.FRAME_COUNT
                                / KineticSwordSparkClientState.LIFETIME_TICKS));
                if (frame != frameIndex) {
                    continue;
                }
                drawBillboard(matrix, buffer,
                        KineticSwordSparkClientState.position(effect).subtract(cameraPos),
                        right, up);
                drew = true;
            }
            if (drew) {
                buffers.endBatch(layer);
            }
        }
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
