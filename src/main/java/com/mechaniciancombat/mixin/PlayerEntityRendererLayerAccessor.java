package com.mechaniciancombat.mixin;

import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Compatibility marker for the upstream mixin list. In Forge 1.20.1
 * {@code LivingEntityRenderer#addLayer} is already public.
 */
@Mixin(LivingEntityRenderer.class)
public interface PlayerEntityRendererLayerAccessor {
}
