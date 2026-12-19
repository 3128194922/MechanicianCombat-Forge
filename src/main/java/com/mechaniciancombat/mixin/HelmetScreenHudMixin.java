package com.mechaniciancombat.mixin;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Compatibility marker for the upstream mixin list. The visor overlay and
 * cover animation are rendered from {@code ForgeClientBootstrap}.
 */
@Mixin(Gui.class)
public abstract class HelmetScreenHudMixin {
}
