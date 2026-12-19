package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.MechanicianHunterSpearItem;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;

/** Player-rig geometry containing the hunter spear during deployment. */
public final class HunterSpearDeployGeoModel
		extends GeoModel<MechanicianHunterSpearItem> {
	private static final ResourceLocation MODEL =
			TkGun.id("geo/entity/hunter_spear_deploy.geo.json");
	private static final ResourceLocation TEXTURE =
			TkGun.id("textures/entity/hunter_spear_deploy.png");
	private static final ResourceLocation ANIMATION =
			TkGun.id("animations/entity/hunter_spear_deploy.animation.json");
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
	public ResourceLocation getModelResource(MechanicianHunterSpearItem animatable) {
		return MODEL;
	}

	@Override
	public ResourceLocation getTextureResource(MechanicianHunterSpearItem animatable) {
		return TEXTURE;
	}

	@Override
	public ResourceLocation getAnimationResource(MechanicianHunterSpearItem animatable) {
		return ANIMATION;
	}

	@Override
	public RenderType getRenderType(MechanicianHunterSpearItem animatable,
			ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
