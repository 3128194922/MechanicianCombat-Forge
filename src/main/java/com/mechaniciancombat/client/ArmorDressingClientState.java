package com.mechaniciancombat.client;

import com.mechaniciancombat.net.ArmorDressingStatePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.CameraType;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Client mirror for station dressing input locks and temporary camera mode. */
public final class ArmorDressingClientState {
	private static final Map<Integer, Entry> ENTRIES = new HashMap<>();
	private static final Map<Integer, MountedEntry> MOUNTED = new HashMap<>();
	private static final Map<Integer, Integer> MOUNT_MISSING_TICKS =
			new HashMap<>();
	private static final int RELEASE_GRACE_TICKS = 12;
	private static final int MOUNT_VEHICLE_GRACE_TICKS = 40;
	private static final int TAIL_HOLD_TICKS = 7;
	private static PendingRelease pendingRelease;
	private static CameraType sessionPerspective;
	private static boolean stationActivateTransition;
	private static int previewPlayerId = -1;

	private static final class MountedEntry {
		final BlockPos stationPos;
		final CameraType previousPerspective;

		private MountedEntry(BlockPos stationPos,
				CameraType previousPerspective) {
			this.stationPos = stationPos.immutable();
			this.previousPerspective = previousPerspective;
		}
	}

	private static final class Entry {
		final CameraType previousPerspective;
		final float anchorBodyYaw;
		final BlockPos stationPos;
		int releaseTicks;

		private Entry(CameraType previousPerspective, float anchorBodyYaw,
				BlockPos stationPos) {
			this.previousPerspective = previousPerspective;
			this.anchorBodyYaw = anchorBodyYaw;
			this.stationPos = stationPos.immutable();
		}
	}

	private static final class PendingRelease {
		final int playerId;
		final BlockPos stationPos;
		final CameraType previousPerspective;
		int ticks;

		private PendingRelease(int playerId, BlockPos stationPos,
				CameraType previousPerspective, int ticks) {
			this.playerId = playerId;
			this.stationPos = stationPos.immutable();
			this.previousPerspective = previousPerspective;
			this.ticks = ticks;
		}
	}

