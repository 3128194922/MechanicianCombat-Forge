package net.fabricmc.fabric.api.itemgroup.v1;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class FabricItemGroupEntries {
	private final CreativeModeTab.Output output;

	public FabricItemGroupEntries(CreativeModeTab.Output output) {
		this.output = output;
	}

	public void add(net.minecraft.world.level.ItemLike item) {
		output.accept(item);
	}

	public void add(ItemStack stack) {
		output.accept(stack);
	}
}
