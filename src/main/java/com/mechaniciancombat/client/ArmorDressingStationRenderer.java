package com.mechaniciancombat.client;

import com.mechaniciancombat.block.ArmorDressingStationBlock;
import com.mechaniciancombat.block.ArmorDressingStationBlockEntity;
import com.mechaniciancombat.item.ArmorPartItem;
import com.mechaniciancombat.item.ArmorUpgradeData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.Direction;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class ArmorDressingStationRenderer
		extends GeoBlockRenderer<ArmorDressingStationBlockEntity> {
	private boolean hideLeftArmForShield;
	private boolean hideLowerBootsForThruster;
	private boolean renderingLegArmorBone;

	public ArmorDressingStationRenderer() {
		super(new ArmorDressingStationGeoModel());
		addRenderLayer(new ArmorDressingHeadSkinLayer(this));
		addRenderLayer(new ArmorDressingStationEquipmentLayer(this));
	}

	@Override
	protected Direction getFacing(ArmorDressingStationBlockEntity animatable) {
		var state = animatable.getBlockState();
		return state.hasProperty(ArmorDressingStationBlock.FACING)
				? state.getValue(ArmorDressingStationBlock.FACING)
				: Direction.NORTH;
	}

	@Override
	public void renderRecursively(PoseStack matrices,
			ArmorDressingStationBlockEntity animatable, GeoBone bone,
			RenderType renderType, MultiBufferSource consumers,
			VertexConsumer buffer, boolean isReRender, float tickDelta,
			int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
		ArmorDressingStationBlockEntity.Phase phase = animatable.phase();
		if (bone.getParent() == null) {
			ArmorStationCreateAnimationRuntime.applyStationRoot(
					animatable, bone, tickDelta);
		}
		String boneName = bone.getName();
		if ("body".equals(boneName)) {
			var player = ArmorDressingClientState.playerAt(
					animatable.getBlockPos());
			boolean mounted = player != null
					&& ArmorDressingClientState.mountedStationPos(
							player.getId()) != null;
			boolean handoff = ArmorDressingClientState
					.dressingHandoffActive(animatable.getBlockPos());
			boolean showPlayer = phase == ArmorDressingStationBlockEntity.Phase.DRESSING
					|| phase == ArmorDressingStationBlockEntity.Phase.ACTIVE
							&& (mounted || handoff);
			float scale = showPlayer ? 1.0F : 0.0F;
			bone.setScaleX(scale);
			bone.setScaleY(scale);
			bone.setScaleZ(scale);
			if (showPlayer && player != null) {
				boolean hasC2 = ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.C2);
				if (player == Minecraft.getInstance().player) {
					hasC2 = hasC2 || ArmorAbilityClientState.shieldInstalled();
				}
				hideLeftArmForShield = hasC2;
				hideLowerBootsForThruster = ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.F1);
			} else {
				hideLeftArmForShield = false;
				hideLowerBootsForThruster = false;
			}
		}
		if ("\u5de6\u81c2\u88c5\u7532".equals(boneName)) {
			bone.setHidden(hideLeftArmForShield);
		}
		boolean prevLegArmor = renderingLegArmorBone;
		if ("\u5de6\u817f\u88c5\u7532".equals(boneName)
				|| "\u53f3\u817f\u88c5\u7532".equals(boneName)) {
			renderingLegArmorBone = true;
		}
		try {
			ArmorStationHelmetPose.apply(animatable, bone, tickDelta);
			super.renderRecursively(matrices, animatable, bone, renderType,
					consumers, buffer, isReRender, tickDelta, packedLight,
					packedOverlay, red, green, blue, alpha);
		} finally {
			renderingLegArmorBone = prevLegArmor;
		}
	}

	@Override
	public void renderCube(PoseStack matrices, GeoCube cube,
			VertexConsumer buffer, int packedLight, int packedOverlay,
			float red, float green, float blue, float alpha) {
		// When F1 boot thruster is installed, skip the station's lower 6-px
		// base boot cube so boots_thruster.bbmodel replaces it without z-fighting.
		if (renderingLegArmorBone && hideLowerBootsForThruster
				&& cube.size().y >= 5.5D) {
			return;
		}
		super.renderCube(matrices, cube, buffer, packedLight, packedOverlay,
				red, green, blue, alpha);
	}
}
