package com.mechaniciancombat.client.rig;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;

/** Hidden GeckoLib hierarchy used only to evaluate ordinary player poses. */
public final class PlayerLocomotionRigModel extends DefaultedEntityGeoModel<PlayerLocomotionRig> {
    public PlayerLocomotionRigModel() {
        super(TkGun.id("player_locomotion_rig"));
    }

    @Override
    public ResourceLocation getTextureResource(PlayerLocomotionRig animatable,
                                               GeoRenderer<PlayerLocomotionRig> renderer) {
        AbstractClientPlayer player = animatable.player();
        return player.getSkinTextureLocation();
    }
}
