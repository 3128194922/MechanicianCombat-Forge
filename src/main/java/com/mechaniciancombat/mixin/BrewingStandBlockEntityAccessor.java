package com.mechaniciancombat.mixin;

import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BrewingStandBlockEntity.class)
public interface BrewingStandBlockEntityAccessor {
	@Accessor("items")
	NonNullList<ItemStack> mechaniciancombat$getInventory();

	@Accessor("brewTime")
	int mechaniciancombat$getBrewTime();

	@Accessor("brewTime")
	void mechaniciancombat$setBrewTime(int ticks);

	@Accessor("fuel")
	int mechaniciancombat$getFuel();

	@Accessor("fuel")
	void mechaniciancombat$setFuel(int fuel);
}
