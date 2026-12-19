package com.mechaniciancombat.block;

import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.ArmorHelmetController;
import com.mechaniciancombat.item.ArmorPartItem;
import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.BackpackPlatform;
import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianArmorPiece;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.net.ArmorDressingStatePayload;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-authoritative dressing sequence and temporary player containment. */
public final class ArmorDressingStationService {
	/** 2.5 s authored clip plus a 3-tick hold on its final pose. */
	public static final int DRESSING_TICKS = 53;
	private static final int ACTIVE_ENTRY_TICKS = 23;
	private static final String DRESSING_ANIMATION = "盔甲着装";
	private static final String ACTIVE_DRESSING_ANIMATION = "盔甲着装2";
	private static final String ACTIVE_ENTRY_ANIMATION = "盔甲着装3";
	public static final String SEAT_NAME =
			"mechaniciancombat_armor_station_seat";
	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static final Map<UUID, MountedSession> MOUNTED = new HashMap<>();
	private static final Map<UUID, Integer> DRESSING_SOUND_MASKS =
			new HashMap<>();
	private static final int MOUNT_SETTLE_TICKS = 2;
	private static final int[] DRESSING_SOUND_TICKS =
			{0, 4, 8, 20, 21, 28, 40};
	private static final ResourceLocation[] DRESSING_SOUNDS = {
			com.mechaniciancombat.TkGun.SND_HELMET_STEAM_HISS,
			com.mechaniciancombat.TkGun.SND_RELOAD2,
			com.mechaniciancombat.TkGun.SND_HUNTER_MECH4,
			com.mechaniciancombat.TkGun.SND_ARMOR_DRESSING_BOLT,
			com.mechaniciancombat.TkGun.SND_IMPACT,
			com.mechaniciancombat.TkGun.SND_ARMOR_DRESSING_CHARGE,
			com.mechaniciancombat.TkGun.SND_ARMOR_DRESSING_BOLT
	};
	private static final int[] ACTIVE_ENTRY_SOUND_TICKS = {0, 4, 8};
	private static final ResourceLocation[] ACTIVE_ENTRY_SOUNDS = {
			com.mechaniciancombat.TkGun.SND_HELMET_STEAM_HISS,
			com.mechaniciancombat.TkGun.SND_RELOAD2,
			com.mechaniciancombat.TkGun.SND_HUNTER_MECH4
	};

	private record Session(ServerLevel world, BlockPos stationPos,
			Vec3 returnPosition, float returnYaw, float returnPitch,
			Vec3 stationPosition, float stationYaw, long endTick,
			boolean activeRefresh, boolean alreadyArmored) {
	}

	private static final class MountedSession {
		final ServerLevel world;
		final BlockPos stationPos;
		final UUID seatUuid;
		final Vec3 position;
		final float yaw;
		final float returnYaw;
		final float returnPitch;
		int settleTicks = MOUNT_SETTLE_TICKS;

		private MountedSession(ServerLevel world, BlockPos stationPos,
				UUID seatUuid, Vec3 position, float yaw,
				float returnYaw, float returnPitch) {
			this.world = world;
			this.stationPos = stationPos;
			this.seatUuid = seatUuid;
			this.position = position;
			this.yaw = yaw;
			this.returnYaw = returnYaw;
			this.returnPitch = returnPitch;
		}
	}

