package com.mechaniciancombat.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.List;

/** 弩炮的弹药：熔铁弩矢。和枪击/栓声/空弹仓配套 —— 没有它就走空弹仓音提示。 */
public class BoltItem extends Item {
	public BoltItem(Properties settings) {
		super(settings);
	}

	@Override
	public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level context, List<Component> tooltip, TooltipFlag type) {
		super.appendHoverText(stack, context, tooltip, type);
		String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		String damageKey = switch (path) {
			case "bolt" -> "tooltip.mechaniciancombat.bolt.damage";
			case "explosive_bolt" -> "tooltip.mechaniciancombat.explosive_bolt.damage";
			case "cutting_bolt" -> "tooltip.mechaniciancombat.cutting_bolt.damage";
			case "sculk_bolt" -> "tooltip.mechaniciancombat.sculk_bolt.damage";
			case "rose_quartz_bolt" -> "tooltip.mechaniciancombat.rose_quartz_bolt.damage";
			case "armor_piercing_bolt" -> "tooltip.mechaniciancombat.armor_piercing_bolt.damage";
			default -> "tooltip.mechaniciancombat.basic.damage";
		};
		String effectKey = switch (path) {
			case "bolt" -> "tooltip.mechaniciancombat.bolt.effect";
			case "explosive_bolt" -> "tooltip.mechaniciancombat.explosive_bolt.effect";
			case "cutting_bolt" -> "tooltip.mechaniciancombat.cutting_bolt.effect";
			case "sculk_bolt" -> "tooltip.mechaniciancombat.sculk_bolt.effect";
			case "rose_quartz_bolt" -> "tooltip.mechaniciancombat.rose_quartz_bolt.effect";
			case "armor_piercing_bolt" -> "tooltip.mechaniciancombat.armor_piercing_bolt.effect";
			default -> "tooltip.mechaniciancombat.basic.effect";
		};
		BulletTooltips.addDamage(tooltip, damageKey);
		BulletTooltips.addEffect(tooltip, effectKey);
	}
}
