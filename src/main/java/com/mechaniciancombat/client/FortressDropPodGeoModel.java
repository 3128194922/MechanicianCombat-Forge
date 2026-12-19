package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.entity.FortressDropPodEntity;
import com.mechaniciancombat.item.FortressCapsuleBindingData;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public final class FortressDropPodGeoModel extends GeoModel<FortressDropPodEntity> {
	private static final ResourceLocation MODEL_FORTRESS =
			TkGun.id("geo/entity/fortress_drop_pod.geo.json");
	private static final ResourceLocation MODEL_SILENT_STORM =
			TkGun.id("geo/entity/silent_storm_drop_pod.geo.json");
	private static final ResourceLocation MODEL_VERITAS =
			TkGun.id("geo/entity/veritas_drop_pod.geo.json");

	private static final ResourceLocation TEXTURE_FORTRESS =
			TkGun.id("textures/entity/fortress_drop_pod.png");
	private static final ResourceLocation TEXTURE_SILENT_STORM =
			TkGun.id("textures/entity/silent_storm_drop_pod.png");
	private static final ResourceLocation TEXTURE_VERITAS =
			TkGun.id("textures/entity/veritas_drop_pod.png");

	private static final ResourceLocation ANIMATION_FORTRESS =
			TkGun.id("animations/entity/fortress_drop_pod.animation.json");
	private static final ResourceLocation ANIMATION_SILENT_STORM =
			TkGun.id("animations/entity/silent_storm_drop_pod.animation.json");
	private static final ResourceLocation ANIMATION_VERITAS =
			TkGun.id("animations/entity/veritas_drop_pod.animation.json");

	@Override
	public ResourceLocation getModelResource(FortressDropPodEntity animatable) {
		int variant = animatable == null ? 0 : animatable.gunVariant();
		if (variant == FortressCapsuleBindingData.VARIANT_SILENT_STORM) {
			return MODEL_SILENT_STORM;
		}
		if (variant == FortressCapsuleBindingData.VARIANT_VERITAS) {
			return MODEL_VERITAS;
		}
		return MODEL_FORTRESS;
	}

	@Override
	public ResourceLocation getTextureResource(FortressDropPodEntity animatable) {
		int variant = animatable == null ? 0 : animatable.gunVariant();
		if (variant == FortressCapsuleBindingData.VARIANT_SILENT_STORM) {
			return TEXTURE_SILENT_STORM;
		}
		if (variant == FortressCapsuleBindingData.VARIANT_VERITAS) {
			return TEXTURE_VERITAS;
		}
		return TEXTURE_FORTRESS;
	}

	@Override
	public ResourceLocation getAnimationResource(FortressDropPodEntity animatable) {
		int variant = animatable == null ? 0 : animatable.gunVariant();
		if (variant == FortressCapsuleBindingData.VARIANT_SILENT_STORM) {
			return ANIMATION_SILENT_STORM;
		}
		if (variant == FortressCapsuleBindingData.VARIANT_VERITAS) {
			return ANIMATION_VERITAS;
		}
		return ANIMATION_FORTRESS;
	}

	@Override
	public RenderType getRenderType(FortressDropPodEntity animatable,
									 ResourceLocation texture) {
		return RenderType.entityTranslucent(texture);
	}
}
