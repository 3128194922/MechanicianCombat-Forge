package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.block.ArmorDressingStationBlockEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class ArmorDressingStationGeoModel
		extends GeoModel<ArmorDressingStationBlockEntity> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/block/armor_dressing_station.geo.json");
	private static final ResourceLocation INACTIVE_MODEL =
			TkGun.id("geo/block/armor_dressing_station_inactive.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/block/armor_dressing_station.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/block/armor_dressing_station.animation.json");

	@Override
	public ResourceLocation getModelResource(ArmorDressingStationBlockEntity animatable) {
		// DRESSING and ACTIVE must share one skeleton. The compact active
		// geometry uses different pivots for 空, 标志 and 改装桌, which makes
		// the authored tail jump when the phase changes.
		return switch (animatable.phase()) {
			case INACTIVE -> INACTIVE_MODEL;
			case DRESSING -> MODEL;
			case ACTIVE -> MODEL;
		};
	}

	@Override
	public ResourceLocation getTextureResource(ArmorDressingStationBlockEntity animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(ArmorDressingStationBlockEntity animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(ArmorDressingStationBlockEntity animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
