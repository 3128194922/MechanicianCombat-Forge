package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.item.KineticSwordFpaItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;


/** First-person full-bright rendering for the Kinetic Sword rotate effect. */
public final class KineticSwordRotateEffectItemLayer
		extends GeoRenderLayer<KineticSwordFpaItem> {
	private static final double ATLAS_SCALE = 64.0D / 288.0D;

	public KineticSwordRotateEffectItemLayer(
			GeoItemRenderer<KineticSwordFpaItem> renderer) {
		super(renderer);
	}

	@Override
	public void renderForBone(PoseStack poseStack,
			KineticSwordFpaItem animatable, GeoBone bone, RenderType type,
			MultiBufferSource bufferSource, VertexConsumer buffer,
			float partialTick, int packedLight, int packedOverlay) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || bone.getCubes().isEmpty()
				|| bone.getName() == null
				|| !bone.getName().matches("ATK_[1-8](-2)?")
				|| !visible(bone)) {
			return;
		}
		net.minecraft.resources.ResourceLocation texture =
				bone.getName().endsWith("-2")
						? KineticSwordRotateEffectLayer.EFFECT_TEXTURE_2
						: KineticSwordRotateEffectLayer.EFFECT_TEXTURE_1;
		VertexConsumer effect = bufferSource.getBuffer(
				RenderType.entityTranslucentEmissive(
						texture, false));
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			BowgunCloseCombatEffectLayer.renderUnshadedCube(
					poseStack, rescaleUv(cube), effect, packedOverlay);
			poseStack.popPose();
		}
	}

	private static boolean visible(GeoBone bone) {
		return Math.abs(bone.getScaleX()) > 1.0E-4F
				&& Math.abs(bone.getScaleY()) > 1.0E-4F
				&& Math.abs(bone.getScaleZ()) > 1.0E-4F;
	}

	private static GeoCube rescaleUv(GeoCube cube) {
		GeoQuad[] source = cube.quads();
		GeoQuad[] scaled = new GeoQuad[source.length];
		for (int index = 0; index < source.length; index++) {
			GeoQuad quad = source[index];
			if (quad == null) {
				continue;
			}
			GeoVertex[] vertices = quad.vertices();
			GeoVertex[] updated = new GeoVertex[vertices.length];
			for (int vertex = 0; vertex < vertices.length; vertex++) {
				updated[vertex] = vertices[vertex].withUVs(
						(float) (vertices[vertex].texU()
								* ATLAS_SCALE),
						(float) (vertices[vertex].texV()
								* ATLAS_SCALE));
			}
			scaled[index] = new GeoQuad(updated, quad.normal(),
					quad.direction());
		}
		return new GeoCube(scaled, cube.pivot(), cube.rotation(),
				cube.size(), cube.inflate(), cube.mirror());
	}
}
