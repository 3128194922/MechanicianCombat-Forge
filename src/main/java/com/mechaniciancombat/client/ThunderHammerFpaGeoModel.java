package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.ThunderHammerFpaItem;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Thunder Hammer rig geometry, texture and animation set. */
public final class ThunderHammerFpaGeoModel
		extends GeoModel<ThunderHammerFpaItem> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/entity/thunder_hammer_rig.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/thunder_hammer.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/entity/thunder_hammer_rig.animation.json");

	@Override
	public ResourceLocation getModelResource(ThunderHammerFpaItem animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(ThunderHammerFpaItem animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(ThunderHammerFpaItem animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(ThunderHammerFpaItem animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
