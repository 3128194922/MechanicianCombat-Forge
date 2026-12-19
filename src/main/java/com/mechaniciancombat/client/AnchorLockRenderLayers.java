package com.mechaniciancombat.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** Forge 1.20.1 render-type equivalents for authored foreground billboards. */
public final class AnchorLockRenderLayers {
	public static RenderType create(ResourceLocation texture, String name) {
		return RenderType.entityTranslucentEmissive(texture);
	}

	public static RenderType createDepthTested(ResourceLocation texture, String name) {
		return RenderType.entityTranslucent(texture);
	}

	public static RenderType createStencilMask(String name) {
		RenderType.CompositeState state = RenderType.CompositeState.builder()
				.setShaderState(new RenderStateShard.ShaderStateShard(
						GameRenderer::getPositionColorShader))
				.setDepthTestState(new RenderStateShard.DepthTestStateShard(
						"always", GL11.GL_ALWAYS))
				.setCullState(new RenderStateShard.CullStateShard(false))
				.setWriteMaskState(new RenderStateShard.WriteMaskStateShard(
						false, false))
				.createCompositeState(false);
		return RenderType.create(name, DefaultVertexFormat.POSITION_COLOR,
				VertexFormat.Mode.QUADS, 256, false, false, state);
	}

	private AnchorLockRenderLayers() {
	}
}
