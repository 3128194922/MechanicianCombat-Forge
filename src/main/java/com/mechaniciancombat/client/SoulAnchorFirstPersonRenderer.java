package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.item.SoulAnchorFpaItem;
import com.mechaniciancombat.item.SoulAnchorFpaRenderState;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.HashSet;
import java.util.Set;

/** Camera-space first-person model for Soul Anchor ready and throw phases. */
public final class SoulAnchorFirstPersonRenderer
		extends GeoItemRenderer<SoulAnchorFpaItem> {
	private static final float CAMERA_HEAD_HEIGHT = 24.0F / 16.0F;
	private static SoulAnchorFirstPersonRenderer instance;
	private static SoulAnchorFpaRenderState.Mode lastMode =
			SoulAnchorFpaRenderState.Mode.NONE;
	private static LocalPlayer activePlayer;
	private static double seconds;
	private static boolean throwing;
	private static long lastLoggedModeStartedAt = -1L;
	private static long lastBoneLogAt = -1L;
	private static long tracedStartedAt = -1L;
	private static final Set<String> TRACED_BONES = new HashSet<>();

	private SoulAnchorFirstPersonRenderer(SoulAnchorFpaItem item) {
		super(new SoulAnchorFpaGeoModel());
		this.animatable = item;
	}

	public static void render(LocalPlayer player, float tickDelta,
			PoseStack matrices, MultiBufferSource consumers, int light) {
		if (!(TkGunServer.SOUL_ANCHOR_FPA_MODEL
				instanceof SoulAnchorFpaItem item)) {
			return;
		}
		if (instance == null) {
			instance = new SoulAnchorFirstPersonRenderer(item);
		}
		ItemStack stack = new ItemStack(item);
		instance.currentItemStack = stack;
		SoulAnchorFpaRenderState.Mode mode =
				SoulAnchorSkillClientState.ready(player.getId())
						? SoulAnchorFpaRenderState.Mode.READY
						: SoulAnchorFpaRenderState.Mode.THROW;
		SoulAnchorFpaRenderState.set(mode);
		if (mode != lastMode) {
			lastMode = mode;
			var manager = item.getAnimatableInstanceCache()
					.getManagerForId(instance.getInstanceId(item));
			var controller = manager.getAnimationControllers().get("anchor");
			if (controller != null) {
				controller.forceAnimationReset();
			}
			manager.clearSnapshotCache();
		}
		activePlayer = player;
		seconds = SoulAnchorSkillClientState.firstPersonSeconds(
				player.getId(), tickDelta);
		throwing =
				SoulAnchorSkillClientState.firstPersonThrowing(player.getId());
		long startedAt = SoulAnchorSkillClientState.startedAt(player.getId());
		if (startedAt != lastLoggedModeStartedAt) {
			lastLoggedModeStartedAt = startedAt;
			tracedStartedAt = startedAt;
			TRACED_BONES.clear();
			TkGun.LOGGER.info(
					"[mechaniciancombat] Soul Anchor FPA mode={} seconds={} item={}",
					mode, seconds, item);
		}
		try {
			instance.renderByItem(stack,
					ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
					matrices, consumers, light, OverlayTexture.NO_OVERLAY);
			if (consumers instanceof MultiBufferSource.BufferSource immediate) {
				immediate.endBatch();
			}
		} finally {
			activePlayer = null;
			SoulAnchorFpaRenderState.set(
					SoulAnchorFpaRenderState.Mode.NONE);
		}
	}

	@Override
	public void preRender(PoseStack matrices, SoulAnchorFpaItem animatable,
			BakedGeoModel model, MultiBufferSource consumers,
			VertexConsumer buffer, boolean isReRender, float tickDelta,
			int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		itemRenderTranslations =
				new Matrix4f(matrices.last().pose());
		scaleModelForRender(scaleWidth, scaleHeight, matrices, animatable,
				model, isReRender, tickDelta, packedLight, packedOverlay);
		matrices.translate(0.0F, -CAMERA_HEAD_HEIGHT, 0.0F);
	}

	@Override
	public void renderRecursively(PoseStack matrices,
			SoulAnchorFpaItem animatable, GeoBone bone, RenderType renderType,
			MultiBufferSource consumers, VertexConsumer buffer,
			boolean isReRender, float tickDelta, int packedLight,
			int packedOverlay, float red, float green, float blue, float alpha) {
		if (activePlayer != null) {
			if (tracedStartedAt == SoulAnchorSkillClientState
					.startedAt(activePlayer.getId())
					&& TRACED_BONES.add(bone.getName())) {
				TkGun.LOGGER.info(
						"[mechaniciancombat] Soul Anchor FPA traversal bone='{}' cubes={}",
						bone.getName(), bone.getCubes().size());
			}
			WarBannerHeldPose.applyAnchorFirstPerson(
					bone, seconds, throwing);
			long now = activePlayer.level().getGameTime();
			if ("anchor".equals(bone.getName())
					&& now - lastBoneLogAt >= 10L) {
				lastBoneLogAt = now;
				TkGun.LOGGER.info(
						"[mechaniciancombat] Soul Anchor FPA bone pos=({}, {}, {}) rot=({}, {}, {}) scale=({}, {}, {})",
						bone.getPosX(), bone.getPosY(), bone.getPosZ(),
						bone.getRotX(), bone.getRotY(), bone.getRotZ(),
						bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
			}
		}
		super.renderRecursively(matrices, animatable, bone, renderType,
				consumers, buffer, isReRender, tickDelta,
				LightTexture.FULL_BRIGHT,
				packedOverlay, red, green, blue, alpha);
	}

	@Override
	public void renderCubesOfBone(PoseStack matrices, GeoBone bone,
			VertexConsumer buffer, int packedLight, int packedOverlay,
			float red, float green, float blue, float alpha) {
		if ("anchor".equals(bone.getName())) {
			super.renderCubesOfBone(
					matrices, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha);
		}
	}
}
