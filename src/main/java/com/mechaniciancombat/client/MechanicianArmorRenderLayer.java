package com.mechaniciancombat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Executes the upstream Fabric-style armor renderers on Forge's vanilla player renderer. */
public final class MechanicianArmorRenderLayer extends RenderLayer<
		AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final EquipmentSlot[] ARMOR_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST,
			EquipmentSlot.LEGS, EquipmentSlot.FEET
	};

	public MechanicianArmorRenderLayer(
			RenderLayerParent<AbstractClientPlayer,
					PlayerModel<AbstractClientPlayer>> context) {
		super(context);
	}

	@Override
	@SuppressWarnings({"rawtypes", "unchecked"})
	public void render(PoseStack matrices, MultiBufferSource consumers,
			int light, AbstractClientPlayer entity, float limbAngle,
			float limbDistance, float tickDelta, float animationProgress,
			float headYaw, float headPitch) {
		PlayerModel<AbstractClientPlayer> model = getParentModel();
		for (EquipmentSlot slot : ARMOR_SLOTS) {
			ItemStack stack = entity.getItemBySlot(slot);
			ArmorRenderer renderer = ArmorRenderer.BY_ITEM.get(stack.getItem());
			if (renderer == null) {
				continue;
			}
			renderer.render(matrices, consumers, stack, entity, slot, light,
					(HumanoidModel<LivingEntity>) (HumanoidModel) model);
		}
	}
}
