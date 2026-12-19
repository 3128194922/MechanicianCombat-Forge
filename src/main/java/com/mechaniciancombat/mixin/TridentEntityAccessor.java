package com.mechaniciancombat.mixin;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 让自定义熔铁弩矢实体能初始化三叉戟的忠诚/附魔光效数据。 */
@Mixin(ThrownTrident.class)
public interface TridentEntityAccessor {
	@Accessor("tridentItem")
	ItemStack mechaniciancombat$getTridentItem();

	@Mutable
	@Accessor("tridentItem")
	void mechaniciancombat$setTridentItem(ItemStack stack);

	@Accessor("ID_LOYALTY")
	static EntityDataAccessor<Byte> mechaniciancombat$getLoyaltyData() {
		throw new AssertionError();
	}

	@Accessor("ID_FOIL")
	static EntityDataAccessor<Boolean> mechaniciancombat$getEnchantedData() {
		throw new AssertionError();
	}

	@Accessor("dealtDamage")
	void mechaniciancombat$setDealtDamage(boolean value);
}
