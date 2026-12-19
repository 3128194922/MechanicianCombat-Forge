package io.wispforest.accessories.api;

import io.wispforest.accessories.api.slot.SlotEntryReference;
import io.wispforest.accessories.api.slot.SlotReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class AccessoriesCapability {
	private final LivingEntity entity;
	private final ICuriosItemHandler handler;
	private final Map<String, AccessoriesContainer> containers = new LinkedHashMap<>();

	private AccessoriesCapability(LivingEntity entity, ICuriosItemHandler handler) {
		this.entity = entity;
		this.handler = handler;
		for (Map.Entry<String, ICurioStacksHandler> entry :
				handler.getCurios().entrySet()) {
			containers.put(entry.getKey(),
					new AccessoriesContainer(entry.getKey(), entry.getValue()));
		}
	}

	public static Optional<AccessoriesCapability> getOptionally(
			LivingEntity entity) {
		if (entity == null) {
			return Optional.empty();
		}
		return CuriosApi.getCuriosInventory(entity).resolve()
				.map(handler -> new AccessoriesCapability(entity, handler));
	}

	public Map<String, AccessoriesContainer> getContainers() {
		return containers;
	}

	public SlotEntryReference getFirstEquipped(Predicate<ItemStack> predicate) {
		if (predicate == null) {
			return null;
		}
		for (Map.Entry<String, ICurioStacksHandler> entry :
				handler.getCurios().entrySet()) {
			IDynamicStackHandler stacks = entry.getValue().getStacks();
			for (int slot = 0; slot < stacks.getSlots(); slot++) {
				ItemStack stack = stacks.getStackInSlot(slot);
				if (predicate.test(stack)) {
					return new SlotEntryReference(stack,
							new SlotReference(entity, entry.getKey(), slot, stacks));
				}
			}
		}
		return null;
	}
}
