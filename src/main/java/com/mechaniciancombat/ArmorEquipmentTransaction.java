package com.mechaniciancombat;

import net.minecraft.world.entity.player.Player;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** One-shot server authorization for station-owned armor slot mutations. */
public final class ArmorEquipmentTransaction {
	private static final Set<UUID> AUTHORIZED =
			ConcurrentHashMap.newKeySet();

	public static void begin(Player player) {
		if (player != null) {
			AUTHORIZED.add(player.getUUID());
		}
	}

	public static void end(Player player) {
		if (player != null) {
			AUTHORIZED.remove(player.getUUID());
		}
	}

	public static boolean authorized(Player player) {
		return player != null && AUTHORIZED.contains(player.getUUID());
	}

	private ArmorEquipmentTransaction() {
	}
}
