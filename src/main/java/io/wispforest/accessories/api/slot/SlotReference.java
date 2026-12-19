package io.wispforest.accessories.api.slot;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

public final class SlotReference {
	private final LivingEntity entity;
	private final String identifier;
	private final int index;
	private final IDynamicStackHandler handler;

	public SlotReference(LivingEntity entity, String identifier, int index) {
		this(entity, identifier, index, resolveHandler(entity, identifier));
	}

	public SlotReference(LivingEntity entity, String identifier, int index,
			IDynamicStackHandler handler) {
		this.entity = entity;
		this.identifier = identifier;
		this.index = index;
		this.handler = handler;
	}

	private static IDynamicStackHandler resolveHandler(LivingEntity entity,
			String identifier) {
		if (entity == null || identifier == null) {
			return null;
		}
		return CuriosApi.getCuriosInventory(entity).resolve()
				.flatMap(inventory -> inventory.getStacksHandler(identifier))
				.map(stacks -> stacks.getStacks())
				.orElse(null);
	}

	public LivingEntity entity() {
		return entity;
	}

	public String identifier() {
		return identifier;
	}

	public int index() {
		return index;
	}

	public IDynamicStackHandler handler() {
		return handler;
	}

	public boolean set(ItemStack stack) {
		if (handler == null || index < 0 || index >= handler.getSlots()) {
			return false;
		}
		handler.setStackInSlot(index, stack == null ? ItemStack.EMPTY : stack);
		return true;
	}

	public SlotReference slotContainer() {
		return this;
	}

	public void markChanged(boolean sync) {
		if (entity == null || identifier == null) {
			return;
		}
		CuriosApi.getCuriosInventory(entity).resolve()
				.flatMap(inventory -> inventory.getStacksHandler(identifier))
				.ifPresent(handler -> handler.update());
	}
}
