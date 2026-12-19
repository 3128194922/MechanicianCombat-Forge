package com.mechaniciancombat.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Compatibility marker for the upstream mixin list. Forge 1.20.1 suppresses
 * the same vanilla overlays through {@code RenderGuiOverlayEvent.Pre} in
 * {@code ForgeClientBootstrap}.
 */
@Mixin(Gui.class)
public abstract class ArmorIntegratedHudMixin {
}
