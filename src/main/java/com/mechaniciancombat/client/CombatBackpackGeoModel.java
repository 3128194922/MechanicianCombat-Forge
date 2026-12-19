package com.mechaniciancombat.client;

import com.mechaniciancombat.client.rig.GeoModelIsolation;
import com.mechaniciancombat.item.CombatBackpackItem;
import com.mechaniciancombat.item.ProfessionBackpackVisual;
import com.mechaniciancombat.item.SuitProfessionRegistry;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;

import java.util.Objects;

/**
 * Isolated GeckoLib {@link GeoModel} bound to one profession's
 * {@link ProfessionBackpackVisual.AssetSpec}.
 */
public final class CombatBackpackGeoModel extends GeoModel<CombatBackpackItem> {
	private final ProfessionBackpackVisual.AssetSpec assetSpec;
	private BakedGeoModel isolatedModel;
	private BakedGeoModel isolatedSource;

	public CombatBackpackGeoModel(ProfessionBackpackVisual.AssetSpec assetSpec) {
		this.assetSpec = Objects.requireNonNull(assetSpec, "assetSpec");
	}

	public CombatBackpackGeoModel(boolean banner) {
		this(banner
				? SuitProfessionRegistry.WARDEN_BANNER_BACKPACK_ASSET
				: SuitProfessionRegistry.GUNNER_BACKPACK_ASSET);
	}

	public ProfessionBackpackVisual.AssetSpec assetSpec() {
		return assetSpec;
	}

	@Override
	public BakedGeoModel getBakedModel(ResourceLocation location) {
		BakedGeoModel source = super.getBakedModel(location);
		if (isolatedModel == null || isolatedSource != source) {
			isolatedSource = source;
			isolatedModel = GeoModelIsolation.copy(source);
		}
		getAnimationProcessor().setActiveModel(isolatedModel);
		return isolatedModel;
	}

	@Override
	public ResourceLocation getModelResource(CombatBackpackItem animatable) {
		return assetSpec.modelLocation();
	}

	@Override
	public ResourceLocation getTextureResource(CombatBackpackItem animatable) {
		return assetSpec.textureLocation();
	}

	@Override
	public ResourceLocation getAnimationResource(CombatBackpackItem animatable) {
		return assetSpec.animationLocation();
	}

	@Override
	public RenderType getRenderType(CombatBackpackItem animatable, ResourceLocation texture) {
		return RenderType.entityCutoutNoCull(texture);
	}
}