	public static boolean start(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		ServerLevel world = player.serverLevel();
		if (SESSIONS.containsKey(player.getUUID())
				|| isRunning(world, station.getBlockPos())) {
			return false;
		}
		if (!hasCompleteAvailableSet(player)) {
			if (hasBackpackForModification(player)) {
				return mountForBackpackOnly(player, station);
			}
			player.displayClientMessage(Component.translatable(
					"message.mechaniciancombat.requires_armor_inventory"), true);
			return false;
		}
		if (!MechanicianUndersuitItem.isEquipped(player)
				&& !canEquipUndersuit(player)) {
			player.displayClientMessage(Component.translatable(
					"message.mechaniciancombat.requires_undersuit_slot"), true);
			return false;
		}
		Vec3 returnPosition = player.position();
		float returnYaw = player.getYRot();
		float returnPitch = player.getXRot();
		float stationYaw = ArmorDressingStationBlock.displayYaw(
				station.getBlockState());
		Vec3 destination = new Vec3(
				station.getBlockPos().getX() + 0.5D,
				station.getBlockPos().getY() + 0.125D,
				station.getBlockPos().getZ() + 0.5D);
		long startTick = world.getGameTime();
		long endTick = startTick + DRESSING_TICKS;
		player.teleportTo(world, destination.x, destination.y, destination.z,
				java.util.Set.<RelativeMovement>of(), stationYaw,
				player.getXRot());
		player.setSprinting(false);
		player.setDeltaMovement(0.0D, 0.0D, 0.0D);
		player.hurtMarked = true;
		player.setNoGravity(true);
		player.noPhysics = true;
		UUID seatUuid = createAndMountSeat(player, world, destination,
				stationYaw);
		if (seatUuid == null) {
			abortStart(player, world, returnPosition, returnYaw,
					returnPitch);
			return false;
		}
		Session session = new Session(world, station.getBlockPos(),
				returnPosition, returnYaw, returnPitch,
				destination, stationYaw, endTick, false, false);
		SESSIONS.put(player.getUUID(), session);
		beginDressingSounds(player.getUUID(), session, false);
		ArmorHelmetController.syncForDressingStation(player);
		station.beginDressing(player.getUUID(), startTick, endTick,
				seatUuid, DRESSING_ANIMATION);
		// Establish the client mirror first so the block renderer can resolve
		// the player's skin on its very first dressing frame.
		broadcast(station.getBlockPos(), player.getId(), true, world);
		return true;
	}

	private static boolean startActiveDressing(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		return startActiveEntry(player, station,
				ACTIVE_DRESSING_ANIMATION, DRESSING_TICKS, true, false);
	}

	public static boolean startArmoredEntry(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		return startActiveEntry(player, station,
				ACTIVE_ENTRY_ANIMATION, ACTIVE_ENTRY_TICKS, false, true);
	}

	private static boolean startActiveEntry(ServerPlayer player,
			ArmorDressingStationBlockEntity station, String animationName,
			int durationTicks, boolean activeRefresh,
			boolean alreadyArmored) {
		ServerLevel world = player.serverLevel();
		if (SESSIONS.containsKey(player.getUUID())
				|| isRunning(world, station.getBlockPos())) {
			return false;
		}
		Vec3 returnPosition = player.position();
		float returnYaw = player.getYRot();
		float returnPitch = player.getXRot();
		float stationYaw = ArmorDressingStationBlock.displayYaw(
				station.getBlockState());
		Vec3 destination = new Vec3(
				station.getBlockPos().getX() + 0.5D,
				station.getBlockPos().getY() + 0.125D,
				station.getBlockPos().getZ() + 0.5D);
		long startTick = world.getGameTime();
		long endTick = startTick + durationTicks;
		player.teleportTo(world, destination.x, destination.y, destination.z,
				java.util.Set.<RelativeMovement>of(), stationYaw,
				player.getXRot());
		player.setSprinting(false);
		player.setDeltaMovement(0.0D, 0.0D, 0.0D);
		player.hurtMarked = true;
		player.setNoGravity(true);
		player.noPhysics = true;
		UUID seatUuid = createAndMountSeat(player, world, destination,
				stationYaw);
		if (seatUuid == null) {
			abortStart(player, world, returnPosition, returnYaw,
					returnPitch);
			return false;
		}
		Session session = new Session(world, station.getBlockPos(),
				returnPosition, returnYaw, returnPitch,
				destination, stationYaw, endTick,
				activeRefresh, alreadyArmored);
		SESSIONS.put(player.getUUID(), session);
		beginDressingSounds(player.getUUID(), session, alreadyArmored);
		ArmorHelmetController.syncForDressingStation(player);
		station.beginDressing(player.getUUID(), startTick, endTick,
				seatUuid, animationName);
		// Establish the client mirror first so the block renderer can resolve
		// the player's skin on its very first dressing frame.
		broadcast(station.getBlockPos(), player.getId(), true, world);
		return true;
	}

