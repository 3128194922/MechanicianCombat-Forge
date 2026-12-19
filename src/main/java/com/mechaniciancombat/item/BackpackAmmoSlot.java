package com.mechaniciancombat.item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.Slot;

/** Player-inventory ammunition slot shown above the occupied offhand. */
public final class BackpackAmmoSlot extends Slot {
	private final Player owner;

	public BackpackAmmoSlot(Container inventory, Player owner, int x, int y) {
		super(inventory, 0, x, y);
		this.owner = owner;
	}

	@Override
	public boolean mayPlace(ItemStack stack) {
		return BackpackAmmoData.storageAccepts(owner, stack);
	}

	@Override
	public boolean mayPickup(Player playerEntity) {
		return BackpackLauncherRules.usesAmmoStorage(owner);
	}

	@Override
	public boolean isActive() {
		return BackpackLauncherRules.usesAmmoStorage(owner);
	}

	@Override
	public boolean isHighlightable() {
		return isActive();
	}

	@Override
	public int getMaxStackSize(ItemStack stack) {
		return BackpackAmmoData.maxStoredCount(owner, stack);
	}
}
