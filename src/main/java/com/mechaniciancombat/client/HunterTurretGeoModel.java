package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.entity.HunterTurretEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** GeckoLib assets for the fixed hunter turret. */
public final class HunterTurretGeoModel extends GeoModel<HunterTurretEntity> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/entity/hunter_turret.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/hunter_turret.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/entity/hunter_turret.animation.json");

	@Override
	public ResourceLocation getModelResource(HunterTurretEntity animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(HunterTurretEntity animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(HunterTurretEntity animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(HunterTurretEntity animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
