package com.mechaniciancombat.item;

import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Crash-safe ledger for ammunition removed from a backpack before it can be
 * returned to the player. Entries carry a stable transaction id so a pending
 * return cannot be queued twice for the same backpack.
 */
public final class BackpackAmmoReturnState extends SavedData {
	private static final String STATE_KEY =
			"mechaniciancombat_backpack_ammo_returns";
	private static final String ENTRIES_KEY = "Returns";
	public record Entry(UUID transactionId, UUID playerUuid,
			UUID backpackId, ItemStack backpackTemplate,
			ItemStack storedAmmo, long createdAt, int attempts,
			long nextRetryAt) {
	}

	private final List<Entry> entries = new ArrayList<>();

	public static BackpackAmmoReturnState get(ServerPlayer player) {
		MinecraftServer server = player.getServer();
		if (server == null || server.overworld() == null) {
			return null;
		}
		return server.overworld().getDataStorage()
				.computeIfAbsent(BackpackAmmoReturnState::load,
						BackpackAmmoReturnState::new, STATE_KEY);
	}

	public List<Entry> entriesFor(UUID playerUuid) {
		return entries.stream()
				.filter(entry -> entry.playerUuid().equals(playerUuid))
				.toList();
	}

	public void enqueue(UUID playerUuid, UUID backpackId,
			ItemStack backpackTemplate, ItemStack storedAmmo) {
		entries.removeIf(existing ->
				existing.playerUuid().equals(playerUuid)
						&& sameBackpack(existing, backpackId,
								backpackTemplate));
		entries.add(new Entry(UUID.randomUUID(), playerUuid, backpackId,
				backpackTemplate.copy(), storedAmmo.copy(),
				System.currentTimeMillis(), 0, 0L));
		setDirty();
	}

	public void defer(UUID transactionId, int attempts,
			long nextRetryAt) {
		for (int index = 0; index < entries.size(); index++) {
			Entry entry = entries.get(index);
			if (!entry.transactionId().equals(transactionId)) {
				continue;
			}
			entries.set(index, new Entry(entry.transactionId(),
					entry.playerUuid(), entry.backpackId(),
					entry.backpackTemplate(), entry.storedAmmo(),
					entry.createdAt(), attempts, nextRetryAt));
			setDirty();
			return;
		}
	}

	public void consume(UUID transactionId) {
		if (entries.removeIf(
				entry -> entry.transactionId().equals(transactionId))) {
			setDirty();
		}
	}

	public void discardPlayer(UUID playerUuid) {
		if (entries.removeIf(
				entry -> entry.playerUuid().equals(playerUuid))) {
			setDirty();
		}
	}

	private static boolean sameBackpack(Entry entry, UUID backpackId,
			ItemStack template) {
		if (entry.backpackId() != null || backpackId != null) {
			return backpackId != null
					&& backpackId.equals(entry.backpackId());
		}
		return ItemStack.matches(entry.backpackTemplate(), template);
	}

	private static BackpackAmmoReturnState load(CompoundTag nbt) {
		BackpackAmmoReturnState state = new BackpackAmmoReturnState();
		if (!nbt.contains(ENTRIES_KEY)) {
			return state;
		}
		ListTag list = nbt.getList(
				ENTRIES_KEY, Tag.TAG_COMPOUND);
		for (int index = 0; index < list.size(); index++) {
			CompoundTag entry = list.getCompound(index);
			try {
				UUID transactionId = entry.getUUID("Transaction");
				UUID playerUuid = entry.getUUID("Player");
				UUID backpackId = entry.hasUUID("BackpackId")
						? entry.getUUID("BackpackId") : null;
				ItemStack backpack = ItemStack.of(
						entry.getCompound("Backpack"));
				ItemStack stored = ItemStack.of(
						entry.getCompound("StoredAmmo"));
				if (playerUuid == null || backpack.isEmpty()
						|| stored.isEmpty()) {
					continue;
				}
				state.entries.add(new Entry(transactionId, playerUuid,
						backpackId, backpack, stored,
						entry.getLong("CreatedAt"),
						Math.max(0, entry.getInt("Attempts")),
						Math.max(0L, entry.getLong("NextRetryAt"))));
			} catch (RuntimeException ignored) {
				// A malformed entry must not prevent the world from loading.
			}
		}
		return state;
	}

	@Override
	public CompoundTag save(CompoundTag nbt) {
		ListTag list = new ListTag();
		for (Entry entry : entries) {
			CompoundTag encoded = new CompoundTag();
			encoded.putUUID("Transaction", entry.transactionId());
			encoded.putUUID("Player", entry.playerUuid());
			if (entry.backpackId() != null) {
				encoded.putUUID("BackpackId", entry.backpackId());
			}
			CompoundTag backpackTag = new CompoundTag();
			entry.backpackTemplate().save(backpackTag);
			encoded.put("Backpack", backpackTag);
			CompoundTag storedTag = new CompoundTag();
			entry.storedAmmo().save(storedTag);
			encoded.put("StoredAmmo", storedTag);
			encoded.putLong("CreatedAt", entry.createdAt());
			encoded.putInt("Attempts", entry.attempts());
			encoded.putLong("NextRetryAt", entry.nextRetryAt());
			list.add(encoded);
		}
		nbt.put(ENTRIES_KEY, list);
		return nbt;
	}
}
