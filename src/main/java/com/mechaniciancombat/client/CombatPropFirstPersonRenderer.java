package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.CombatPropFpaItem;
import com.mechaniciancombat.item.CombatPropFpaRenderState;
import com.mechaniciancombat.registry.ModRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.Set;

/** Camera-space renderer for hunter-anchor and backpack-turret first-person props. */
public final class CombatPropFirstPersonRenderer
		extends GeoItemRenderer<CombatPropFpaItem> {
	private static final float CAMERA_HEAD_HEIGHT = 24.0F / 16.0F;
	private static CombatPropFirstPersonRenderer hunterAnchor;
	private static CombatPropFirstPersonRenderer portableTurret;
	private static CombatPropFirstPersonRenderer autoTurret;

	private final String assetName;
	private final String visibleBone;
	private final Set<String> hiddenBones;
	private LocalPlayer activePlayer;
	private double seconds;
	private String animationName;
	private CombatPropFpaRenderState.Mode lastMode =
			CombatPropFpaRenderState.Mode.NONE;
	private long lastStartedAt = -1L;

	private CombatPropFirstPersonRenderer(CombatPropFpaItem item,
			String assetName, String visibleBone, Set<String> hiddenBones) {
		super(new CombatPropFpaGeoModel(assetName));
		this.animatable = item;
		this.assetName = assetName;
		this.visibleBone = visibleBone;
		this.hiddenBones = hiddenBones;
	}

	public static boolean renderHunterAnchor(LocalPlayer player,
			float tickDelta, PoseStack matrices,
			MultiBufferSource.BufferSource consumers, int light) {
		if (!(ModRegistries.HUNTER_ANCHOR_FPA_MODEL.get()
				instanceof CombatPropFpaItem item)
				|| !HunterSpearSkillClientState.isActive(player.getId())) {
			return false;
		}
		if (hunterAnchor == null) {
			hunterAnchor = new CombatPropFirstPersonRenderer(
					item, "hunter_anchor_fpa", "spear",
					Set.of("body", "flag", "chest", "head",
							"arm_left", "arm_right",
							"leg_right", "leg_left"));
		}
		hunterAnchor.renderProp(item, player, tickDelta, matrices, consumers,
				light, CombatPropFpaRenderState.Mode.HUNTER_ANCHOR, "fpa",
				HunterSpearSkillClientState.animationSeconds(
						player.getId(), player.level().getGameTime(), tickDelta),
				HunterSpearSkillClientState.startedAt(player.getId()));
		return true;
	}

	public static boolean renderTurret(LocalPlayer player,
			float tickDelta, PoseStack matrices,
			MultiBufferSource.BufferSource consumers, int light) {
		CombatPropFpaClientState.Prop prop =
				CombatPropFpaClientState.prop(player.getId());
		if (prop == CombatPropFpaClientState.Prop.NONE
				|| prop == CombatPropFpaClientState.Prop.HUNTER_ANCHOR
				|| !CombatBackpackClientState.turretActivated(player.getId())) {
			return false;
		}
		CombatPropFpaRenderState.Mode mode =
				CombatPropFpaClientState.turretMode(player.getId());
		String animation = switch (mode) {
			case AIM -> "aim";
			case CD -> "CD";
			default -> "ready";
		};
		if (prop == CombatPropFpaClientState.Prop.PORTABLE_TURRET) {
			if (!(ModRegistries.PORTABLE_TURRET_FPA_MODEL.get()
					instanceof CombatPropFpaItem item)) {
				return false;
			}
			if (portableTurret == null) {
				portableTurret = new CombatPropFirstPersonRenderer(
						item, "portable_turret_fpa", "C3",
						Set.of("body", "chest", "head", "arm_left",
								"arm_right", "leg_right", "leg_left"));
			}
			portableTurret.renderProp(item, player, tickDelta, matrices,
					consumers, light, mode, animation,
					CombatPropFpaClientState.turretSeconds(
							player.getId(), tickDelta),
					CombatPropFpaClientState.turretStartedAt(player.getId()));
			return true;
		}
		if (!(ModRegistries.AUTO_TURRET_FPA_MODEL.get()
				instanceof CombatPropFpaItem item)) {
			return false;
		}
		if (autoTurret == null) {
			autoTurret = new CombatPropFirstPersonRenderer(
					item, "auto_turret_fpa", "C3",
					Set.of("body", "chest", "head", "arm_left",
							"arm_right", "leg_right", "leg_left"));
		}
		autoTurret.renderProp(item, player, tickDelta, matrices, consumers,
				light, mode, animation,
				CombatPropFpaClientState.turretSeconds(
						player.getId(), tickDelta),
				CombatPropFpaClientState.turretStartedAt(player.getId()));
		return true;
	}

	private void renderProp(CombatPropFpaItem item, LocalPlayer player,
			float tickDelta, PoseStack matrices,
			MultiBufferSource.BufferSource consumers, int light,
			CombatPropFpaRenderState.Mode mode, String animation,
			double animationSeconds, long startedAt) {
		ItemStack stack = new ItemStack(item);
		currentItemStack = stack;
		if (mode != lastMode || startedAt != lastStartedAt) {
			lastMode = mode;
			lastStartedAt = startedAt;
			TkGun.LOGGER.info(
					"[mechaniciancombat] {} FPA mode={} phase={} seconds={} player={}",
					assetName, mode,
					CombatBackpackClientState.statusPhase(player.getId()),
					animationSeconds, player.getName().getString());
			var manager = item.getAnimatableInstanceCache()
					.getManagerForId(getInstanceId(item));
			var controller = manager.getAnimationControllers().get("fpa");
			if (controller != null) {
				controller.forceAnimationReset();
			}
			manager.clearSnapshotCache();
		}
		CombatPropFpaRenderState.set(mode);
		activePlayer = player;
		seconds = animationSeconds;
		animationName = animation;
		try {
			renderByItem(stack, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
					matrices, consumers, light, OverlayTexture.NO_OVERLAY);
			consumers.endBatch();
		} finally {
			activePlayer = null;
			CombatPropFpaRenderState.set(CombatPropFpaRenderState.Mode.NONE);
		}
	}

	@Override
	public void preRender(PoseStack poseStack, CombatPropFpaItem animatable,
			BakedGeoModel model, MultiBufferSource bufferSource,
			VertexConsumer buffer, boolean isReRender, float partialTick,
			int packedLight, int packedOverlay, float red, float green,
			float blue, float alpha) {
		itemRenderTranslations =
				new Matrix4f(poseStack.last().pose());
		scaleModelForRender(scaleWidth, scaleHeight, poseStack, animatable,
				model, isReRender, partialTick, packedLight, packedOverlay);
		poseStack.translate(0.0F, -CAMERA_HEAD_HEIGHT, 0.0F);
	}

	@Override
	public void renderRecursively(PoseStack poseStack,
			CombatPropFpaItem animatable, GeoBone bone,
			RenderType renderType, MultiBufferSource bufferSource,
			VertexConsumer buffer, boolean isReRender, float partialTick,
			int packedLight, int packedOverlay, float red, float green,
			float blue, float alpha) {
		if (activePlayer != null) {
			CombatPropHeldPose.apply(bone, seconds, assetName, animationName);
		}
		super.renderRecursively(poseStack, animatable, bone, renderType,
				bufferSource, buffer, isReRender, partialTick,
				LightTexture.FULL_BRIGHT, packedOverlay,
				red, green, blue, alpha);
	}

	@Override
	public void renderCubesOfBone(PoseStack poseStack, GeoBone bone,
			VertexConsumer buffer, int packedLight, int packedOverlay,
			float red, float green, float blue, float alpha) {
		if (visibleBone.equals(bone.getName())
				|| !hiddenBones.contains(bone.getName())
						&& bone.getCubes().isEmpty()) {
			super.renderCubesOfBone(poseStack, bone, buffer, packedLight,
					packedOverlay, red, green, blue, alpha);
		}
	}
}
