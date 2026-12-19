package com.mechaniciancombat.item;

import com.mechaniciancombat.CombatRollHook;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.api.GunDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.List;

/** Adds live key-binding instructions to expanded weapon tooltips. */
final class WeaponControlTooltips {
	static void addWeaponControls(List<Component> tooltip, GunDefinition definition) {
		tooltip.add(Component.translatable(
				"tooltip.mechaniciancombat.controls.header")
				.withStyle(ChatFormatting.GOLD));
		boolean kineticSword = definition.id().equals(TkGun.id("kinetic_sword"));
		boolean thunderHammer =
				definition.id().equals(TkGun.id("thunder_hammer"));
		if (kineticSword) {
			add(tooltip, "key.attack",
					"tooltip.mechaniciancombat.controls.attack_melee");
			add(tooltip, "key.use",
					"tooltip.mechaniciancombat.controls.special_melee");
		} else if (thunderHammer) {
			add(tooltip, "key.attack",
					"tooltip.mechaniciancombat.controls.attack_hammer");
			add(tooltip, "key.use",
					"tooltip.mechaniciancombat.controls.hammer_ex");
		} else {
			add(tooltip, "key.attack",
					"tooltip.mechaniciancombat.controls.fire");
			if (!definition.meleeOnly()) {
				add(tooltip, "key.use",
						"tooltip.mechaniciancombat.controls.aim");
				add(tooltip, "key.sneak",
						"tooltip.mechaniciancombat.controls.focus");
				add(tooltip, "key.swapOffhand",
						"tooltip.mechaniciancombat.controls.reload");
				add(tooltip, "key.mechaniciancombat.ammo_ring",
						"tooltip.mechaniciancombat.controls.ammo_ring");
			}
		}
		if (definition.id().equals(TkGun.id("abyssal_ancient_cannon"))
				|| definition.id().equals(TkGun.id("bowgun"))
				|| kineticSword || thunderHammer) {
			add(tooltip, "key.jump",
					"tooltip.mechaniciancombat.controls.skill_jump");
		}
		tooltip.add(Component.translatable(
				"tooltip.mechaniciancombat.controls.common_header")
				.withStyle(ChatFormatting.DARK_AQUA));
		add(tooltip, "key.mechaniciancombat.backpack_action",
				"tooltip.mechaniciancombat.controls.backpack");
		add(tooltip, "key.sprint",
				"tooltip.mechaniciancombat.controls.dodge");
	}

	static void addHunterSpearControls(List<Component> tooltip) {
		tooltip.add(Component.translatable(
				"tooltip.mechaniciancombat.controls.header")
				.withStyle(ChatFormatting.GOLD));
		add(tooltip, "key.use",
				"tooltip.mechaniciancombat.controls.hunter_deploy");
		add(tooltip, "key.use",
				"tooltip.mechaniciancombat.controls.hunter_recover");
	}

	private static void add(List<Component> tooltip, String key, String action) {
		tooltip.add(Component.literal("• ")
				.withStyle(ChatFormatting.DARK_GRAY)
				.append(Component.translatable(
						"tooltip.mechaniciancombat.controls.entry",
						Component.keybind(key).withStyle(ChatFormatting.GOLD),
						Component.translatable(action).withStyle(ChatFormatting.GRAY))
						.withStyle(ChatFormatting.DARK_GRAY)));
	}

	private WeaponControlTooltips() {
	}
}
