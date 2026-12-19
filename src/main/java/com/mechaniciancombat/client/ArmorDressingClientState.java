package com.mechaniciancombat.client;

import com.mechaniciancombat.net.ArmorDressingMountPayload;
import com.mechaniciancombat.net.ArmorDressingStatePayload;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Client mirror of dressing sessions and mounted players. */
public final class ArmorDressingClientState {
	private static final Map<BlockPos, Integer> DRESSING = new HashMap<>();
	private static final Map<Integer, BlockPos> MOUNTED = new HashMap<>();
	private static final Map<BlockPos, Integer> MOUNTED_AT = new HashMap<>();
	private static final Set<Integer> ACTIVE = new HashSet<>();
	private static final Map<Integer, Long> STARTED = new HashMap<>();
	private static boolean previewing;

	public static void applyState(ArmorDressingStatePayload payload) {
		if (payload.active()) {
			DRESSING.put(payload.stationPos(), payload.playerId());
			ACTIVE.add(payload.playerId());
			net.minecraft.client.Minecraft client =
					net.minecraft.client.Minecraft.getInstance();
			STARTED.put(payload.playerId(), client.level == null
					? 0L : client.level.getGameTime());
		} else {
			DRESSING.remove(payload.stationPos());
			ACTIVE.remove(payload.playerId());
			STARTED.remove(payload.playerId());
		}
	}

	public static void applyMount(ArmorDressingMountPayload payload) {
		if (payload.mounted()) {
			MOUNTED.put(payload.playerId(), payload.stationPos());
			MOUNTED_AT.put(payload.stationPos(), payload.playerId());
		} else {
			MOUNTED.remove(payload.playerId());
			MOUNTED_AT.remove(payload.stationPos());
		}
	}

	public static int playerAt(BlockPos stationPos) {
		return DRESSING.getOrDefault(stationPos, -1);
	}

	public static boolean dressingHandoffActive(BlockPos stationPos) {
		return DRESSING.containsKey(stationPos);
	}

	public static BlockPos mountedStationPos(int playerId) {
		return MOUNTED.get(playerId);
	}

	public static int playerAtStation(BlockPos stationPos) {
		Integer dressing = DRESSING.get(stationPos);
		return dressing != null ? dressing
				: MOUNTED_AT.getOrDefault(stationPos, -1);
	}

	public static boolean active(int playerId) {
		return ACTIVE.contains(playerId);
	}

	public static long startedAt(int playerId) {
		return STARTED.getOrDefault(playerId, 0L);
	}

	public static void setPreviewing(boolean value) {
		previewing = value;
	}

	public static boolean previewing() {
		return previewing;
	}

	public static void clear() {
		DRESSING.clear();
		MOUNTED.clear();
		MOUNTED_AT.clear();
		ACTIVE.clear();
		STARTED.clear();
		previewing = false;
	}

	private ArmorDressingClientState() {
	}
}
