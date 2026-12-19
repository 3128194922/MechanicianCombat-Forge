package com.mechaniciancombat.client.entity;

import com.mechaniciancombat.entity.SoulAnchorEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Arrow-like world-space renderer for the soul-anchor projectile. */
public final class SoulAnchorProjectileGeoRenderer
		extends GeoEntityRenderer<SoulAnchorEntity> {
	public SoulAnchorProjectileGeoRenderer(
			EntityRendererProvider.Context context) {
		super(context, new SoulAnchorProjectileGeoModel());
	}

	@Override
	public void render(SoulAnchorEntity entity, float yaw, float tickDelta,
			PoseStack matrices, MultiBufferSource consumers, int light) {
		super.render(entity, yaw, tickDelta, matrices, consumers,
				LightTexture.FULL_BRIGHT);
	}

	@Override
	protected void applyRotations(SoulAnchorEntity entity,
			PoseStack matrices, float ageInTicks, float rotationYaw,
			float partialTick) {
		Vec3 velocity = entity.getDeltaMovement();
		Vec3 direction = entity.anchorState()
				== SoulAnchorEntity.State.FLYING
				&& velocity.lengthSqr() > 1.0E-6D
				? velocity.normalize() : entity.flightDirection();
		matrices.mulPose(new Quaternionf().rotationTo(
				new Vector3f(0.0F, 1.0F, 0.0F),
				new Vector3f((float) direction.x, (float) direction.y,
						(float) direction.z)));
	}
}