	public static void apply(ArmorDressingStatePayload payload) {
		Minecraft client = Minecraft.getInstance();
		int entityId = payload.playerId();
		if (!payload.active()) {
			Entry entry = ENTRIES.get(entityId);
			if (entry != null && entry.releaseTicks == 0
					&& MOUNTED.containsKey(entityId)) {
				// The active station is already visible underneath the held
				// dressing pose. Keep the authored tail and input lock for a
				// few extra ticks so the model hand-off is hidden.
				entry.releaseTicks = TAIL_HOLD_TICKS;
				return;
			}
			finishEntryRelease(client, entityId);
			return;
		}
		if (client.level == null) {
			return;
		}
		if (!(client.level.getEntity(entityId)
				instanceof AbstractClientPlayer player)) {
			return;
		}
		Entry entry = ENTRIES.get(entityId);
		if (entry == null) {
			entry = new Entry(player == client.player
					? client.options.getCameraType() : null,
					player.yBodyRot, payload.stationPos());
			ENTRIES.put(entityId, entry);
		}
		if (player == client.player) {
			FallbackShoulderCamera.enterStation(client);
			if (sessionPerspective == null) {
				sessionPerspective = entry.previousPerspective;
			}
			if (client.options.getCameraType()
					!= CameraType.THIRD_PERSON_BACK) {
				CameraPerspectiveTransition.beginStationActivate(client);
				client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
		}
	}

	public static void tick(Minecraft client) {
		if (client.player == null) {
			return;
		}
		FallbackShoulderCamera.tickStation(client);
		tickTailReleases(client);
		reconcilePhysicalMount(client);
		tickPendingRelease(client);
		Entry local = ENTRIES.get(client.player.getId());
		if (local != null
				&& client.options.getCameraType()
						!= CameraType.THIRD_PERSON_BACK) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		if (MOUNTED.containsKey(client.player.getId())
				&& client.options.getCameraType()
						!= CameraType.THIRD_PERSON_BACK) {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		}
		for (Map.Entry<Integer, Entry> pair : ENTRIES.entrySet()) {
			if (client.level.getEntity(pair.getKey())
					instanceof AbstractClientPlayer player) {
				BlockPos stationPos = pair.getValue().stationPos;
				var state = client.level.getBlockState(stationPos);
				float yaw = com.mechaniciancombat.block.ArmorDressingStationBlock
						.isStation(state)
								? com.mechaniciancombat.block.ArmorDressingStationBlock
										.displayYaw(state)
								: pair.getValue().anchorBodyYaw;
				player.setYBodyRot(yaw);
				player.yBodyRotO = yaw;
				player.setYHeadRot(yaw);
				player.yHeadRotO = yaw;
			}
		}
	}

	private static void tickTailReleases(Minecraft client) {
		for (Map.Entry<Integer, Entry> pair :
				List.copyOf(ENTRIES.entrySet())) {
			Entry entry = pair.getValue();
			if (entry.releaseTicks <= 0) {
				continue;
			}
			if (--entry.releaseTicks == 0) {
				finishEntryRelease(client, pair.getKey());
			}
		}
	}

	private static void finishEntryRelease(Minecraft client,
			int entityId) {
		if (entityId >= 0) {
			ArmorDressingPlayerAnimation.clear(
					client.level != null
							&& client.level.getEntity(entityId)
									instanceof AbstractClientPlayer player
							? player.getUUID() : null);
		}
		ENTRIES.remove(entityId);
	}

	private static void reconcilePhysicalMount(Minecraft client) {
		int localId = client.player.getId();
		BlockPos seatPos = physicalSeatStation(client);
		if (seatPos != null) {
			MOUNT_MISSING_TICKS.remove(localId);
			Entry dressing = ENTRIES.get(localId);
			MountedEntry mounted = MOUNTED.get(localId);
			if (!stationActivateTransition) {
				if (client.options.getCameraType()
						!= CameraType.THIRD_PERSON_BACK) {
					CameraPerspectiveTransition.beginStationActivate(client);
				}
				stationActivateTransition = true;
			}
			CameraType previous;
			if (dressing != null && dressing.previousPerspective != null) {
				previous = dressing.previousPerspective;
			} else if (mounted != null
					&& mounted.previousPerspective != null) {
				previous = mounted.previousPerspective;
			} else if (pendingRelease != null
					&& pendingRelease.previousPerspective != null) {
				previous = pendingRelease.previousPerspective;
			} else if (sessionPerspective != null) {
				previous = sessionPerspective;
			} else {
				previous = client.options.getCameraType();
			}
			pendingRelease = null;
			MOUNTED.put(localId, new MountedEntry(seatPos, previous));
			if (client.options.getCameraType()
					!= CameraType.THIRD_PERSON_BACK) {
				client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			}
		} else if (MOUNTED.containsKey(localId)
				&& !(client.player.getVehicle()
						instanceof Minecart)) {
			int missingTicks = MOUNT_MISSING_TICKS.getOrDefault(localId, 0) + 1;
			MOUNT_MISSING_TICKS.put(localId, missingTicks);
			if (missingTicks <= MOUNT_VEHICLE_GRACE_TICKS) {
				return;
			}
			MountedEntry mounted = MOUNTED.remove(localId);
			MOUNT_MISSING_TICKS.remove(localId);
			CameraType previous = mounted == null ? null
					: mounted.previousPerspective != null
							? mounted.previousPerspective
							: sessionPerspective;
			if (mounted != null && previous != null
					&& client.options.getCameraType()
							== CameraType.THIRD_PERSON_BACK) {
				CameraPerspectiveTransition.beginUnequip(client);
				client.options.setCameraType(previous);
			}
			if (mounted != null) {
				sessionPerspective = null;
				stationActivateTransition = false;
			}
		} else if (!MOUNTED.containsKey(localId)) {
			MOUNT_MISSING_TICKS.remove(localId);
		}
	}

	private static BlockPos physicalSeatStation(Minecraft client) {
		if (client.level == null || client.player == null
				|| !(client.player.getVehicle()
						instanceof Minecart cart)) {
			return null;
		}
		BlockPos pos = cart.blockPosition();
		var state = client.level.getBlockState(pos);
		if (!com.mechaniciancombat.block.ArmorDressingStationBlock.isStation(state)
				|| state.getValue(com.mechaniciancombat.block.ArmorDressingStationBlock.PHASE)
						!= com.mechaniciancombat.block.ArmorDressingStationBlockEntity
								.Phase.ACTIVE.ordinal()) {
			return null;
		}
		return pos.immutable();
	}

	private static void tickPendingRelease(Minecraft client) {
		if (pendingRelease == null
				|| client.player == null
				|| pendingRelease.playerId != client.player.getId()
				|| physicalSeatStation(client) != null) {
			return;
		}
		if (--pendingRelease.ticks > 0) {
			return;
		}
		if (pendingRelease.previousPerspective != null
				&& client.options.getCameraType()
						== CameraType.THIRD_PERSON_BACK) {
			CameraPerspectiveTransition.beginUnequip(client);
			client.options.setCameraType(
					pendingRelease.previousPerspective);
		}
		pendingRelease = null;
	}

	public static boolean locksInput(int entityId) {
		return ENTRIES.containsKey(entityId);
	}

	public static void applyMount(
			com.mechaniciancombat.net.ArmorDressingMountPayload payload) {
		Minecraft client = Minecraft.getInstance();
		if (payload.mounted()) {
			PendingRelease release = pendingRelease;
			pendingRelease = null;
			boolean local = client.player != null
					&& client.player.getId() == payload.playerId();
			Entry dressing = ENTRIES.get(payload.playerId());
			boolean recoveringDressing = local
					&& (dressing != null || release != null
							|| sessionPerspective != null);
			CameraType original = local
					? dressing != null && dressing.previousPerspective != null
							? dressing.previousPerspective
							: release != null
									&& release.previousPerspective != null
									? release.previousPerspective
									: sessionPerspective != null
											? sessionPerspective
											: client.options.getCameraType()
					: null;
			MountedEntry existing = MOUNTED.get(payload.playerId());
			if (existing == null
					|| !existing.stationPos.equals(payload.stationPos())
					|| existing.previousPerspective == null) {
				MOUNTED.put(payload.playerId(), new MountedEntry(
						payload.stationPos(), local ? original : null));
			}
			if (local) {
				FallbackShoulderCamera.enterStation(client);
				if (!stationActivateTransition) {
					if (client.options.getCameraType()
							!= CameraType.THIRD_PERSON_BACK) {
						CameraPerspectiveTransition.beginStationActivate(
								client);
					}
					stationActivateTransition = true;
				}
				if (client.options.getCameraType()
						!= CameraType.THIRD_PERSON_BACK) {
					client.options.setCameraType(
							CameraType.THIRD_PERSON_BACK);
				}
				if (recoveringDressing) {
					CameraPerspectiveTransition.beginStationSettle(client);
				}
			}
		} else {
			pendingRelease = null;
			finishEntryRelease(client, payload.playerId());
			MountedEntry entry = MOUNTED.remove(payload.playerId());
			MOUNT_MISSING_TICKS.remove(payload.playerId());
			CameraType previous = entry != null
					&& entry.previousPerspective != null
							? entry.previousPerspective
							: sessionPerspective;
			if (client.player != null
					&& client.player.getId() == payload.playerId()
					&& previous != null
					&& client.options.getCameraType()
							== CameraType.THIRD_PERSON_BACK) {
				CameraPerspectiveTransition.beginUnequip(client);
				client.options.setCameraType(previous);
			}
			sessionPerspective = null;
			stationActivateTransition = false;
		}
	}

	public static BlockPos mountedStationPos(int entityId) {
		MountedEntry entry = MOUNTED.get(entityId);
		return entry == null ? null : entry.stationPos;
	}

	public static boolean mounted(int entityId) {
		return MOUNTED.containsKey(entityId);
	}

	public static boolean holdsCameraSession(int entityId) {
		return ENTRIES.containsKey(entityId) || MOUNTED.containsKey(entityId)
				|| sessionPerspective != null;
	}

	public static boolean hidesPlayer(int entityId) {
		return ENTRIES.containsKey(entityId) || MOUNTED.containsKey(entityId);
	}

	/**
	 * The mounted player is intentionally hidden in the world, but GUI player
	 * previews reuse the same PlayerEntityRenderer. Suppress only the world
	 * render while the armor workstation asks for a full-body preview.
	 */
	public static boolean hidesPlayerRenderer(int entityId) {
		return hidesPlayer(entityId) && previewPlayerId != entityId;
	}

	public static boolean dressingHandoffActive(BlockPos stationPos) {
		if (stationPos == null) {
			return false;
		}
		for (Entry entry : ENTRIES.values()) {
			if (entry.stationPos.equals(stationPos)) {
				return true;
			}
		}
		return false;
	}

	public static int beginPlayerPreview(int entityId) {
		int previous = previewPlayerId;
		previewPlayerId = entityId;
		return previous;
	}

	public static void endPlayerPreview(int previousPlayerId) {
		previewPlayerId = previousPlayerId;
	}

	public static AbstractClientPlayer playerAt(BlockPos stationPos) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null || stationPos == null) {
			return null;
		}
		for (Map.Entry<Integer, Entry> pair : ENTRIES.entrySet()) {
			if (!pair.getValue().stationPos.equals(stationPos)) {
				continue;
			}
			if (client.level.getEntity(pair.getKey())
					instanceof AbstractClientPlayer player) {
				return player;
			}
		}
		for (Map.Entry<Integer, MountedEntry> pair : MOUNTED.entrySet()) {
			if (pair.getValue().stationPos.equals(stationPos)
					&& client.level.getEntity(pair.getKey())
							instanceof AbstractClientPlayer player) {
				return player;
			}
		}
		return null;
	}

	public static void clearAll() {
		Minecraft client = Minecraft.getInstance();
		Entry local = client.player == null ? null
				: ENTRIES.get(client.player.getId());
		MountedEntry mounted = client.player == null ? null
				: MOUNTED.get(client.player.getId());
		CameraType previous = local != null
				&& local.previousPerspective != null
						? local.previousPerspective
						: mounted == null ? null
								: mounted.previousPerspective != null
										? mounted.previousPerspective
										: sessionPerspective;
		if (previous != null && client.player != null) {
			CameraPerspectiveTransition.beginUnequip(client);
			client.options.setCameraType(previous);
		}
		ENTRIES.clear();
		MOUNTED.clear();
		MOUNT_MISSING_TICKS.clear();
		pendingRelease = null;
		sessionPerspective = null;
		stationActivateTransition = false;
		previewPlayerId = -1;
		ArmorDressingPlayerAnimation.clearAll();
		FallbackShoulderCamera.leaveStation(client);
	}

	private ArmorDressingClientState() {
	}
}
