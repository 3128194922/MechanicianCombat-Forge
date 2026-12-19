package com.mechaniciancombat.block;

import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.ArmorHelmetController;
import com.mechaniciancombat.item.ArmorPartItem;
import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianArmorPiece;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.net.ArmorDressingMountPayload;
import com.mechaniciancombat.net.ArmorDressingStatePayload;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-authoritative dressing sequence and temporary player containment. */
public final class ArmorDressingStationService {
	/** 2.5 s authored clip plus a 3-tick hold on its final pose. */
	public static final int DRESSING_TICKS = 53;
	private static final int ACTIVE_ENTRY_TICKS = 23;
	private static final int HELMET_CLOSE_TICKS = 25;
	private static final String DRESSING_ANIMATION = "盔甲着装";
	private static final String ACTIVE_DRESSING_ANIMATION = "盔甲着装2";
	private static final String ACTIVE_ENTRY_ANIMATION = "盔甲着装3";
	public static final String SEAT_NAME =
			"mechaniciancombat_armor_station_seat";
	private static final Map<UUID, Session> SESSIONS = new HashMap<>();
	private static final Map<UUID, MountedSession> MOUNTED = new HashMap<>();
	private static final Set<UUID> HELMET_CLOSES_SENT = new HashSet<>();
	private static final int MOUNT_SETTLE_TICKS = 2;
	private static final int[] DRESSING_SOUND_TICKS =
			{0, 4, 8, 20, 21, 28, 40};
	private static final SoundEvent[] DRESSING_SOUNDS = {
			sound(com.mechaniciancombat.TkGun.SND_HELMET_STEAM_HISS),
			sound(com.mechaniciancombat.TkGun.SND_RELOAD2),
			sound(com.mechaniciancombat.TkGun.SND_HUNTER_MECH4),
			sound(com.mechaniciancombat.TkGun.SND_ARMOR_DRESSING_BOLT),
			sound(com.mechaniciancombat.TkGun.SND_IMPACT),
			sound(com.mechaniciancombat.TkGun.SND_ARMOR_DRESSING_CHARGE),
			sound(com.mechaniciancombat.TkGun.SND_ARMOR_DRESSING_BOLT)
	};
	private static final int[] ACTIVE_ENTRY_SOUND_TICKS = {0, 4, 8};
	private static final SoundEvent[] ACTIVE_ENTRY_SOUNDS = {
			sound(com.mechaniciancombat.TkGun.SND_HELMET_STEAM_HISS),
			sound(com.mechaniciancombat.TkGun.SND_RELOAD2),
			sound(com.mechaniciancombat.TkGun.SND_HUNTER_MECH4)
	};
	private static final Map<UUID, Integer> SOUND_MASKS = new HashMap<>();

	private record Session(ServerLevel level, BlockPos stationPos,
			Vec3 returnPosition, float returnYaw, float returnPitch,
			Vec3 stationPosition, float stationYaw, long endTick,
			long helmetCloseTick, boolean activeRefresh,
			boolean alreadyArmored) {
	}

	private static final class MountedSession {
		final ServerLevel level;
		final BlockPos stationPos;
		final Vec3 position;
		final float yaw;
		final float returnYaw;
		final float returnPitch;
		int settleTicks = MOUNT_SETTLE_TICKS;

		private MountedSession(ServerLevel level, BlockPos stationPos,
				Vec3 position, float yaw, float returnYaw,
				float returnPitch) {
			this.level = level;
			this.stationPos = stationPos;
			this.position = position;
			this.yaw = yaw;
			this.returnYaw = returnYaw;
			this.returnPitch = returnPitch;
		}
	}

	private record CurioSlot(String id, int index) {
	}

