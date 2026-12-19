package com.mechaniciancombat.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * World-persistent per-player counter allocating sequential gun codes:
 * {@code <PlayerName>：A1..A10, B1..B10, ...}
 */
public final class FortressCapsuleBindingState extends SavedData {
	private static final String STATE_KEY = "mechaniciancombat_fortress_capsule_bindings";
	private static final String PLAYER_COUNTERS_KEY = "PlayerCounters";
	private final Map<UUID, Integer> nextIndexByPlayer = new HashMap<>();

	public FortressCapsuleBindingState() {
	}

	private static FortressCapsuleBindingState load(CompoundTag nbt) {
		FortressCapsuleBindingState state = new FortressCapsuleBindingState();
		if (nbt.contains(PLAYER_COUNTERS_KEY)) {
			CompoundTag counters = nbt.getCompound(PLAYER_COUNTERS_KEY);
			for (String key : counters.getAllKeys()) {
				try {
					UUID uuid = UUID.fromString(key);
					state.nextIndexByPlayer.put(uuid, Math.max(0, counters.getInt(key)));
				} catch (IllegalArgumentException ignored) {
				}
			}
		}
		return state;
	}

	@Override
	public CompoundTag save(CompoundTag nbt) {
		CompoundTag counters = new CompoundTag();
		for (Map.Entry<UUID, Integer> entry : nextIndexByPlayer.entrySet()) {
			counters.putInt(entry.getKey().toString(), entry.getValue());
		}
		nbt.put(PLAYER_COUNTERS_KEY, counters);
		return nbt;
	}

	public static String allocateCode(ServerPlayer player) {
		String playerName = player.getName().getString();
		MinecraftServer server = player.getServer();
		if (server == null || server.overworld() == null) {
			return playerName + "：" + FortressCapsuleBindingData.formatCode(0);
		}
		FortressCapsuleBindingState state = server.overworld()
				.getDataStorage()
				.computeIfAbsent(FortressCapsuleBindingState::load,
						FortressCapsuleBindingState::new, STATE_KEY);
		UUID playerUuid = player.getUUID();
		int next = state.nextIndexByPlayer.getOrDefault(playerUuid, 0);
		state.nextIndexByPlayer.put(playerUuid, next + 1);
		state.setDirty();
		return playerName + "：" + FortressCapsuleBindingData.formatCode(next);
	}
}
