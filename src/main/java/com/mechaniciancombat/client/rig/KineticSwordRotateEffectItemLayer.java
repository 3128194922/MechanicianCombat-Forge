package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.item.KineticSwordFpaItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** 动能剑第一人称挥砍特效面。 */
public final class KineticSwordRotateEffectItemLayer
		extends GeoRenderLayer<KineticSwordFpaItem> {
	private static final float ATLAS_SCALE = 64.0F / 288.0F;

	public KineticSwordRotateEffectItemLayer(GeoItemRenderer<KineticSwordFpaItem> renderer) {
		super(renderer);
	}

	@Override
	public void renderForBone(PoseStack poseStack, KineticSwordFpaItem animatable,
							  GeoBone bone, RenderType type, MultiBufferSource bufferSource,
							  VertexConsumer buffer, float partialTick, int packedLight,
							  int packedOverlay) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || bone.getCubes().isEmpty() || bone.getName() == null
				|| !bone.getName().matches("ATK_[1-8](-2)?") || !visible(bone)) {
			return;
		}
		ResourceLocation texture = bone.getName().endsWith("-2")
				? KineticSwordRotateEffectLayer.EFFECT_TEXTURE_2
				: KineticSwordRotateEffectLayer.EFFECT_TEXTURE_1;
		VertexConsumer effect = bufferSource.getBuffer(
				RenderType.entityTranslucentEmissive(texture));
		for (GeoCube cube : bone.getCubes()) {
			poseStack.pushPose();
			BowgunCloseCombatEffectLayer.renderUnshadedCube(poseStack,
					rescaleUv(cube), effect, packedOverlay);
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
						vertices[vertex].texU() * ATLAS_SCALE,
						vertices[vertex].texV() * ATLAS_SCALE);
			}
			scaled[index] = new GeoQuad(updated, quad.normal(), quad.direction());
		}
		return new GeoCube(scaled, cube.pivot(), cube.rotation(), cube.size(),
				cube.inflate(), cube.mirror());
	}
}
