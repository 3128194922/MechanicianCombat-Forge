package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.block.ArmorDressingStationBlockEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class ArmorDressingStationGeoModel
		extends GeoModel<ArmorDressingStationBlockEntity> {
	private static final java.util.Set<net.minecraft.core.BlockPos> LOGGED =
			new java.util.HashSet<>();
	private static final ResourceLocation MODEL =
			TkGun.id("geo/block/armor_dressing_station.geo.json");
	private static final ResourceLocation INACTIVE_MODEL =
			TkGun.id("geo/block/armor_dressing_station_inactive.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/block/armor_dressing_station.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/block/armor_dressing_station.animation.json");

	@Override
	public ResourceLocation getModelResource(
			ArmorDressingStationBlockEntity animatable) {
		if (LOGGED.add(animatable.getBlockPos())) {
			com.mechaniciancombat.TkGun.LOGGER.info(
					"[tkgun] 着装台模型请求 pos={} phase={}",
					animatable.getBlockPos(), animatable.phase());
		}
		return animatable.phase()
				== ArmorDressingStationBlockEntity.Phase.INACTIVE
						? INACTIVE_MODEL : MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(
			ArmorDressingStationBlockEntity animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(
			ArmorDressingStationBlockEntity animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(ArmorDressingStationBlockEntity animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
