package com.mechaniciancombat.item;

import com.mechaniciancombat.CombatRollHook;
import com.mechaniciancombat.TkGun;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Adds live key-binding instructions to weapon tooltips. */
final class WeaponControlTooltips {
	static void addWeaponControls(List<Component> tooltip, ItemStack stack) {
		tooltip.add(Component.translatable(
				"tooltip.tkgun.controls.header")
				.withStyle(ChatFormatting.GOLD));
		boolean kineticSword = TkGun.isKineticSword(stack);
		String id = net.minecraftforge.registries.ForgeRegistries.ITEMS
				.getKey(stack.getItem()).getPath();
		add(tooltip, "key.attack", kineticSword
				? "tooltip.tkgun.controls.attack_melee"
				: "tooltip.tkgun.controls.fire");
		add(tooltip, "key.use", kineticSword
				? "tooltip.tkgun.controls.special_melee"
				: "tooltip.tkgun.controls.aim");
		if (!kineticSword) {
			add(tooltip, "key.sneak", "tooltip.tkgun.controls.focus");
			add(tooltip, "key.swapOffhand",
					"tooltip.tkgun.controls.reload");
		}
		if (id.equals("abyssal_ancient_cannon") || id.equals("bowgun")
				|| kineticSword) {
			add(tooltip, "key.jump",
					"tooltip.tkgun.controls.skill_jump");
		}
		add(tooltip, "key.sprint",
				"tooltip.tkgun.controls.anchor");
		add(tooltip, CombatRollHook.isInstalled()
						? "keybinds.combat_roll.roll"
						: "key.tkgun.roll",
				"tooltip.tkgun.controls.dodge");
		add(tooltip, "key.tkgun.backpack_action",
				"tooltip.tkgun.controls.backpack");
		if (!kineticSword) {
			add(tooltip, "key.tkgun.ammo_ui",
					"tooltip.tkgun.controls.ammo_ring");
		}
	}

	static void addHunterSpearControls(List<Component> tooltip) {
		tooltip.add(Component.translatable(
				"tooltip.tkgun.controls.header")
				.withStyle(ChatFormatting.GOLD));
		add(tooltip, "key.use",
				"tooltip.tkgun.controls.hunter_deploy");
		add(tooltip, "key.use",
				"tooltip.tkgun.controls.hunter_recover");
	}

	private static void add(List<Component> tooltip, String key,
			String action) {
		tooltip.add(Component.literal("• ")
				.withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.keybind(key).withStyle(ChatFormatting.GOLD))
				.append(Component.literal(" ").withStyle(ChatFormatting.GRAY))
				.append(Component.translatable(action)
						.withStyle(ChatFormatting.GRAY)));
	}

	private WeaponControlTooltips() {
	}
}
