package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.entity.ArmorDressingPerformerEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class ArmorDressingPerformerGeoModel
		extends GeoModel<ArmorDressingPerformerEntity> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/block/armor_dressing_station.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/block/armor_dressing_station.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/block/armor_dressing_station.animation.json");

	@Override
	public ResourceLocation getModelResource(ArmorDressingPerformerEntity animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(ArmorDressingPerformerEntity animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(ArmorDressingPerformerEntity animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(ArmorDressingPerformerEntity animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