	public static boolean start(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		ServerLevel level = player.serverLevel();
		if (SESSIONS.containsKey(player.getUUID())
				|| isRunning(level, station.getBlockPos())) {
			return false;
		}
		if (!hasCompleteInventorySet(player)) {
			com.mechaniciancombat.TkGun.LOGGER.info(
					"[tkgun] 着装台启动失败：背包缺整套护甲/底衣 player={}",
					player.getName().getString());
			player.displayClientMessage(Component.translatable(
					"message.tkgun.requires_armor_inventory"), true);
			return false;
		}
		if (!MechanicianUndersuitItem.isEquipped(player)
				&& findSlot(player, MechanicianUndersuitItem.class) < 0) {
			com.mechaniciancombat.TkGun.LOGGER.info(
					"[tkgun] 着装台启动失败：无底衣 player={}",
					player.getName().getString());
			player.displayClientMessage(Component.translatable(
					"message.tkgun.requires_undersuit_slot"), true);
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
		long startTick = level.getGameTime();
		long endTick = startTick + DRESSING_TICKS;
		beginContainment(player, level, destination, stationYaw);
		Session session = new Session(level, station.getBlockPos(),
				returnPosition, returnYaw, returnPitch, destination,
				stationYaw, endTick, startTick + HELMET_CLOSE_TICKS,
				false, false);
		SESSIONS.put(player.getUUID(), session);
		beginSounds(player.getUUID(), session, false);
		ArmorHelmetController.syncForDressingStation(player);
		station.beginDressing(player.getUUID(), startTick, endTick,
				null, DRESSING_ANIMATION);
		broadcast(station.getBlockPos(), player.getId(), true, level);
		return true;
	}

	public static boolean startArmoredEntry(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		return startActiveEntry(player, station, ACTIVE_ENTRY_ANIMATION,
				ACTIVE_ENTRY_TICKS, false, true);
	}

	private static boolean startActiveDressing(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		return startActiveEntry(player, station, ACTIVE_DRESSING_ANIMATION,
				DRESSING_TICKS, true, false);
	}

	private static boolean startActiveEntry(ServerPlayer player,
			ArmorDressingStationBlockEntity station, String animationName,
			int durationTicks, boolean activeRefresh,
			boolean alreadyArmored) {
		ServerLevel level = player.serverLevel();
		if (SESSIONS.containsKey(player.getUUID())
				|| isRunning(level, station.getBlockPos())) {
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
		long startTick = level.getGameTime();
		long endTick = startTick + durationTicks;
		beginContainment(player, level, destination, stationYaw);
		Session session = new Session(level, station.getBlockPos(),
				returnPosition, returnYaw, returnPitch, destination,
				stationYaw, endTick,
				alreadyArmored ? 0L : startTick + HELMET_CLOSE_TICKS,
				activeRefresh, alreadyArmored);
		SESSIONS.put(player.getUUID(), session);
		beginSounds(player.getUUID(), session, alreadyArmored);
		ArmorHelmetController.syncForDressingStation(player);
		station.beginDressing(player.getUUID(), startTick, endTick,
				null, animationName);
		broadcast(station.getBlockPos(), player.getId(), true, level);
		return true;
	}

	public static void tick(MinecraftServer server) {
		for (Map.Entry<UUID, Session> entry : List.copyOf(SESSIONS.entrySet())) {
			UUID playerId = entry.getKey();
			Session session = entry.getValue();
			ServerPlayer player = server.getPlayerList().getPlayer(playerId);
			if (player == null) {
				finishWithoutPlayer(session);
				removeSession(playerId);
				continue;
			}
			player.setDeltaMovement(Vec3.ZERO);
			player.hurtMarked = true;
			player.fallDistance = 0.0F;
			tickSounds(playerId, session);
			if (session.helmetCloseTick > 0L
					&& session.level.getGameTime() >= session.helmetCloseTick
					&& HELMET_CLOSES_SENT.add(playerId)) {
				ArmorHelmetController.closeForDressingStation(player);
			}
			if (session.level.getGameTime() < session.endTick) {
				continue;
			}
			boolean equipped = session.alreadyArmored
					|| (session.activeRefresh ? equipAvailableParts(player)
							: equipCompleteSet(player));
			com.mechaniciancombat.TkGun.LOGGER.info(
					"[tkgun] 着装结束 player={} equipped={} fullSet={}",
					player.getName().getString(), equipped,
					MechanicianUndersuitItem.isWearingFullSet(player));
			ArmorHelmetController.openForDressingStation(player);
			ArmorHelmetController.syncForDressingStation(player);
			ArmorDressingStationBlockEntity station = station(
					session.level, session.stationPos);
			if (station == null) {
				restorePlayer(player, session);
				removeSession(playerId);
				continue;
			}
			if (equipped) {
				boolean mounted = mountPlayer(player, session, station);
				com.mechaniciancombat.TkGun.LOGGER.info(
						"[tkgun] 着装台骑乘 player={} mounted={} phase={}",
						player.getName().getString(), mounted,
						station.phase());
			} else {
				restorePlayer(player, session);
				station.cancelDressing();
				broadcastMount(station.getBlockPos(), player.getId(), false,
						session.level);
			}
			broadcast(station.getBlockPos(), player.getId(), false,
					session.level);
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
		ArmorDressingStationBlockEntity station = station(session.level,
				session.stationPos);
		if (station != null) {
			station.cancelDressing();
			broadcast(station.getBlockPos(), player.getId(), false,
					session.level);
			broadcastMount(station.getBlockPos(), player.getId(), false,
					session.level);
		}
	}

	public static void cancelAt(ServerLevel level, BlockPos pos) {
		dismountAt(level, pos);
		for (Map.Entry<UUID, Session> entry : List.copyOf(SESSIONS.entrySet())) {
			Session session = entry.getValue();
			if (session.level != level || !session.stationPos.equals(pos)) {
				continue;
			}
			removeSession(entry.getKey());
			ServerPlayer player = level.getServer().getPlayerList()
					.getPlayer(entry.getKey());
			if (player != null) {
				restorePlayer(player, session);
				broadcast(pos, player.getId(), false, level);
				broadcastMount(pos, player.getId(), false, level);
			}
		}
	}

	public static boolean isRunning(ServerLevel level, BlockPos pos) {
		for (Session session : SESSIONS.values()) {
			if (session.level == level && session.stationPos.equals(pos)) {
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
		player.teleportTo(mounted.level, mounted.position.x,
				mounted.position.y, mounted.position.z, mounted.yaw,
				mounted.returnPitch);
		player.setNoGravity(false);
		player.noPhysics = false;
		player.setYRot(mounted.yaw);
		player.setYHeadRot(mounted.yaw);
		player.yBodyRot = mounted.yaw;
		player.setXRot(mounted.returnPitch);
		player.yRotO = mounted.yaw;
		player.yHeadRotO = mounted.yaw;
		player.yBodyRotO = mounted.yaw;
		player.xRotO = mounted.returnPitch;
		ArmorDressingStationBlockEntity station = station(mounted.level,
				mounted.stationPos);
		if (station != null) {
			station.clearSeat();
			station.clearBackpackBinding();
		}
		broadcastMount(mounted.stationPos, player.getId(), false,
				mounted.level);
	}

	public static boolean isMounted(ServerPlayer player) {
		MountedSession mounted = MOUNTED.get(player.getUUID());
		if (mounted == null) {
			return false;
		}
		if (player.isAlive() && player.distanceToSqr(
				mounted.position.x, mounted.position.y,
				mounted.position.z) <= 4.0D) {
			return true;
		}
		cleanupMountedEntry(player.getUUID(), mounted, player, true);
		return false;
	}

	public static boolean isTrackedSeat(ServerLevel level, UUID seatUuid) {
		return false;
	}

	public static boolean mountExisting(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		if (isMounted(player)
				|| isRunning(player.serverLevel(), station.getBlockPos())) {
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
			beginContainment(player, player.serverLevel(), position, yaw);
			return mountAt(player, player.serverLevel(),
					station.getBlockPos(), station, position, yaw,
					returnYaw, returnPitch);
		} else if (hasAnyInventoryArmorPart(player)) {
			return startActiveDressing(player, station);
		}
		return false;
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
		ArmorDressingStationBlockEntity station = station(
				player.serverLevel(), stationPos);
		if (station == null || station.phase()
				!= ArmorDressingStationBlockEntity.Phase.ACTIVE) {
			return false;
		}
		for (ArmorPartItem.Kind kind : ArmorPartItem.Kind.values()) {
			EquipmentSlot slot = kind.equipmentSlot();
			ItemStack armor = player.getItemBySlot(slot);
			if (!(armor.getItem() instanceof MechanicianArmorItem item)
					|| !containsKind(item.piece(), kind)) {
				continue;
			}
			ItemStack stored = ArmorUpgradeData.storedPart(armor, kind);
			if (!stored.isEmpty()) {
				returnStack(player, stored.copyWithCount(1));
			}
			ArmorUpgradeData.setStoredPart(armor, kind, ItemStack.EMPTY);
		}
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
		ItemStack undersuit = removeUndersuit(player);
		if (!undersuit.isEmpty()) {
			ArmorUpgradeData.setStationLocked(undersuit, false);
			returnStack(player, undersuit);
		}
		player.closeContainer();
		player.containerMenu.broadcastChanges();
		dismount(player);
		com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
		return true;
	}

	private static boolean containsKind(MechanicianArmorPiece piece,
			ArmorPartItem.Kind kind) {
		return switch (kind.group()) {
			case CHEST -> piece == MechanicianArmorPiece.CHESTPLATE;
			case LEGS -> piece == MechanicianArmorPiece.LEGGINGS;
			case FEET -> piece == MechanicianArmorPiece.BOOTS;
		};
	}

	private static void dismountAt(ServerLevel level, BlockPos pos) {
		for (Map.Entry<UUID, MountedSession> entry :
				List.copyOf(MOUNTED.entrySet())) {
			MountedSession mounted = entry.getValue();
			if (mounted.level != level || !mounted.stationPos.equals(pos)) {
				continue;
			}
			ServerPlayer player = level.getServer().getPlayerList()
					.getPlayer(entry.getKey());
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
			ServerPlayer player = mounted.level.getServer().getPlayerList()
					.getPlayer(entry.getKey());
			if (player == null || !player.isAlive()) {
				cleanupMountedEntry(entry.getKey(), mounted, player, true);
			} else {
				player.setDeltaMovement(Vec3.ZERO);
				player.hurtMarked = true;
				player.fallDistance = 0.0F;
				player.setNoGravity(true);
				if (player.distanceToSqr(mounted.position.x,
						mounted.position.y,
						mounted.position.z) > 0.01D) {
					player.teleportTo(mounted.level,
							mounted.position.x, mounted.position.y,
							mounted.position.z, mounted.yaw,
							mounted.returnPitch);
				}
			}
		}
	}

	private static void cleanupMountedEntry(UUID playerUuid,
			MountedSession mounted, ServerPlayer player, boolean notifyClients) {
		MOUNTED.remove(playerUuid);
		if (player != null) {
			player.setNoGravity(false);
			player.noPhysics = false;
		}
		ArmorDressingStationBlockEntity station = station(mounted.level,
				mounted.stationPos);
		if (station != null) {
			station.clearSeat();
		}
		if (notifyClients) {
			broadcastMount(mounted.stationPos,
					player == null ? -1 : player.getId(), false, mounted.level);
		}
	}

	private static void finishWithoutPlayer(Session session) {
		ArmorDressingStationBlockEntity station = station(session.level,
				session.stationPos);
		if (station != null) {
			station.cancelDressing();
			broadcast(station.getBlockPos(), -1, false, session.level);
			broadcastMount(station.getBlockPos(), -1, false, session.level);
		}
	}

	private static void beginSounds(UUID playerId, Session session,
			boolean entryOnly) {
		SOUND_MASKS.put(playerId, 1);
		int[] ticks = entryOnly ? ACTIVE_ENTRY_SOUND_TICKS
				: DRESSING_SOUND_TICKS;
		SoundEvent[] sounds = entryOnly ? ACTIVE_ENTRY_SOUNDS
				: DRESSING_SOUNDS;
		playSound(session, sounds[0]);
	}

	private static void tickSounds(UUID playerId, Session session) {
		Integer stored = SOUND_MASKS.get(playerId);
		if (stored == null) {
			return;
		}
		boolean entryOnly = session.alreadyArmored;
		int[] ticks = entryOnly ? ACTIVE_ENTRY_SOUND_TICKS
				: DRESSING_SOUND_TICKS;
		SoundEvent[] sounds = entryOnly ? ACTIVE_ENTRY_SOUNDS
				: DRESSING_SOUNDS;
		long startedAt = session.endTick
				- (entryOnly ? ACTIVE_ENTRY_TICKS : DRESSING_TICKS);
		int elapsed = (int) Math.max(0L,
				session.level.getGameTime() - startedAt);
		int mask = stored;
		for (int index = 0; index < ticks.length; index++) {
			int bit = 1 << index;
			if (elapsed >= ticks[index] && (mask & bit) == 0) {
				mask |= bit;
				playSound(session, sounds[index]);
			}
		}
		if (mask != stored) {
			SOUND_MASKS.put(playerId, mask);
		}
	}

	private static void playSound(Session session, SoundEvent sound) {
		BlockPos pos = session.stationPos;
		session.level.playSound(null, pos.getX() + 0.5D, pos.getY() + 1.0D,
				pos.getZ() + 0.5D, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
	}

	private static Session removeSession(UUID playerId) {
		SOUND_MASKS.remove(playerId);
		HELMET_CLOSES_SENT.remove(playerId);
		return SESSIONS.remove(playerId);
	}

	private static ArmorDressingStationBlockEntity station(ServerLevel level,
			BlockPos pos) {
		return level.getBlockEntity(pos)
				instanceof ArmorDressingStationBlockEntity station
						? station : null;
	}

	private static void beginContainment(ServerPlayer player, ServerLevel level,
			Vec3 destination, float stationYaw) {
		player.teleportTo(level, destination.x, destination.y, destination.z,
				stationYaw, player.getXRot());
		player.setSprinting(false);
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		player.setNoGravity(true);
		player.noPhysics = true;
	}

	private static void restorePlayer(ServerPlayer player, Session session) {
		player.setNoGravity(false);
		player.noPhysics = false;
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		player.teleportTo(session.level, session.returnPosition.x,
				session.returnPosition.y, session.returnPosition.z,
				session.returnYaw, session.returnPitch);
	}

	private static boolean mountPlayer(ServerPlayer player, Session session,
			ArmorDressingStationBlockEntity station) {
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		player.yBodyRot = session.stationYaw;
		player.yBodyRotO = session.stationYaw;
		return mountAt(player, session.level, session.stationPos, station,
				session.stationPosition, session.stationYaw,
				session.returnYaw, session.returnPitch);
	}

	private static boolean mountAt(ServerPlayer player, ServerLevel level,
			BlockPos stationPos, ArmorDressingStationBlockEntity station,
			Vec3 position, float yaw, float returnYaw, float returnPitch) {
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		player.teleportTo(level, position.x, position.y, position.z,
				yaw, returnPitch);
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		player.setNoGravity(true);
		player.noPhysics = true;
		MOUNTED.put(player.getUUID(), new MountedSession(level, stationPos,
				position, yaw, returnYaw, returnPitch));
		station.finishDressing(null);
		broadcastMount(stationPos, player.getId(), true, level);
		return true;
	}

	private static void abortStart(ServerPlayer player, ServerLevel level,
			Vec3 returnPosition, float returnYaw, float returnPitch) {
		if (player.getVehicle() != null) {
			player.stopRiding();
		}
		player.setNoGravity(false);
		player.noPhysics = false;
		player.setDeltaMovement(Vec3.ZERO);
		player.hurtMarked = true;
		player.teleportTo(level, returnPosition.x, returnPosition.y,
				returnPosition.z, returnYaw, returnPitch);
	}

	private static boolean hasCompleteInventorySet(ServerPlayer player) {
		return findSlot(player, MechanicianUndersuitItem.class) >= 0
				&& findArmorSlot(player, MechanicianArmorPiece.CHESTPLATE) >= 0
				&& findArmorSlot(player, MechanicianArmorPiece.LEGGINGS) >= 0
				&& findArmorSlot(player, MechanicianArmorPiece.BOOTS) >= 0;
	}

	private static boolean hasAnyInventoryArmorPart(ServerPlayer player) {
		return findSlot(player, MechanicianUndersuitItem.class) >= 0
				|| findArmorSlot(player,
						MechanicianArmorPiece.CHESTPLATE) >= 0
				|| findArmorSlot(player,
						MechanicianArmorPiece.LEGGINGS) >= 0
				|| findArmorSlot(player, MechanicianArmorPiece.BOOTS) >= 0;
	}

	private static boolean equipCompleteSet(ServerPlayer player) {
		if (!hasCompleteInventorySet(player)
				&& !MechanicianUndersuitItem.isEquipped(player)) {
			player.displayClientMessage(Component.translatable(
					"message.tkgun.armor_equip_failed"), true);
			return false;
		}
		if (!equipUndersuit(player)) {
			player.displayClientMessage(Component.translatable(
					"message.tkgun.requires_undersuit_slot"), true);
			return false;
		}
		equipArmorIfMissing(player,
				MechanicianArmorPiece.CHESTPLATE, EquipmentSlot.CHEST);
		equipArmorIfMissing(player,
				MechanicianArmorPiece.LEGGINGS, EquipmentSlot.LEGS);
		equipArmorIfMissing(player,
				MechanicianArmorPiece.BOOTS, EquipmentSlot.FEET);
		player.containerMenu.broadcastChanges();
		com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			player.displayClientMessage(Component.translatable(
					"message.tkgun.armor_equip_failed"), true);
			return false;
		}
		return true;
	}

	private static boolean equipAvailableParts(ServerPlayer player) {
		if (!equipUndersuit(player)) {
			player.containerMenu.broadcastChanges();
			com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
			return false;
		}
		boolean changed = false;
		changed |= equipArmorIfMissing(player,
				MechanicianArmorPiece.CHESTPLATE, EquipmentSlot.CHEST);
		changed |= equipArmorIfMissing(player,
				MechanicianArmorPiece.LEGGINGS, EquipmentSlot.LEGS);
		changed |= equipArmorIfMissing(player,
				MechanicianArmorPiece.BOOTS, EquipmentSlot.FEET);
		player.containerMenu.broadcastChanges();
		com.mechaniciancombat.ArmorAbilities.sendSnapshot(player);
		return changed;
	}

	/**
	 * Pulls an undersuit from the inventory, or moves an older one out of a
	 * non-rendering slot. The station must leave the suit in a slot the Curios
	 * renderer actually visits; otherwise the outer armor renders without the
	 * authored helmet.
	 */
	private static boolean equipUndersuit(ServerPlayer player) {
		ICuriosItemHandler inventory = curios(player);
		if (inventory == null) {
			return false;
		}
		CurioSlot equipped = findUndersuitSlot(inventory);
		if (equipped != null) {
			ICurioStacksHandler handler =
					inventory.getCurios().get(equipped.id());
			if (handler != null && renders(handler, equipped.index())) {
				return true;
			}
			return moveUndersuitToRenderingSlot(inventory, equipped);
		}
		int slot = findSlot(player, MechanicianUndersuitItem.class);
		if (slot < 0) {
			return false;
		}
		ItemStack undersuit = takeOne(player, slot);
		CurioSlot target = findRenderingSlot(inventory, undersuit);
		if (target == null) {
			returnStack(player, undersuit);
			return false;
		}
		inventory.setEquippedCurio(target.id(), target.index(), undersuit);
		ICurioStacksHandler targetHandler =
				inventory.getCurios().get(target.id());
		if (targetHandler != null && targetHandler.getStacks()
				.getStackInSlot(target.index()).getItem()
				instanceof MechanicianUndersuitItem) {
			return true;
		}
		if (!MechanicianUndersuitItem.isEquipped(player)) {
			returnStack(player, undersuit);
		}
		return false;
	}

	private static boolean moveUndersuitToRenderingSlot(
			ICuriosItemHandler inventory, CurioSlot source) {
		ICurioStacksHandler sourceHandler =
				inventory.getCurios().get(source.id());
		if (sourceHandler == null) {
			return false;
		}
		ItemStack stack = sourceHandler.getStacks()
				.getStackInSlot(source.index());
		if (stack.isEmpty()) {
			return false;
		}
		CurioSlot target = findRenderingSlot(inventory, stack);
		if (target == null) {
			return false;
		}
		inventory.setEquippedCurio(target.id(), target.index(),
				stack.copy());
		ICurioStacksHandler targetHandler =
				inventory.getCurios().get(target.id());
		if (targetHandler == null || !(targetHandler.getStacks()
				.getStackInSlot(target.index()).getItem()
				instanceof MechanicianUndersuitItem)) {
			return false;
		}
		inventory.setEquippedCurio(source.id(), source.index(),
				ItemStack.EMPTY);
		return true;
	}

	private static ItemStack removeUndersuit(ServerPlayer player) {
		ICuriosItemHandler inventory = curios(player);
		if (inventory == null) {
			return ItemStack.EMPTY;
		}
		CurioSlot slot = findUndersuitSlot(inventory);
		if (slot == null) {
			return ItemStack.EMPTY;
		}
		ICurioStacksHandler handler = inventory.getCurios().get(slot.id());
		if (handler == null) {
			return ItemStack.EMPTY;
		}
		ItemStack removed = handler.getStacks()
				.getStackInSlot(slot.index()).copy();
		inventory.setEquippedCurio(slot.id(), slot.index(), ItemStack.EMPTY);
		if (!handler.getStacks().getStackInSlot(slot.index()).isEmpty()) {
			handler.getStacks().setStackInSlot(slot.index(), ItemStack.EMPTY);
		}
		return removed;
	}

	private static ICuriosItemHandler curios(ServerPlayer player) {
		return CuriosApi.getCuriosInventory(player).resolve().orElse(null);
	}

	private static CurioSlot findUndersuitSlot(
			ICuriosItemHandler inventory) {
		for (Map.Entry<String, ICurioStacksHandler> entry :
				inventory.getCurios().entrySet()) {
			ICurioStacksHandler handler = entry.getValue();
			for (int index = 0; index < handler.getStacks().getSlots();
					index++) {
				if (handler.getStacks().getStackInSlot(index).getItem()
						instanceof MechanicianUndersuitItem) {
					return new CurioSlot(entry.getKey(), index);
				}
			}
		}
		return null;
	}

	private static CurioSlot findRenderingSlot(
			ICuriosItemHandler inventory, ItemStack stack) {
		List<String> ids = new ArrayList<>(inventory.getCurios().keySet());
		ids.sort(Comparator.comparing(id -> !"charm".equals(id)));
		for (String id : ids) {
			ICurioStacksHandler handler = inventory.getCurios().get(id);
			for (int index = 0; index < handler.getStacks().getSlots();
					index++) {
				if (!handler.getStacks().getStackInSlot(index).isEmpty()
						|| !renders(handler, index)
						|| !handler.getStacks().isItemValid(index, stack)) {
					continue;
				}
				return new CurioSlot(id, index);
			}
		}
		return null;
	}

	private static boolean renders(ICurioStacksHandler handler, int index) {
		return index >= handler.getRenders().size()
				|| Boolean.TRUE.equals(handler.getRenders().get(index));
	}

	private static boolean equipArmorIfMissing(ServerPlayer player,
			MechanicianArmorPiece piece, EquipmentSlot slot) {
		if (player.getItemBySlot(slot)
				.getItem() instanceof MechanicianArmorItem armor
				&& armor.piece() == piece) {
			ArmorUpgradeData.setStationLocked(player.getItemBySlot(slot), true);
			return false;
		}
		int inventorySlot = findArmorSlot(player, piece);
		if (inventorySlot < 0) {
			return false;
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
		return true;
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
			Class<? extends net.minecraft.world.item.Item> type) {
		for (int slot = 0; slot < player.getInventory().getContainerSize();
				slot++) {
			if (type.isInstance(player.getInventory().getItem(slot).getItem())) {
				return slot;
			}
		}
		return -1;
	}

	private static int findArmorSlot(ServerPlayer player,
			MechanicianArmorPiece piece) {
		for (int slot = 0; slot < player.getInventory().getContainerSize();
				slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof MechanicianArmorItem armor
					&& armor.piece() == piece) {
				return slot;
			}
		}
		return -1;
	}

	private static void broadcast(BlockPos pos, int playerId, boolean active,
			ServerLevel level) {
		ArmorDressingStatePayload payload =
				new ArmorDressingStatePayload(pos, playerId, active);
		for (ServerPlayer viewer : level.players()) {
			ModNetwork.send(viewer, payload);
		}
	}

	private static void broadcastMount(BlockPos pos, int playerId,
			boolean mounted, ServerLevel level) {
		ArmorDressingMountPayload payload =
				new ArmorDressingMountPayload(pos, playerId, mounted);
		for (ServerPlayer viewer : level.players()) {
			ModNetwork.send(viewer, payload);
		}
	}

	private static SoundEvent sound(net.minecraft.resources.ResourceLocation id) {
		return SoundEvent.createVariableRangeEvent(id);
	}

	private ArmorDressingStationService() {
	}
}
