package com.mechaniciancombat.item;

import net.minecraft.world.item.ItemStack;

/** Marks only the firework rockets launched by the combat backpack. */
public final class BackpackFireworkData {
	private static final String NO_SELF_DAMAGE = "mechaniciancombat_backpack_no_self_damage";
	private static final String MISSILE_VISUAL = "mechaniciancombat_missile_box_visual";
	private static final String TNT_PAYLOAD = "mechaniciancombat_tnt_missile_payload";

	public static void markNoSelfDamage(ItemStack rocket) {
		StackNbt.update(rocket,
				nbt -> nbt.putBoolean(NO_SELF_DAMAGE, true));
	}

	public static boolean preventsSelfDamage(ItemStack rocket) {
		return StackNbt.copy(rocket).getBoolean(NO_SELF_DAMAGE);
	}

	public static void markMissileVisual(ItemStack rocket) {
		StackNbt.update(rocket,
				nbt -> nbt.putBoolean(MISSILE_VISUAL, true));
	}

	public static boolean usesMissileVisual(ItemStack rocket) {
		return StackNbt.copy(rocket).getBoolean(MISSILE_VISUAL);
	}

	public static void markTntPayload(ItemStack rocket) {
		StackNbt.update(rocket,
				nbt -> nbt.putBoolean(TNT_PAYLOAD, true));
	}

	public static boolean isTntPayload(ItemStack rocket) {
		return StackNbt.copy(rocket).getBoolean(TNT_PAYLOAD);
	}

	private BackpackFireworkData() {
	}
}
