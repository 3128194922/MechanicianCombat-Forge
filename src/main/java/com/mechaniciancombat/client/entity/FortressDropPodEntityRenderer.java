package com.mechaniciancombat.client.entity;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.client.FortressDropPodGeoModel;
import com.mechaniciancombat.entity.FortressDropPodEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.ResourceLocation;
import com.mojang.math.Axis;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.core.object.Color;

public final class FortressDropPodEntityRenderer
		extends GeoEntityRenderer<FortressDropPodEntity> {
	private static final ResourceLocation FIRE_TEXTURE =
			TkGun.id("textures/entity/fortress_drop_pod_fire.png");
	private static final double FIRE_FPS = 12.0D;
	private static final int FIRE_FRAME_COUNT = 3;
	/** Base geo uses 128x64; each animated jet fire frame is 16x16 in a 16x48 strip. */
	private static final float FIRE_U_SCALE = 128.0F / 16.0F;
	private static final float FIRE_V_SCALE = 64.0F / 16.0F;

	public FortressDropPodEntityRenderer(EntityRendererProvider.Context context) {
		super(context, new FortressDropPodGeoModel());
		addRenderLayer(new JetFireLayer(this));
	}

	@Override
	public void render(FortressDropPodEntity entity, float entityYaw,
			float partialTicks, PoseStack poseStack,
			MultiBufferSource bufferSource, int packedLight) {
		this.shadowRadius = entity.fadeAlpha(partialTicks);
		super.render(entity, entityYaw, partialTicks, poseStack,
				bufferSource, packedLight);
	}

	private static boolean isFireBone(String name) {
		return name != null && name.startsWith("fire_");
	}

	@Override
	public boolean shouldRender(FortressDropPodEntity entity, Frustum frustum,
								double x, double y, double z) {
		if (!entity.shouldRender(x, y, z)) {
			return false;
		}
		// Both landing (y=320->0) and recycle (y=-35.75->320) travel 20 blocks vertically.
		return frustum.isVisible(entity.getBoundingBox().inflate(2.5D, 24.0D, 2.5D));
	}

	@Override
	public RenderType getRenderType(FortressDropPodEntity animatable,
									 ResourceLocation texture,
									 MultiBufferSource bufferSource,
									 float partialTick) {
		return RenderType.entityTranslucent(texture);
	}

	@Override
	public Color getRenderColor(FortressDropPodEntity animatable,
								float partialTick, int packedLight) {
		return Color.ofRGBA(1.0F, 1.0F, 1.0F, animatable.fadeAlpha(partialTick));
	}

	@Override
	public void renderRecursively(PoseStack matrices,
								  FortressDropPodEntity animatable,
								  GeoBone bone, RenderType renderType,
								  MultiBufferSource consumers,
								  VertexConsumer buffer, boolean isReRender,
								  float tickDelta, int packedLight,
								  int packedOverlay, float red, float green, float blue, float alpha) {
		if ("gun".equals(bone.getName()) && animatable.isGunTaken()) {
			return;
		}
		super.renderRecursively(matrices, animatable, bone, renderType,
				consumers, buffer, isReRender, tickDelta, packedLight,
				packedOverlay, red, green, blue, alpha);
	}

	@Override
	public void renderCubesOfBone(PoseStack matrices, GeoBone bone,
								  VertexConsumer buffer, int packedLight,
								  int packedOverlay, float red, float green, float blue, float alpha) {
		if (isFireBone(bone.getName())) {
			return;
		}
		super.renderCubesOfBone(matrices, bone, buffer, packedLight,
				packedOverlay, red, green, blue, alpha);
	}

	@Override
	protected void applyRotations(FortressDropPodEntity animatable,
								  PoseStack matrices, float rotationYaw,
							  float rotationPitch, float tickDelta) {
		matrices.mulPose(Axis.YP.rotationDegrees(
				180.0F - animatable.visualYaw()));
	}

	private static final class JetFireLayer
			extends GeoRenderLayer<FortressDropPodEntity> {
		private JetFireLayer(GeoRenderer<FortressDropPodEntity> renderer) {
			super(renderer);
		}

		@Override
		public void renderForBone(PoseStack poseStack,
								  FortressDropPodEntity animatable,
								  GeoBone bone, RenderType type,
								  MultiBufferSource bufferSource,
								  VertexConsumer buffer, float partialTick,
								  int packedLight, int packedOverlay) {
			if (!isFireBone(bone.getName()) || bone.getCubes().isEmpty()) {
				return;
			}
			if (Math.abs(bone.getScaleX()) < 1.0E-4F
					|| Math.abs(bone.getScaleY()) < 1.0E-4F
					|| Math.abs(bone.getScaleZ()) < 1.0E-4F) {
				return;
			}
			float alpha = animatable.fadeAlpha(partialTick);
			if (alpha <= 0.001F) {
				return;
			}
			int frame = Math.floorMod(
					(int) Math.floor((animatable.tickCount + partialTick) * FIRE_FPS / 20.0D),
					FIRE_FRAME_COUNT);
			// Match gun muzzle fire (BowgunGunLayer): additive eyes layer without
			// directional shading; scale RGB with alpha so additive glow fades out cleanly.
			int colour = Color.ofRGBA(alpha, alpha, alpha, alpha).argbInt();
			VertexConsumer fireBuffer = bufferSource.getBuffer(
					RenderType.eyes(FIRE_TEXTURE));
			for (GeoCube cube : bone.getCubes()) {
				poseStack.pushPose();
				this.renderer.renderCube(poseStack, remapFireUv(cube, frame),
						fireBuffer, LightTexture.FULL_BRIGHT,
						packedOverlay, alpha, alpha, alpha, alpha);
				poseStack.popPose();
			}
		}

		private static GeoCube remapFireUv(GeoCube cube, int frame) {
			GeoQuad[] source = cube.quads();
			GeoQuad[] remapped = new GeoQuad[source.length];
			for (int i = 0; i < source.length; i++) {
				GeoQuad quad = source[i];
				if (quad == null) {
					continue;
				}
				GeoVertex[] vertices = quad.vertices();
				GeoVertex[] updated = new GeoVertex[vertices.length];
				for (int j = 0; j < vertices.length; j++) {
					GeoVertex vertex = vertices[j];
					float u = vertex.texU() * FIRE_U_SCALE;
					float v = (frame + vertex.texV() * FIRE_V_SCALE)
							/ (float) FIRE_FRAME_COUNT;
					updated[j] = vertex.withUVs(u, v);
				}
				remapped[i] = new GeoQuad(updated, quad.normal(), quad.direction());
			}
			return new GeoCube(remapped, cube.pivot(), cube.rotation(),
					cube.size(), cube.inflate(), cube.mirror());
		}
	}
}
