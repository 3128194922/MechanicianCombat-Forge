package net.fabricmc.fabric.api.client.rendering.v1;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public interface ArmorRenderer {
	List<ArmorRenderer> RENDERERS = new CopyOnWriteArrayList<>();
	Map<Item, ArmorRenderer> BY_ITEM = new IdentityHashMap<>();

	void render(PoseStack matrices, MultiBufferSource consumers,
			ItemStack stack, LivingEntity entity, EquipmentSlot slot,
			int light, HumanoidModel<LivingEntity> baseModel);

	static void register(ArmorRenderer renderer, Item... items) {
		RENDERERS.add(renderer);
		for (Item item : items) {
			BY_ITEM.put(item, renderer);
		}
	}
}
