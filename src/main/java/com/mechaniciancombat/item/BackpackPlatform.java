package com.mechaniciancombat.item;

import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.block.ArmorDressingStationService;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Stable runtime facade for the integrated Warden backpack.
 *
 * <p>The equipped undersuit is the single persistent data root. The legacy
 * Accessories-backed virtual backpack is migrated once and then removed.
 * Business systems read {@link #stack(LivingEntity)}; renderers use the
 * synthetic {@link #renderStack(LivingEntity)} view.</p>
 */
public final class BackpackPlatform {
	public static final int CURRENT_SCHEMA_VERSION = 2;
	public static final String SCHEMA_VERSION_KEY =
			"mechaniciancombat_suit_schema_version";
	public static final String VISIBLE_DATA_KEY =
			"mechaniciancombat_backpack_visible";
	private static final String LEGACY_MIGRATED_DATA_KEY =
			"mechaniciancombat_suit_backpack_migrated";
	private static final int RECONCILE_INTERVAL_TICKS = 10;
	private static final Set<UUID> DIRTY_STATES =
			ConcurrentHashMap.newKeySet();
	private static final Map<UUID, PlatformState> LAST_SENT_STATES =
			new HashMap<>();
	private static final Map<UUID, RenderCache> RENDER_CACHE =
			new HashMap<>();

	private record PlatformState(boolean unlocked, boolean visible) {
	}

	private record RenderCache(ItemStack stack, long tick) {
	}

	public static ItemStack stack(LivingEntity entity) {
		ItemStack suit = suit(entity);
		return suit.isEmpty()
				|| !MechanicianUndersuitItem.isWearingFullSet(entity)
				|| !SuitProfessionRegistry.supportsBackpack(suit)
				? ItemStack.EMPTY : suit;
	}

	/**
	 * Backpack functionality stays enabled while the model is hidden.
	 */
	public static boolean isUnlocked(LivingEntity entity) {
		return entity != null && !stack(entity).isEmpty();
	}

	public static boolean isVisible(LivingEntity entity) {
		return isVisible(stack(entity));
	}

	public static boolean isVisible(ItemStack backpack) {
		if (backpack == null || backpack.isEmpty()) {
			return false;
		}
		var data = StackNbt.copy(backpack);
		return !data.contains(VISIBLE_DATA_KEY)
				|| data.getBoolean(VISIBLE_DATA_KEY);
	}

	/**
	 * Model-only stack. Returning empty here must never disable backpack logic.
	 */
	public static ItemStack renderStack(LivingEntity entity) {
		long tick = entity == null || entity.level() == null
				? 0L : entity.level().getGameTime();
		if (tick > 0L && tick % 200L == 0L) {
			RENDER_CACHE.values().removeIf(
					entry -> entry.tick() < tick - 200L);
		}
		RenderCache cached = entity == null ? null
				: RENDER_CACHE.get(entity.getUUID());
		if (cached != null && cached.tick() == tick) {
			return cached.stack();
		}
		ItemStack backpack = stack(entity);
		SuitProfession profession = backpack.isEmpty()
				? null : SuitProfessionRegistry.resolve(backpack);
		if (backpack.isEmpty() || !isVisible(backpack)
				|| profession == null
				|| profession.resolveBackpackVisual(backpack) == null) {
			if (entity != null) {
				RENDER_CACHE.put(entity.getUUID(),
						new RenderCache(ItemStack.EMPTY, tick));
			}
			return ItemStack.EMPTY;
		}
		ItemStack render = new ItemStack(
				com.mechaniciancombat.TkGunServer.COMBAT_BACKPACK);
		CompoundTag data = StackNbt.copy(backpack);
		data.putString(SuitProfessionRegistry.PROFESSION_DATA_KEY,
				profession.id().toString());
		StackNbt.update(render,
				custom -> custom.merge(data));
		if (entity != null) {
			RENDER_CACHE.put(entity.getUUID(),
					new RenderCache(render, tick));
		}
		return render;
	}

	public static void clearRenderCache() {
		RENDER_CACHE.clear();
	}

	public static boolean setVisible(LivingEntity entity, boolean visible) {
		if (!(entity instanceof ServerPlayer player)
				|| !isUnlocked(player)) {
			return false;
		}
		ItemStack suit = suit(player);
		if (suit.isEmpty()) {
			return false;
		}
		StackNbt.update(suit,
					nbt -> nbt.putBoolean(VISIBLE_DATA_KEY, visible));
		markSuitChanged(player);
		return true;
	}

	public static boolean toggleVisible(ServerPlayer player) {
		boolean visible = !isVisible(player);
		return setVisible(player, visible) && visible == isVisible(player);
	}

	/**
	 * Guards the future dressing-station button against remote or stale UI
	 * requests. The caller must still be mounted on the matching active station.
	 */
	public static boolean canToggleAtStation(ServerPlayer player,
			BlockPos stationPos) {
		return player != null
				&& stationPos != null
				&& ArmorDressingStationService.isMounted(player)
				&& stationPos.equals(
						ArmorDressingStationService.mountedStationPos(player))
				&& isUnlocked(player);
	}

	public static void broadcastState(ServerPlayer owner) {
		MinecraftServer server = owner.getServer();
		if (server == null) {
			return;
		}
		PlatformState state = state(owner);
		for (ServerPlayer viewer :
				server.getPlayerList().getPlayers()) {
			sendState(viewer, owner, state);
		}
		LAST_SENT_STATES.put(owner.getUUID(), state);
		DIRTY_STATES.remove(owner.getUUID());
	}

	public static void markStateDirty(ServerPlayer owner) {
		if (owner != null) {
			DIRTY_STATES.add(owner.getUUID());
		}
	}

	/**
	 * Flushes only changed player states. A low-frequency O(players) scan acts
	 * as a safety net for armor mutations coming from third-party code.
	 */
	public static void tick(MinecraftServer server) {
		if (server.getTickCount() % RECONCILE_INTERVAL_TICKS == 0) {
			for (ServerPlayer player :
					server.getPlayerList().getPlayers()) {
				if (!state(player).equals(
						LAST_SENT_STATES.get(player.getUUID()))) {
					DIRTY_STATES.add(player.getUUID());
				}
			}
		}
		if (DIRTY_STATES.isEmpty()) {
			return;
		}
		for (UUID uuid : new HashSet<>(DIRTY_STATES)) {
			ServerPlayer owner =
					server.getPlayerList().getPlayer(uuid);
			if (owner == null) {
				DIRTY_STATES.remove(uuid);
				LAST_SENT_STATES.remove(uuid);
				continue;
			}
			if (state(owner).equals(LAST_SENT_STATES.get(uuid))) {
				DIRTY_STATES.remove(uuid);
				continue;
			}
			broadcastState(owner);
		}
	}

	public static void onPlayerJoin(ServerPlayer viewer) {
		MinecraftServer server = viewer.getServer();
		if (server == null) {
			return;
		}
		for (ServerPlayer owner :
				server.getPlayerList().getPlayers()) {
			PlatformState state = state(owner);
			sendState(viewer, owner, state);
			LAST_SENT_STATES.put(owner.getUUID(), state);
		}
		broadcastState(viewer);
	}

	public static void onPlayerDisconnect(UUID playerUuid) {
		if (playerUuid != null) {
			DIRTY_STATES.remove(playerUuid);
			LAST_SENT_STATES.remove(playerUuid);
		}
	}

	public static void clearServerState() {
		DIRTY_STATES.clear();
		LAST_SENT_STATES.clear();
	}

	private static void sendState(ServerPlayer viewer,
			ServerPlayer owner, PlatformState state) {
		ModNetwork.send(viewer,
				new com.mechaniciancombat.net.BackpackPlatformStatePayload(
						owner.getId(), state.unlocked(), state.visible()));
	}

	private static PlatformState state(ServerPlayer player) {
		return new PlatformState(isUnlocked(player), isVisible(player));
	}

	/**
	 * Runs all item-component schema migrations before consumers read the
	 * undersuit. Version 2 consolidates legacy armor-piece module storage and
	 * the Accessories virtual backpack into the undersuit root.
	 */
	public static boolean ensureDataCurrent(ServerPlayer player) {
		ItemStack suit = suit(player);
		if (suit.isEmpty()) {
			return false;
		}
		CompoundTag data = StackNbt.copy(suit);
		int fromVersion = data.contains(SCHEMA_VERSION_KEY)
				? data.getInt(SCHEMA_VERSION_KEY) : 0;
		if (fromVersion >= CURRENT_SCHEMA_VERSION) {
			return false;
		}
		if (fromVersion < 2) {
			migrateLegacyVirtualBackpack(player);
			ArmorUpgradeData.migrateLegacyPartsToSuit(player);
		}
		suit = suit(player);
		if (suit.isEmpty()) {
			return false;
		}
		StackNbt.update(suit,
				nbt -> nbt.putInt(
						SCHEMA_VERSION_KEY, CURRENT_SCHEMA_VERSION));
		markSuitChanged(player);
		TkGun.LOGGER.info(
				"[mechaniciancombat] suit data schema {} -> {} player={}",
				fromVersion, CURRENT_SCHEMA_VERSION,
				player.getName().getString());
		return true;
	}

	/**
	 * Copies all backpack-owned component keys from the old virtual
	 * Accessories item into the undersuit, then clears and removes the virtual
	 * item. Ammunition is cleared only after it has been copied so the legacy
	 * unequip callback cannot return the same payload a second time.
	 */
	public static boolean migrateLegacyVirtualBackpack(
			ServerPlayer player) {
		ItemStack suit = suit(player);
		if (suit.isEmpty() || !SuitProfessionRegistry.supportsBackpack(suit)) {
			return false;
		}
		CompoundTag suitData = StackNbt.copy(suit);
		if (suitData.getBoolean(LEGACY_MIGRATED_DATA_KEY)) {
			return false;
		}
		ItemStack legacy = CombatBackpackItem.equippedStack(player);
		if (legacy.isEmpty()
				|| !CombatBackpackItem.isVirtualWardenStack(legacy)) {
			StackNbt.update(suit,
					data -> data.putBoolean(
							LEGACY_MIGRATED_DATA_KEY, true));
			markSuitChanged(player);
			return false;
		}
		CompoundTag legacyData = StackNbt.copy(legacy);
		StackNbt.update(suit, data -> {
			for (String key : legacyData.getAllKeys()) {
				if (key.startsWith("mechaniciancombat_backpack_")) {
					data.put(key, legacyData.get(key).copy());
				}
			}
			data.putBoolean(LEGACY_MIGRATED_DATA_KEY, true);
		});
		BackpackAmmoData.clearStored(legacy);
		CombatBackpackItem.removeVirtualWardenStack(player);
		BackpackUpgradeData.setCore(suit, true);
		BackpackUpgradeData.setCoreSlot(suit, 0);
		markSuitChanged(player);
		TkGun.LOGGER.info(
				"[mechaniciancombat] migrated backpack data to undersuit player={}",
				player.getName().getString());
		return true;
	}

	/** Rebuilds the equipped-head component snapshot so all clients see changes. */
	public static void markSuitChanged(ServerPlayer player) {
		ItemStack suit = suit(player);
		if (suit.isEmpty()) {
			return;
		}
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, suit.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
		player.getInventory().setChanged();
		RENDER_CACHE.remove(player.getUUID());
		markStateDirty(player);
	}

	private static ItemStack suit(LivingEntity entity) {
		if (entity == null) {
			return ItemStack.EMPTY;
		}
		ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
		return head.getItem() instanceof MechanicianUndersuitItem
				? head : ItemStack.EMPTY;
	}

	private BackpackPlatform() {
	}
}
