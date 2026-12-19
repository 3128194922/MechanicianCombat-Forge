package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Forge equivalent of r396's vanilla crosshair suppression. */
@Mod.EventBusSubscriber(modid = TkGun.MOD_ID, value = Dist.CLIENT)
public final class GunCrosshairEvents {
    @SubscribeEvent
    public static void beforeOverlay(RenderGuiOverlayEvent.Pre event) {
        // Upstream keeps the vanilla/ShoulderSurfing crosshair visible and adds
        // its own impact frame; this class intentionally does not cancel it.
    }
    private GunCrosshairEvents() { }
}
