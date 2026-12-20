package io.wispforest.accessories.api;

import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public class AccessoryItem extends Item implements ICurioItem {
	public AccessoryItem(Properties properties) {
		super(properties);
	}

	public void onEquip(ItemStack stack, SlotReference reference) {
	}

	public void onUnequip(ItemStack stack, SlotReference reference) {
	}

	public boolean canEquip(ItemStack stack, SlotReference reference) {
		return true;
	}

	public boolean canUnequip(ItemStack stack, SlotReference reference) {
		return true;
	}

	public boolean canEquipFromUse(ItemStack stack) {
		return true;
	}

	private static SlotReference reference(SlotContext context) {
		return new SlotReference(context.entity(), context.identifier(),
				context.index());
	}

	@Override
	public void onEquip(SlotContext context, ItemStack previous,
			ItemStack stack) {
		onEquip(stack, reference(context));
	}

	@Override
	public void onUnequip(SlotContext context, ItemStack newStack,
			ItemStack stack) {
		onUnequip(stack, reference(context));
	}

	@Override
	public boolean canEquip(SlotContext context, ItemStack stack) {
		return canEquip(stack, reference(context));
	}

	@Override
	public boolean canUnequip(SlotContext context, ItemStack stack) {
		return canUnequip(stack, reference(context));
	}

	@Override
	public boolean canEquipFromUse(SlotContext context, ItemStack stack) {
		return canEquipFromUse(stack);
	}
}
