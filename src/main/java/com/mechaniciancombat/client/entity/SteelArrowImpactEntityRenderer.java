package com.mechaniciancombat.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.entity.SteelArrowImpactEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Renders the former launch flash at the point where a turret bolt hits. */
public final class SteelArrowImpactEntityRenderer extends EntityRenderer<SteelArrowImpactEntity> {
    private static final ResourceLocation TEXTURE =
            TkGun.id("textures/entity/steel_arrow.png");
    private static final int FRAMES = 5;
    private static final float FPS = 12.0F;
    private static final float SIZE = 2.0F;

    public SteelArrowImpactEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SteelArrowImpactEntity entity, float yaw, float tickDelta,
                       PoseStack matrices, MultiBufferSource consumers, int light) {
        float seconds = (entity.tickCount + tickDelta) / 20.0F;
        int frame = Math.min(FRAMES - 1, Math.max(0, (int) (seconds * FPS)));
        float v0 = frame / (float) FRAMES;
        float v1 = (frame + 1) / (float) FRAMES;
        float half = SIZE / 2.0F;

        matrices.pushPose();
        matrices.mulPose(this.entityRenderDispatcher.cameraOrientation());
        Matrix4f matrix = matrices.last().pose();
        VertexConsumer vertices = consumers.getBuffer(
                RenderType.entityTranslucentEmissive(TEXTURE));
        quad(vertices, matrix, -half, -half, half, half, v0, v1);
        matrices.popPose();
        super.render(entity, yaw, tickDelta, matrices, consumers, light);
    }

    private static void quad(VertexConsumer vertices, Matrix4f matrix,
                             float left, float bottom, float right, float top,
                             float v0, float v1) {
        vertex(vertices, matrix, left, bottom, 0.0F, v1);
        vertex(vertices, matrix, right, bottom, 1.0F, v1);
        vertex(vertices, matrix, right, top, 1.0F, v0);
        vertex(vertices, matrix, left, top, 0.0F, v0);
    }

    private static void vertex(VertexConsumer vertices, Matrix4f matrix,
                               float x, float y, float u, float v) {
        vertices.vertex(matrix, x, y, 0.0F)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(0.0F, 1.0F, 0.0F)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(SteelArrowImpactEntity entity) {
        return TEXTURE;
    }
}
