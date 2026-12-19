package com.mechaniciancombat.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Shared temporary backpack inventory surface for workstation blocks. */
public interface BackpackWorkstationStorage {
	int BACKPACK_SLOT = 0;
	int PART_SLOT_START = 1;
	int PART_SLOT_COUNT = 4;
	int SIZE = PART_SLOT_START + PART_SLOT_COUNT;

	SimpleContainer backpackInventory();

	default void dropBackpackInventory(Level level, BlockPos pos) {
		if (level.isClientSide) {
			return;
		}
		SimpleContainer inventory = backpackInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty()) {
				net.minecraft.world.Containers.dropItemStack(level,
						pos.getX() + 0.5D, pos.getY() + 0.5D,
						pos.getZ() + 0.5D, stack);
			}
		}
		inventory.clearContent();
	}
}
