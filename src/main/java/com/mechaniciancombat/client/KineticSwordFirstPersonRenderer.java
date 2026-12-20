package com.mechaniciancombat.client;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.item.KineticSwordFpaItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;

import java.util.Set;

/** Camera-space playback of the existing Kinetic Sword clips. */
public final class KineticSwordFirstPersonRenderer
		extends GeoItemRenderer<KineticSwordFpaItem> {
	private static final float CAMERA_HEAD_HEIGHT = 24.0F / 16.0F;
	private static final double FPA_OFFSET_X = 0.28D;
	private static final double FPA_OFFSET_Y = -0.31D;
	private static final double FPA_OFFSET_Z = -0.71D;
	private static final Set<String> SWORD_BONES = Set.of(
			"Great_sword", "B1", "Blade", "C1", "C2");
	private static KineticSwordFirstPersonRenderer instance;
	private static String lastAnimation;
	private static long lastRevision = Long.MIN_VALUE;

	private KineticSwordFirstPersonRenderer(KineticSwordFpaItem item) {
		super(new KineticSwordFpaGeoModel());
		this.animatable = item;
		addRenderLayer(new com.mechaniciancombat.client.rig.KineticSwordEnergyItemLayer(
				this));
		addRenderLayer(
				new com.mechaniciancombat.client.rig.KineticSwordRotateEffectItemLayer(
						this));
	}

	public static void render(LocalPlayer player, float tickDelta,
			PoseStack matrices, MultiBufferSource consumers, int light) {
		if (!(TkGunServer.KINETIC_SWORD_FPA_MODEL
				instanceof KineticSwordFpaItem item)) {
			return;
		}
		if (instance == null) {
			instance = new KineticSwordFirstPersonRenderer(item);
		}
		KineticSwordFirstPersonState.Snapshot snapshot =
				KineticSwordFirstPersonState.resolve(player);
		KineticSwordFirstPersonState.update(snapshot);
		ItemStack stack = new ItemStack(item);
		instance.currentItemStack = stack;
		boolean animationChanged = !snapshot.animation().equals(lastAnimation);
		boolean actionClip = snapshot.animation().startsWith("GS_ATK_")
				|| "GS_run_ATK".equals(snapshot.animation())
				|| snapshot.animation().startsWith("chain_")
				|| "jump".equals(snapshot.animation())
				|| "GS_run_jump".equals(snapshot.animation());
		if (animationChanged
				|| (actionClip && snapshot.revision() != lastRevision)) {
			String prevAnimation = lastAnimation;
			String nextAnimation = snapshot.animation();
			boolean blendRecovery = animationChanged
					&& nextAnimation.endsWith("_back-idle");
			boolean leavingRecoveryToMove = animationChanged
					&& prevAnimation != null
					&& (prevAnimation.endsWith("_back-idle")
							|| "fall_back-idle".equals(prevAnimation)
							|| "run_fall_back-idle".equals(prevAnimation))
					&& (nextAnimation.startsWith("GS_walk_")
							|| "GS_run".equals(nextAnimation)
							|| "idle".equals(nextAnimation));
			boolean keepSnapshot = blendRecovery || leavingRecoveryToMove;
			int blendTicks = leavingRecoveryToMove
					? ("idle".equals(nextAnimation) ? 2 : 4)
					: (blendRecovery ? 1 : 0);
			lastAnimation = nextAnimation;
			lastRevision = snapshot.revision();
			var manager = item.getAnimatableInstanceCache()
					.getManagerForId(instance.getInstanceId(item));
			var controller = manager.getAnimationControllers()
					.get("sword_fpa");
			if (controller != null) {
				controller.transitionLength(blendTicks);
				if (!keepSnapshot) {
					controller.forceAnimationReset();
					KineticSwordFirstPersonState.animationTick(0.0D);
				}
			}
			if (!keepSnapshot) {
				manager.clearSnapshotCache();
			}
		}
		ItemDisplayContext mode =
				player.getMainArm() == HumanoidArm.LEFT
						? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
						: ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
		matrices.pushPose();
		try {
			matrices.translate(FPA_OFFSET_X, FPA_OFFSET_Y, FPA_OFFSET_Z);
			instance.renderByItem(stack, mode, matrices, consumers, light,
					OverlayTexture.NO_OVERLAY);
		} finally {
			matrices.popPose();
		}
		if (consumers instanceof MultiBufferSource.BufferSource immediate) {
			immediate.endBatch();
		}
	}

	@Override
	public void preRender(PoseStack matrices, KineticSwordFpaItem animatable,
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
	public void renderCubesOfBone(PoseStack matrices, GeoBone bone,
			VertexConsumer buffer, int packedLight, int packedOverlay,
			float red, float green, float blue, float alpha) {
		if (SWORD_BONES.contains(bone.getName())) {
			super.renderCubesOfBone(matrices, bone, buffer,
					LightTexture.FULL_BRIGHT,
					packedOverlay, red, green, blue, alpha);
		}
	}

	@Override
	public void renderRecursively(PoseStack matrices,
			KineticSwordFpaItem animatable, GeoBone bone,
			RenderType renderType, MultiBufferSource consumers,
			VertexConsumer buffer, boolean isReRender, float tickDelta,
			int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		if (!isReRender && "effects".equals(bone.getName())
				&& net.minecraft.client.Minecraft.getInstance()
						.player != null) {
			org.joml.Vector3d world = bone.getWorldPosition();
			com.mechaniciancombat.client.rig.BowgunRigRenderer
					.acceptFirstPersonEffectsPosition(
							net.minecraft.client.Minecraft
									.getInstance().player.getId(),
							new net.minecraft.world.phys.Vec3(
									world.x, world.y, world.z));
		}
		if (com.mechaniciancombat.client.rig.KineticSwordEnergyEffect
				.isEnergyBone(bone.getName())
				&& net.minecraft.client.Minecraft.getInstance().player
						!= null) {
			com.mechaniciancombat.client.rig.KineticSwordEnergyEffect.applyVisibility(
					bone, net.minecraft.client.Minecraft
							.getInstance().player,
					KineticSwordFirstPersonState.animationName(), tickDelta);
		}
		com.mechaniciancombat.client.rig.KineticSwordRotateEffect.apply(
				bone, net.minecraft.client.Minecraft.getInstance().player,
				KineticSwordFirstPersonState.animationName(), tickDelta,
				KineticSwordFirstPersonState.animationTick());
		super.renderRecursively(matrices, animatable, bone, renderType,
				consumers, buffer, isReRender, tickDelta,
				LightTexture.FULL_BRIGHT,
				packedOverlay, red, green, blue, alpha);
	}
}
