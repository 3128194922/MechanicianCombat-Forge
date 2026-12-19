package com.mechaniciancombat.mixin;

import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(ItemCooldowns.class)
public interface ItemCooldownManagerAccessor {
	@Accessor("cooldowns")
	Map<Item, ?> mechaniciancombat$entries();

	@Accessor("tickCount")
	int mechaniciancombat$tick();
}
