package com.mechaniciancombat.client;

import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianArmorPiece;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.model.HumanoidModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Draws the authored chest, leg, and boot geometry on vanilla player poses. */
public final class MechanicianArmorRenderer implements ArmorRenderer {
	@Override
	public void render(PoseStack matrices, MultiBufferSource consumers,
					   ItemStack stack, LivingEntity entity, EquipmentSlot slot,
					   int light,
					   HumanoidModel<LivingEntity> baseModel) {
		float limbAngle = entity.walkAnimation.position();
		float limbDistance = entity.walkAnimation.speed();
		float yHeadRot = entity.getYHeadRot() - entity.yBodyRot;
		if (stack.getItem() instanceof MechanicianUndersuitItem) {
			MechanicianArmorGeometry.renderAll(
					MechanicianArmorPiece.UNDERSUIT, matrices, consumers,
					baseModel, light, entity, limbAngle, limbDistance,
					yHeadRot);
			if (MechanicianUndersuitItem.isWearingOuterSet(entity)) {
				HelmetClientState.Pose pose =
						HelmetClientState.pose(entity);
				MechanicianArmorGeometry.renderHelmet(
						matrices, consumers, baseModel, light, entity,
						limbAngle, limbDistance, yHeadRot,
						pose.animation(), pose.seconds());
			}
			return;
		}
		if (!(stack.getItem() instanceof MechanicianArmorItem item)) {
			return;
		}
		switch (item.piece()) {
			case CHESTPLATE -> MechanicianArmorGeometry.render(
					item.piece(), stack, matrices, consumers, baseModel, light, entity,
					limbAngle, limbDistance, yHeadRot,
					MechanicianArmorGeometry.Part.BODY,
					MechanicianArmorGeometry.Part.RIGHT_ARM,
					MechanicianArmorGeometry.Part.LEFT_ARM);
			case HELMET -> {
			}
			case LEGGINGS, BOOTS -> MechanicianArmorGeometry.render(
					item.piece(), stack, matrices, consumers, baseModel, light, entity,
					limbAngle, limbDistance, yHeadRot,
					MechanicianArmorGeometry.Part.RIGHT_LEG,
					MechanicianArmorGeometry.Part.LEFT_LEG);
			default -> {
			}
		}
	}
}
