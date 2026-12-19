package com.mechaniciancombat.client.rig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoReplacedEntityRenderer;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Evaluates the hidden normal-player rig and captures its evaluated hierarchy. */
public final class PlayerLocomotionRigRenderer
        extends GeoReplacedEntityRenderer<AbstractClientPlayer, PlayerLocomotionRig> {
    private static final Set<String> POSE_BONES = Set.of(
            "body", "chest", "head", "arm_left", "arm_right",
            "leg_left", "leg_right");
    private final Map<String, BowgunPlayerAnimatorPose.BonePose> pose = new HashMap<>();

    public PlayerLocomotionRigRenderer(EntityRendererProvider.Context context,
                                       PlayerLocomotionRig animatable) {
        super(context, new PlayerLocomotionRigModel(), animatable);
    }

    @Override
    public void renderCubesOfBone(PoseStack poseStack, GeoBone bone, VertexConsumer buffer,
                                  int packedLight, int packedOverlay, float red, float green,
                                  float blue, float alpha) {
        // The ordinary player path continues to render the vanilla body.
    }

    @Override
    public void renderRecursively(PoseStack poseStack, PlayerLocomotionRig animatable, GeoBone bone,
                                  RenderType type, MultiBufferSource bufferSource, VertexConsumer buffer,
                                  boolean isReRender, float partialTick, int packedLight,
                                  int packedOverlay, float red, float green, float blue, float alpha) {
        super.renderRecursively(poseStack, animatable, bone, type, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha);
        Entity entity = getCurrentEntity();
        boolean currentFrame = !isReRender && entity != null;
        if (currentFrame && POSE_BONES.contains(bone.getName())) {
            pose.put(bone.getName(), new BowgunPlayerAnimatorPose.BonePose(
                    bone.getPosX(), bone.getPosY(), bone.getPosZ(),
                    bone.getRotX(), bone.getRotY(), bone.getRotZ(),
                    bone.getPivotX(), bone.getPivotY(), bone.getPivotZ()));
        }
        if (currentFrame && "body".equals(bone.getName())) {
            PlayerLocomotionPoseBridge.capture(entity.getId(), pose, partialTick);
        }
    }
}
