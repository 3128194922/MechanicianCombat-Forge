package io.wispforest.accessories.api;

import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

public final class AccessoriesContainer {
	private final String identifier;
	private final ICurioStacksHandler delegate;

	AccessoriesContainer(String identifier, ICurioStacksHandler delegate) {
		this.identifier = identifier;
		this.delegate = delegate;
	}

	public String identifier() {
		return identifier;
	}

	public int getSize() {
		return delegate.getStacks().getSlots();
	}

	public AccessoriesInventory getAccessories() {
		return new AccessoriesInventory(delegate.getStacks());
	}

	public void markChanged() {
	}

	public void markChanged(boolean ignored) {
	}

	public static final class AccessoriesInventory {
		private final IDynamicStackHandler delegate;

		private AccessoriesInventory(IDynamicStackHandler delegate) {
			this.delegate = delegate;
		}

		public int getSize() {
			return delegate.getSlots();
		}

		public int getSlots() {
			return delegate.getSlots();
		}

		public ItemStack getItem(int slot) {
			return delegate.getStackInSlot(slot);
		}

		public void setItem(int slot, ItemStack stack) {
			delegate.setStackInSlot(slot, stack == null ? ItemStack.EMPTY : stack);
		}
	}
}
