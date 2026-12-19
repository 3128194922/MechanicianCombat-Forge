package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.ThunderHammerFpaItem;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** 雷锤第一人称几何、贴图与动画。 */
public final class ThunderHammerFpaGeoModel extends GeoModel<ThunderHammerFpaItem> {
	private static final ResourceLocation MODEL = TkGun.id("geo/entity/thunder_hammer_rig.geo.json");
	private static final ResourceLocation TEXTURE = TkGun.id("textures/entity/thunder_hammer.png");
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
}