	public static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) {
			tickMounted();
			return;
		}
		Iterator<Map.Entry<UUID, Session>> iterator =
				List.copyOf(SESSIONS.entrySet()).iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, Session> entry = iterator.next();
			UUID playerId = entry.getKey();
			Session session = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(playerId);
			if (player == null) {
				finishWithoutPlayer(session);
				removeSession(playerId);
				continue;
			}
			player.setDeltaMovement(0.0D, 0.0D, 0.0D);
			player.hurtMarked = true;
			player.fallDistance = 0.0F;
			tickDressingSounds(playerId, session);
			if (session.world.getGameTime() < session.endTick) {
				continue;
			}
			boolean equipped = session.alreadyArmored
					|| (session.activeRefresh
							? equipAvailableParts(player)
							: equipCompleteSet(player));
			// The station clip has already completed the helmet shut. Persist
			// that final state onto the real chestplate once it is equipped.
			com.mechaniciancombat.ArmorHelmetController
					.finishClosedForDressingStation(player);
			ArmorDressingStationBlockEntity station =
					station(session.world, session.stationPos);
			if (station == null) {
				restorePlayer(player, session);
				broadcastMount(session.stationPos, player.getId(), false,
						session.world);
				removeSession(playerId);
				continue;
			}
			if (station != null) {
				if (equipped) {
					mountPlayer(player, session, station);
					com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
				} else {
					restorePlayer(player, session);
					station.cancelDressing();
					broadcastMount(station.getBlockPos(), player.getId(), false,
							session.world);
				}
				broadcast(station.getBlockPos(), player.getId(), false,
						session.world);
			}
			removeSession(playerId);
		}
		tickMounted();
	}

	public static void cancelForPlayer(ServerPlayer player) {
		dismount(player);
		Session session = removeSession(player.getUUID());
		if (session == null) {
			return;
		}
		restorePlayer(player, session);
		ArmorDressingStationBlockEntity station =
				station(session.world, session.stationPos);
		if (station != null) {
			station.cancelDressing();
			broadcast(station.getBlockPos(), player.getId(), false, session.world);
			broadcastMount(station.getBlockPos(), player.getId(), false,
					session.world);
		}
	}

	public static void cancelAt(ServerLevel world, BlockPos pos) {
		dismountAt(world, pos);
		for (Map.Entry<UUID, Session> entry :
				List.copyOf(SESSIONS.entrySet())) {
			Session session = entry.getValue();
			if (session.world != world || !session.stationPos.equals(pos)) {
				continue;
			}
			removeSession(entry.getKey());
			ServerPlayer player = world.getServer()
					.getPlayerList().getPlayer(entry.getKey());
			if (player != null) {
				restorePlayer(player, session);
				broadcast(pos, player.getId(), false, world);
				broadcastMount(pos, player.getId(), false, world);
			}
		}
	}

	public static boolean isRunning(ServerLevel world, BlockPos pos) {
		for (Session session : SESSIONS.values()) {
			if (session.world == world && session.stationPos.equals(pos)) {
				return true;
			}
		}
		return false;
	}

	public static void dismount(ServerPlayer player) {
		MountedSession mounted = MOUNTED.remove(player.getUUID());
		if (mounted == null) {
			return;
		}
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		if (mounted.world.getEntity(mounted.seatUuid)
				instanceof Minecart seat) {
			seat.discard();
		}
		player.teleportTo(mounted.world, mounted.position.x,
				mounted.position.y, mounted.position.z,
				java.util.Set.<RelativeMovement>of(), mounted.yaw,
				mounted.returnPitch);
		player.setNoGravity(false);
		player.noPhysics = false;
		player.setYRot(mounted.yaw);
		player.setYHeadRot(mounted.yaw);
		player.setYBodyRot(mounted.yaw);
		player.setXRot(mounted.returnPitch);
		player.yRotO = mounted.yaw;
		player.yHeadRotO = mounted.yaw;
		player.yBodyRotO = mounted.yaw;
		player.xRotO = mounted.returnPitch;
		ArmorDressingStationBlockEntity station =
				station(mounted.world, mounted.stationPos);
		if (station != null) {
			station.clearSeat();
			station.clearBackpackBinding();
		}
		broadcastMount(mounted.stationPos, player.getId(), false,
				mounted.world);
	}

	public static boolean isMounted(ServerPlayer player) {
		MountedSession mounted = MOUNTED.get(player.getUUID());
		if (mounted == null) {
			return false;
		}
		if (player.getVehicle() instanceof Minecart seat
				&& seat.getUUID().equals(mounted.seatUuid)) {
			return true;
		}
		cleanupMountedEntry(player.getUUID(), mounted, player, true);
		return false;
	}

	public static void clearServerState() {
		SESSIONS.clear();
		MOUNTED.clear();
		DRESSING_SOUND_MASKS.clear();
	}

	/** Station position used by workstation-local controls such as backpack visibility. */
	public static BlockPos mountedStationPos(ServerPlayer player) {
		if (!isMounted(player)) {
			return null;
		}
		MountedSession mounted = MOUNTED.get(player.getUUID());
		return mounted == null ? null : mounted.stationPos;
	}

	public static boolean isTrackedSeat(ServerLevel world, UUID seatUuid) {
		for (MountedSession mounted : MOUNTED.values()) {
			if (mounted.world == world && mounted.seatUuid.equals(seatUuid)) {
				return true;
			}
		}
		return false;
	}

	public static boolean mountExisting(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		if (isMounted(player) || isRunning(player.serverLevel(),
				station.getBlockPos())) {
			return false;
		}
		if (MechanicianUndersuitItem.isWearingFullSet(player)) {
			float returnYaw = player.getYRot();
			float returnPitch = player.getXRot();
			float yaw = ArmorDressingStationBlock.displayYaw(
					station.getBlockState());
			Vec3 position = new Vec3(
					station.getBlockPos().getX() + 0.5D,
					station.getBlockPos().getY() + 0.125D,
					station.getBlockPos().getZ() + 0.5D);
			player.teleportTo(player.serverLevel(), position.x,
					position.y, position.z,
					java.util.Set.<RelativeMovement>of(), yaw, 0.0F);
			return mountAt(player, player.serverLevel(),
					station.getBlockPos(), station, position, yaw,
					returnYaw, returnPitch);
		} else if (hasCompleteAvailableSet(player)) {
			return startActiveDressing(player, station);
		} else if (hasBackpackForModification(player)) {
			return mountForBackpackOnly(player, station);
		}
		player.displayClientMessage(Component.translatable(
				"message.mechaniciancombat.requires_armor_inventory"), true);
		return false;
	}

	private static boolean hasBackpackForModification(
			ServerPlayer player) {
		return BackpackPlatform.isUnlocked(player);
	}

	private static boolean mountForBackpackOnly(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		float returnYaw = player.getYRot();
		float returnPitch = player.getXRot();
		float yaw = ArmorDressingStationBlock.displayYaw(
				station.getBlockState());
		Vec3 position = new Vec3(
				station.getBlockPos().getX() + 0.5D,
				station.getBlockPos().getY() + 0.125D,
				station.getBlockPos().getZ() + 0.5D);
		player.teleportTo(player.serverLevel(), position.x,
				position.y, position.z,
				java.util.Set.<RelativeMovement>of(), yaw, 0.0F);
		return mountAt(player, player.serverLevel(),
				station.getBlockPos(), station, position, yaw,
				returnYaw, returnPitch);
	}

	public static boolean unequipAtStation(ServerPlayer player,
			BlockPos stationPos) {
		if (!isMounted(player)) {
			return false;
		}
		MountedSession mounted = MOUNTED.get(player.getUUID());
		if (mounted == null || !mounted.stationPos.equals(stationPos)) {
			return false;
		}
		ArmorDressingStationBlockEntity station =
				station(player.serverLevel(), stationPos);
		if (station == null || station.phase()
				!= ArmorDressingStationBlockEntity.Phase.ACTIVE) {
			return false;
		}
		// Installed modules are part of the undersuit loadout. Removing the
		// physical suit must not silently dismantle them; only an explicit
		// equipment-tree node click may uninstall and return a module.
		for (EquipmentSlot slot : new EquipmentSlot[] {
				EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET}) {
			ArmorEquipmentTransaction.begin(player);
			ItemStack armor = player.getItemBySlot(slot);
			if (!(armor.getItem() instanceof MechanicianArmorItem)) {
				ArmorEquipmentTransaction.end(player);
				continue;
			}
			ItemStack removed = armor.copy();
			ArmorUpgradeData.setStationLocked(removed, false);
			if (slot == EquipmentSlot.CHEST) {
				ArmorUpgradeData.clearHelmetTransition(removed);
			}
			try {
				player.setItemSlot(slot, ItemStack.EMPTY);
			} finally {
				ArmorEquipmentTransaction.end(player);
			}
			returnStack(player, removed);
		}
		ArmorEquipmentTransaction.begin(player);
		ItemStack undersuit = player.getItemBySlot(EquipmentSlot.HEAD);
		if (undersuit.getItem() instanceof MechanicianUndersuitItem) {
			ItemStack removed = undersuit.copy();
			ArmorUpgradeData.setStationLocked(removed, false);
			try {
				player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
			} finally {
				ArmorEquipmentTransaction.end(player);
			}
			returnStack(player, removed);
		} else {
			ArmorEquipmentTransaction.end(player);
		}
		player.closeContainer();
		player.containerMenu.broadcastChanges();
		dismount(player);
		BackpackPlatform.markStateDirty(player);
		com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
		return true;
	}

	private static void dismountAt(ServerLevel world, BlockPos pos) {
		for (Map.Entry<UUID, MountedSession> entry :
				List.copyOf(MOUNTED.entrySet())) {
			MountedSession mounted = entry.getValue();
			if (mounted.world != world || !mounted.stationPos.equals(pos)) {
				continue;
			}
			ServerPlayer player = world.getServer()
					.getPlayerList().getPlayer(entry.getKey());
			if (player != null) {
				dismount(player);
			} else {
				cleanupMountedEntry(entry.getKey(), mounted, null, true);
			}
		}
	}

	private static void tickMounted() {
		for (Map.Entry<UUID, MountedSession> entry :
				List.copyOf(MOUNTED.entrySet())) {
			MountedSession mounted = entry.getValue();
			ServerPlayer player = mounted.world.getServer()
					.getPlayerList().getPlayer(entry.getKey());
			if (player == null
					|| !(player.getVehicle() instanceof Minecart stand)
					|| !stand.getUUID().equals(mounted.seatUuid)) {
				cleanupMountedEntry(entry.getKey(), mounted, player, true);
			} else {
				stand.setDeltaMovement(0.0D, 0.0D, 0.0D);
				stand.hurtMarked = true;
				if (mounted.settleTicks > 0
						&& --mounted.settleTicks == 0) {
					player.setNoGravity(false);
					player.noPhysics = false;
				}
			}
		}
	}

	private static void cleanupMountedEntry(UUID playerUuid,
			MountedSession mounted, ServerPlayer player,
			boolean notifyClients) {
		MOUNTED.remove(playerUuid);
		if (player != null && player.getVehicle() != null) {
			player.stopRiding();
		}
		if (player != null) {
			player.setNoGravity(false);
			player.noPhysics = false;
		}
		if (mounted.world.getEntity(mounted.seatUuid)
				instanceof Minecart seat) {
			seat.discard();
		}
		ArmorDressingStationBlockEntity station =
				station(mounted.world, mounted.stationPos);
		if (station != null) {
			station.clearSeat();
		}
		if (notifyClients) {
			broadcastMount(mounted.stationPos,
					player == null ? -1 : player.getId(), false,
					mounted.world);
		}
	}

	private static void finishWithoutPlayer(Session session) {
		ArmorDressingStationBlockEntity station =
				station(session.world, session.stationPos);
		if (station != null) {
			station.cancelDressing();
			broadcast(station.getBlockPos(), -1, false, session.world);
			broadcastMount(station.getBlockPos(), -1, false, session.world);
		}
	}

	private static void beginDressingSounds(UUID playerUuid, Session session,
			boolean entryOnly) {
		DRESSING_SOUND_MASKS.put(playerUuid, 1);
		ResourceLocation[] sounds = entryOnly
				? ACTIVE_ENTRY_SOUNDS : DRESSING_SOUNDS;
		playDressingSound(session, sounds[0]);
	}

	private static void tickDressingSounds(UUID playerUuid, Session session) {
		Integer storedMask = DRESSING_SOUND_MASKS.get(playerUuid);
		if (storedMask == null) {
			return;
		}
		boolean entryOnly = session.alreadyArmored;
		int[] ticks = entryOnly
				? ACTIVE_ENTRY_SOUND_TICKS : DRESSING_SOUND_TICKS;
		ResourceLocation[] sounds = entryOnly
				? ACTIVE_ENTRY_SOUNDS : DRESSING_SOUNDS;
		long startedAt = session.endTick
				- (entryOnly ? ACTIVE_ENTRY_TICKS : DRESSING_TICKS);
		int elapsed = (int) Math.max(0L,
				session.world.getGameTime() - startedAt);
		int mask = storedMask;
		for (int index = 0; index < ticks.length; index++) {
			int bit = 1 << index;
			if (elapsed >= ticks[index] && (mask & bit) == 0) {
				mask |= bit;
				playDressingSound(session, sounds[index]);
			}
		}
		if (mask != storedMask) {
			DRESSING_SOUND_MASKS.put(playerUuid, mask);
		}
	}

	private static void playDressingSound(Session session, ResourceLocation soundId) {
		BlockPos pos = session.stationPos;
		session.world.playSound(null,
				pos.getX() + 0.5D, pos.getY() + 1.0D,
				pos.getZ() + 0.5D, SoundEvent.createVariableRangeEvent(soundId),
				SoundSource.BLOCKS, 1.0F, 1.0F);
	}

	private static Session removeSession(UUID playerUuid) {
		DRESSING_SOUND_MASKS.remove(playerUuid);
		return SESSIONS.remove(playerUuid);
	}

	private static ArmorDressingStationBlockEntity station(
			ServerLevel world, BlockPos pos) {
		return world.getBlockEntity(pos)
				instanceof ArmorDressingStationBlockEntity station
						? station : null;
	}

	private static void restorePlayer(ServerPlayer player,
			Session session) {
		player.setNoGravity(false);
		player.noPhysics = false;
		player.setDeltaMovement(0.0D, 0.0D, 0.0D);
		player.hurtMarked = true;
		player.teleportTo(session.world,
				session.returnPosition.x, session.returnPosition.y,
				session.returnPosition.z, java.util.Set.<RelativeMovement>of(),
				session.returnYaw, session.returnPitch);
	}

	private static void completePlayer(ServerPlayer player,
			Session session) {
		player.setDeltaMovement(0.0D, 0.0D, 0.0D);
		player.hurtMarked = true;
		// The player has occupied the station position for the whole clip.
		// Re-teleporting here sends the pre-entry yaw/pitch back to the client,
		// which snaps a free third-person camera at the exact animation tail.
		// Only orient the authored body; leave the camera rotation untouched.
		player.setYBodyRot(session.stationYaw);
		player.yBodyRotO = session.stationYaw;
	}

	private static void mountPlayer(ServerPlayer player, Session session,
			ArmorDressingStationBlockEntity station) {
		completePlayer(player, session);
		mountAt(player, session.world, session.stationPos, station,
				session.stationPosition, session.stationYaw,
				session.returnYaw, session.returnPitch);
	}

	private static boolean mountAt(ServerPlayer player,
			ServerLevel world, BlockPos stationPos,
			ArmorDressingStationBlockEntity station,
			Vec3 position, float yaw, float returnYaw,
			float returnPitch) {
		Minecart seat = null;
		UUID existingSeatUuid = station.seatEntityUuid();
		if (existingSeatUuid != null
				&& world.getEntity(existingSeatUuid)
						instanceof Minecart existingSeat) {
			if (player.getVehicle() == existingSeat) {
				seat = existingSeat;
			} else {
				for (Entity passenger :
						List.copyOf(existingSeat.getPassengers())) {
					passenger.stopRiding();
				}
				existingSeat.discard();
				station.clearSeat();
			}
		} else if (existingSeatUuid != null) {
			station.clearSeat();
		}
		if (seat == null) {
			seat = spawnStationSeat(world, position, yaw);
			if (player.getVehicle() != null) {
				player.stopRiding();
			}
			player.startRiding(seat, true);
		}
		if (player.getVehicle() != seat) {
			seat.discard();
			return false;
		}
		seat.setDeltaMovement(0.0D, 0.0D, 0.0D);
		seat.hurtMarked = true;
		MOUNTED.put(player.getUUID(), new MountedSession(
				world, stationPos, seat.getUUID(), position, yaw,
				returnYaw, returnPitch));
		station.finishDressing(seat.getUUID());
		broadcastMount(stationPos, player.getId(), true, world);
		BackpackPlatform.broadcastState(player);
		return true;
	}

	private static UUID createAndMountSeat(ServerPlayer player,
			ServerLevel world, Vec3 position, float yaw) {
		Minecart seat = spawnStationSeat(world, position, yaw);
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		player.startRiding(seat, true);
		if (player.getVehicle() != seat) {
			seat.discard();
			return null;
		}
		seat.setDeltaMovement(0.0D, 0.0D, 0.0D);
		seat.hurtMarked = true;
		return seat.getUUID();
	}

	private static Minecart spawnStationSeat(ServerLevel world,
			Vec3 position, float yaw) {
		Minecart seat = new Minecart(
				world, position.x, position.y, position.z);
		seat.setInvisible(true);
		seat.setInvulnerable(true);
		seat.setNoGravity(true);
		seat.setSilent(true);
		seat.setCustomName(Component.literal(SEAT_NAME));
		seat.setCustomNameVisible(false);
		seat.setYRot(yaw);
		seat.addTag("mechaniciancombat_armor_station_seat");
		world.addFreshEntity(seat);
		return seat;
	}

	private static void abortStart(ServerPlayer player,
			ServerLevel world, Vec3 returnPosition, float returnYaw,
			float returnPitch) {
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		player.setNoGravity(false);
		player.noPhysics = false;
		player.setDeltaMovement(0.0D, 0.0D, 0.0D);
		player.hurtMarked = true;
		player.teleportTo(world, returnPosition.x, returnPosition.y,
				returnPosition.z, java.util.Set.<RelativeMovement>of(),
				returnYaw, returnPitch);
	}

	private static boolean isEquippedArmorPiece(ServerPlayer player,
			EquipmentSlot slot, MechanicianArmorPiece piece) {
		return player.getItemBySlot(slot).getItem() instanceof MechanicianArmorItem armor
				&& armor.piece() == piece;
	}

	/**
	 * True only when the player possesses a complete 4-piece Mechanician suit
	 * (undersuit + chestplate + leggings + boots) across equipped slots and
	 * inventory. Partial sets must never be allowed to enter the dressing
	 * station or equip incomplete pieces.
	 */
	private static boolean hasCompleteAvailableSet(ServerPlayer player) {
		boolean hasUndersuit = MechanicianUndersuitItem.isEquipped(player)
				|| findSlot(player, MechanicianUndersuitItem.class) >= 0;
		boolean hasChest = isEquippedArmorPiece(player, EquipmentSlot.CHEST,
				MechanicianArmorPiece.CHESTPLATE)
				|| findArmorSlot(player, MechanicianArmorPiece.CHESTPLATE) >= 0;
		boolean hasLegs = isEquippedArmorPiece(player, EquipmentSlot.LEGS,
				MechanicianArmorPiece.LEGGINGS)
				|| findArmorSlot(player, MechanicianArmorPiece.LEGGINGS) >= 0;
		boolean hasBoots = isEquippedArmorPiece(player, EquipmentSlot.FEET,
				MechanicianArmorPiece.BOOTS)
				|| findArmorSlot(player, MechanicianArmorPiece.BOOTS) >= 0;
		return hasUndersuit && hasChest && hasLegs && hasBoots;
	}

	private static boolean canEquipUndersuit(ServerPlayer player) {
		return findSlot(player, MechanicianUndersuitItem.class) >= 0;
	}

	private static boolean equipCompleteSet(ServerPlayer player) {
		if (!hasCompleteAvailableSet(player)) {
			player.displayClientMessage(Component.translatable(
					"message.mechaniciancombat.armor_equip_failed"), true);
			return false;
		}
		if (!MechanicianUndersuitItem.isEquipped(player)
				&& !equipUndersuit(player)) {
			return false;
		}
		equipArmorIfMissing(player, MechanicianArmorPiece.CHESTPLATE,
				EquipmentSlot.CHEST);
		equipArmorIfMissing(player, MechanicianArmorPiece.LEGGINGS,
				EquipmentSlot.LEGS);
		equipArmorIfMissing(player, MechanicianArmorPiece.BOOTS,
				EquipmentSlot.FEET);
		player.containerMenu.broadcastChanges();
		com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
		return true;
	}

	private static boolean equipAvailableParts(ServerPlayer player) {
		if (!hasCompleteAvailableSet(player)) {
			player.displayClientMessage(Component.translatable(
					"message.mechaniciancombat.armor_equip_failed"), true);
			return false;
		}
		boolean changed = false;
		if (!MechanicianUndersuitItem.isEquipped(player)) {
			changed = equipUndersuit(player);
		}
		if (!MechanicianUndersuitItem.isEquipped(player)) {
			player.containerMenu.broadcastChanges();
			com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
			return changed;
		}
		changed |= equipArmorIfMissing(player,
				MechanicianArmorPiece.CHESTPLATE, EquipmentSlot.CHEST);
		changed |= equipArmorIfMissing(player,
				MechanicianArmorPiece.LEGGINGS, EquipmentSlot.LEGS);
		changed |= equipArmorIfMissing(player,
				MechanicianArmorPiece.BOOTS, EquipmentSlot.FEET);
		player.containerMenu.broadcastChanges();
		com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
		return MechanicianUndersuitItem.isWearingFullSet(player);
	}

	private static boolean equipUndersuit(ServerPlayer player) {
		if (MechanicianUndersuitItem.isEquipped(player)) {
			return false;
		}
		int undersuitSlot = findSlot(player,
				MechanicianUndersuitItem.class);
		if (undersuitSlot < 0) {
			return false;
		}
		ItemStack undersuit = takeOne(player, undersuitSlot);
		ItemStack previous = player.getItemBySlot(EquipmentSlot.HEAD);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, undersuit);
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
		if (!previous.isEmpty()) {
			returnStack(player, previous);
		}
		return true;
	}

	private static boolean equipArmorIfMissing(ServerPlayer player,
			MechanicianArmorPiece piece, EquipmentSlot slot) {
		if (player.getItemBySlot(slot).getItem()
				instanceof MechanicianArmorItem armor
				&& armor.piece() == piece) {
			return false;
		}
		int inventorySlot = findArmorSlot(player, piece);
		if (inventorySlot < 0) {
			return false;
		}
		equipArmor(player, piece, slot);
		return true;
	}

	private static void equipArmor(ServerPlayer player,
			MechanicianArmorPiece piece, EquipmentSlot slot) {
		int inventorySlot = findArmorSlot(player, piece);
		if (inventorySlot < 0) {
			return;
		}
		ItemStack armor = takeOne(player, inventorySlot);
		ArmorUpgradeData.setStationLocked(armor, true);
		ItemStack previous = player.getItemBySlot(slot);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(slot, armor);
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
		if (!previous.isEmpty()) {
			returnStack(player, previous);
		}
	}

	private static ItemStack takeOne(ServerPlayer player, int slot) {
		ItemStack stack = player.getInventory().getItem(slot);
		if (stack.isEmpty()) {
			return ItemStack.EMPTY;
		}
		ItemStack result = stack.copyWithCount(1);
		stack.shrink(1);
		player.getInventory().setItem(slot,
				stack.isEmpty() ? ItemStack.EMPTY : stack);
		return result;
	}

	private static void returnStack(ServerPlayer player, ItemStack stack) {
		if (!stack.isEmpty() && !player.getInventory().add(stack)) {
			player.drop(stack, false);
		}
	}

	private static int findSlot(ServerPlayer player,
			Class<? extends Item> type) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			if (type.isInstance(player.getInventory().getItem(slot).getItem())) {
				return slot;
			}
		}
		return -1;
	}

	private static int findArmorSlot(ServerPlayer player,
			MechanicianArmorPiece piece) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof MechanicianArmorItem armor
					&& armor.piece() == piece) {
				return slot;
			}
		}
		return -1;
	}

	private static void broadcast(BlockPos pos, int playerId, boolean active,
			ServerLevel world) {
		ArmorDressingStatePayload payload =
				new ArmorDressingStatePayload(pos, playerId, active);
		for (ServerPlayer viewer : world.getServer().getPlayerList().getPlayers()) {
			ModNetwork.send(viewer, payload);
		}
	}

	private static void broadcastMount(BlockPos pos, int playerId,
			boolean mounted, ServerLevel world) {
		com.mechaniciancombat.net.ArmorDressingMountPayload payload =
				new com.mechaniciancombat.net.ArmorDressingMountPayload(
						pos, playerId, mounted);
		for (ServerPlayer viewer : world.getServer().getPlayerList().getPlayers()) {
			ModNetwork.send(viewer, payload);
		}
	}

	private ArmorDressingStationService() {
	}
}
