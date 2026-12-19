package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.KineticSwordFpaItem;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** Reuses the Kinetic Sword rig geometry, texture and animation set. */
public final class KineticSwordFpaGeoModel
		extends GeoModel<KineticSwordFpaItem> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/entity/kinetic_sword_rig.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/kinetic_sword_sword.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/entity/kinetic_sword_rig.animation.json");

	@Override
	public ResourceLocation getModelResource(KineticSwordFpaItem animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(KineticSwordFpaItem animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(KineticSwordFpaItem animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(KineticSwordFpaItem animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
