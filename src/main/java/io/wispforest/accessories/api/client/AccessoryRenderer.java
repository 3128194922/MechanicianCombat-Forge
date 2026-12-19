package io.wispforest.accessories.api.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

public interface AccessoryRenderer {
	<M extends LivingEntity> void render(ItemStack stack,
			SlotReference reference, PoseStack matrices, EntityModel<M> model,
			MultiBufferSource consumers, int light, float limbAngle,
			float limbDistance, float tickDelta, float animationProgress,
			float yHeadRot, float headPitch);

	default boolean shouldRenderInFirstPerson(HumanoidArm arm,
			ItemStack stack, SlotReference reference) {
		return true;
	}
}
