package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.entity.FortressDropPodEntity;
import com.mechaniciancombat.item.FortressCapsuleBindingData;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/** 三种重炮各自的空降仓模型。 */
public final class FortressDropPodGeoModel extends GeoModel<FortressDropPodEntity> {
	private static final ResourceLocation MODEL_FORTRESS =
			TkGun.id("geo/entity/fortress_drop_pod.geo.json");
	private static final ResourceLocation MODEL_STORM =
			TkGun.id("geo/entity/silent_storm_drop_pod.geo.json");
	private static final ResourceLocation MODEL_VERITAS =
			TkGun.id("geo/entity/veritas_drop_pod.geo.json");
	private static final ResourceLocation TEX_FORTRESS =
			TkGun.id("textures/entity/fortress_drop_pod.png");
	private static final ResourceLocation TEX_STORM =
			TkGun.id("textures/entity/silent_storm_drop_pod.png");
	private static final ResourceLocation TEX_VERITAS =
			TkGun.id("textures/entity/veritas_drop_pod.png");
	private static final ResourceLocation ANIM_FORTRESS =
			TkGun.id("animations/entity/fortress_drop_pod.animation.json");
	private static final ResourceLocation ANIM_STORM =
			TkGun.id("animations/entity/silent_storm_drop_pod.animation.json");
	private static final ResourceLocation ANIM_VERITAS =
			TkGun.id("animations/entity/veritas_drop_pod.animation.json");

	@Override
	public ResourceLocation getModelResource(FortressDropPodEntity animatable) {
		return switch (variant(animatable)) {
			case FortressCapsuleBindingData.VARIANT_SILENT_STORM -> MODEL_STORM;
			case FortressCapsuleBindingData.VARIANT_VERITAS -> MODEL_VERITAS;
			default -> MODEL_FORTRESS;
		};
	}

	@Override
	public ResourceLocation getTextureResource(FortressDropPodEntity animatable) {
		return switch (variant(animatable)) {
			case FortressCapsuleBindingData.VARIANT_SILENT_STORM -> TEX_STORM;
			case FortressCapsuleBindingData.VARIANT_VERITAS -> TEX_VERITAS;
			default -> TEX_FORTRESS;
		};
	}

	@Override
	public ResourceLocation getAnimationResource(FortressDropPodEntity animatable) {
		return switch (variant(animatable)) {
			case FortressCapsuleBindingData.VARIANT_SILENT_STORM -> ANIM_STORM;
			case FortressCapsuleBindingData.VARIANT_VERITAS -> ANIM_VERITAS;
			default -> ANIM_FORTRESS;
		};
	}

	private static int variant(FortressDropPodEntity entity) {
		return entity == null ? 0 : entity.gunVariant();
	}
}
