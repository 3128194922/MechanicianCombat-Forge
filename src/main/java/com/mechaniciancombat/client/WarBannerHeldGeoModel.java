package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.BackpackPartItem;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;

/** Player-rig model containing only the banner held during flag_skill. */
public final class WarBannerHeldGeoModel
		extends GeoModel<BackpackPartItem> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/entity/war_banner_held.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/war_banner_held.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/entity/war_banner_held.animation.json");
	private BakedGeoModel isolatedModel;
	private BakedGeoModel isolatedSource;

	@Override
	public BakedGeoModel getBakedModel(ResourceLocation location) {
		BakedGeoModel source = super.getBakedModel(location);
		if (isolatedModel == null || isolatedSource != source) {
			isolatedSource = source;
			isolatedModel = com.mechaniciancombat.client.rig.GeoModelIsolation
					.copy(source);
		}
		getAnimationProcessor().setActiveModel(isolatedModel);
		return isolatedModel;
	}

	@Override
	public ResourceLocation getModelResource(BackpackPartItem animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(BackpackPartItem animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(BackpackPartItem animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(BackpackPartItem animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
