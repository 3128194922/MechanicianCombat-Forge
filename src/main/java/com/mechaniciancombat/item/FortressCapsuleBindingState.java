package com.mechaniciancombat.item;

import net.minecraft.server.level.ServerPlayer;

/** 按玩家持久递增的 A1..A10/B1.. 空降编号。 */
public final class FortressCapsuleBindingState {
	private static final String KEY = "tkgun_fortress_capsule_next";

	public static String allocateCode(ServerPlayer player) {
		var data = player.getPersistentData();
		int next = Math.max(0, data.getInt(KEY));
		data.putInt(KEY, next + 1);
		return player.getGameProfile().getName() + "："
				+ FortressCapsuleBindingData.formatCode(next);
	}

	private FortressCapsuleBindingState() {
	}
}
