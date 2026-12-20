package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

/**
 * Renders the stowed heavy cannon ({@code fortress_back}, {@code silent_storm_back},
 * or {@code veritas_back}) attached to the player's torso using the shared
 * {@code fortress_back.animation.json} Molang sway controller.
 */
public final class FortressBackGeoRenderer
		extends GeoObjectRenderer<FortressBackAnimatable> {
	private static final ResourceLocation ANIMATION_ID =
			TkGun.id("animations/entity/fortress_back.animation.json");
	private static final ResourceLocation FORTRESS_GUN_ID = TkGun.id("bowgun");
	private static final ResourceLocation SILENT_STORM_ID =
			TkGun.id("abyssal_ancient_cannon");
	private static final ResourceLocation VERITAS_ID =
			TkGun.id("veritas_et_justitia");

	private static FortressBackGeoRenderer fortressInstance;
	private static FortressBackGeoRenderer silentStormInstance;
	private static FortressBackGeoRenderer veritasInstance;

	private final ResourceLocation textureId;

	private FortressBackGeoRenderer(ResourceLocation modelId, ResourceLocation textureId) {
		super(new GeoModel<>() {
			@Override
			public ResourceLocation getModelResource(FortressBackAnimatable animatable) {
				return modelId;
			}

			@Override
			public ResourceLocation getTextureResource(FortressBackAnimatable animatable) {
				return textureId;
			}

			@Override
			public ResourceLocation getAnimationResource(FortressBackAnimatable animatable) {
				return ANIMATION_ID;
			}
		});
		this.textureId = textureId;
	}

	private static FortressBackGeoRenderer forGunId(ResourceLocation gunId) {
		if (SILENT_STORM_ID.equals(gunId)) {
			if (silentStormInstance == null) {
				silentStormInstance = new FortressBackGeoRenderer(
						TkGun.id("geo/entity/silent_storm_back.geo.json"),
						TkGun.id("textures/entity/silent_storm_back.png"));
			}
			return silentStormInstance;
		}
		if (VERITAS_ID.equals(gunId)) {
			if (veritasInstance == null) {
				veritasInstance = new FortressBackGeoRenderer(
						TkGun.id("geo/entity/veritas_back.geo.json"),
						TkGun.id("textures/entity/veritas_back.png"));
			}
			return veritasInstance;
		}
		if (fortressInstance == null) {
			fortressInstance = new FortressBackGeoRenderer(
					TkGun.id("geo/entity/fortress_back.geo.json"),
					TkGun.id("textures/entity/fortress_back.png"));
		}
		return fortressInstance;
	}

	/**
	 * True when the player has any of the 3 heavy cannons in the offhand slot
	 * and is NOT actively holding it in heavy-gun stance.
	 */
	public static boolean shouldRenderStowedFortress(Player player) {
		if (player == null || player.isInvisible()
				|| TkGun.isHeavyGunActive(player)) {
			return false;
		}
		ItemStack offhand = player.getOffhandItem();
		if (!TkGun.isHeavyCannon(offhand)) {
			return false;
		}
		ResourceLocation gunId = TkGun.definition(offhand).id();
		return FORTRESS_GUN_ID.equals(gunId)
				|| SILENT_STORM_ID.equals(gunId)
				|| VERITAS_ID.equals(gunId);
	}

	public static void renderAttached(Player player,
									  PoseStack matrices,
									  MultiBufferSource consumers,
									  int light,
									  float tickDelta,
									  double chestCompYDeg,
									  double chestCompZDeg) {
		ItemStack offhand = player.getOffhandItem();
		ResourceLocation gunId = TkGun.definition(offhand).id();
		FortressBackGeoRenderer renderer = forGunId(gunId);
		FortressBackAnimatable animatable =
				FortressBackAnimatable.forPlayer(player);
		animatable.updateMotion(player, gunId, chestCompYDeg, chestCompZDeg);
		RenderType layer = RenderType.entityCutoutNoCull(renderer.textureId);
		TkGunMolang.setActiveBack(animatable);
		try {
			renderer.render(matrices, animatable, consumers, layer,
					null, light);
		} finally {
			TkGunMolang.clearActiveBack();
		}
	}

	@Override
	public void preRender(PoseStack poseStack,
						  FortressBackAnimatable animatable,
						  BakedGeoModel model,
						  MultiBufferSource bufferSource,
						  VertexConsumer buffer,
						  boolean isReRender,
						  float partialTick,
						  int packedLight,
						  int packedOverlay,
						  float red, float green, float blue, float alpha) {
		this.objectRenderTranslations =
				new Matrix4f(poseStack.last().pose());
		scaleModelForRender(this.scaleWidth, this.scaleHeight,
				poseStack, animatable, model, isReRender,
				partialTick, packedLight, packedOverlay);
	}
}
