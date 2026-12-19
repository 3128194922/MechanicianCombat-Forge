package com.mechaniciancombat.item;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.inventory.Slot;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/** Persistent ammunition stored by an ammo-using combat backpack. */
public final class BackpackAmmoData {
	private static final long RETURN_RETRY_BASE_MS = 20_000L;
	private static final long RETURN_RETRY_MAX_MS = 6L * 60L * 60L * 1000L;
	private static final String STORED_AMMO =
			"mechaniciancombat_backpack_stored_ammo";
	private static final String BACKPACK_ID =
			"mechaniciancombat_backpack_id";

	public static ItemStack stored(LivingEntity entity) {
		if (entity == null) {
			return ItemStack.EMPTY;
		}
		ItemStack backpack = BackpackPlatform.stack(entity);
		ItemStack decoded = stored(backpack,
				entity.level().registryAccess());
		return BackpackLauncherRules.usesAmmoStorage(entity)
				&& storageAccepts(backpack, decoded)
				? decoded : ItemStack.EMPTY;
	}

	public static ItemStack stored(ItemStack backpack,
			net.minecraft.core.RegistryAccess registries) {
		ItemStack decoded = decodedStored(backpack, registries);
		return storageAccepts(backpack, decoded)
				? decoded : ItemStack.EMPTY;
	}

	public static void setStored(ItemStack backpack, ItemStack stack,
			net.minecraft.core.RegistryAccess registries) {
		if (backpack == null || backpack.isEmpty()
				|| !BackpackUpgradeData.isCarrier(backpack)) {
			return;
		}
		if (stack != null && !stack.isEmpty()) {
			if (!storageAccepts(backpack, stack)) {
				return;
			}
			stack = stack.copyWithCount(
					Math.min(stack.getCount(),
							maxStoredCount(backpack, stack)));
		}
		ItemStack persisted = stack;
		StackNbt.update(backpack, nbt -> {
			if (persisted == null || persisted.isEmpty()) {
				nbt.remove(STORED_AMMO);
			} else {
				nbt.put(STORED_AMMO,
						persisted.copy().save(new CompoundTag()));
			}
		});
	}

	public static boolean storageAccepts(LivingEntity entity, ItemStack stack) {
		if (entity == null
				|| !BackpackLauncherRules.usesAmmoStorage(entity)) {
			return false;
		}
		return storageAccepts(
				BackpackPlatform.stack(entity), stack);
	}

	private static boolean storageAccepts(ItemStack backpack,
			ItemStack stack) {
		if (backpack == null || backpack.isEmpty()
				|| !BackpackUpgradeData.canUseLauncher(backpack)) {
			return false;
		}
		BackpackUpgradeData.LauncherType type = BackpackUpgradeData.launcherType(
				backpack);
		if (!isSingleAcceptedStack(stack)
				|| stack.getCount() > maxStoredCount(backpack, stack)) {
			return false;
		}
		return switch (type) {
			case AUTO -> ArmorUpgradeData.hasGunnerLauncher(backpack)
					&& BackpackLauncherRules.isLaunchable(stack);
			case JUMP_THRUSTER -> stack.is(Items.FIREWORK_ROCKET);
			case BATTLE_BANNER -> isBannerTotem(stack);
			default -> false;
		};
	}

	/** The dedicated slot always contains one logical stack. */
	public static boolean isSingleAcceptedStack(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.getCount() > 0
				&& (BackpackLauncherRules.isLaunchable(stack)
						|| isBannerTotem(stack));
	}

	public static int maxStoredCount(LivingEntity entity, ItemStack stack) {
		return entity == null ? 0 : maxStoredCount(
				BackpackPlatform.stack(entity), stack);
	}

	private static int maxStoredCount(ItemStack backpack, ItemStack stack) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}
		if (BackpackUpgradeData.launcherType(backpack)
						== BackpackUpgradeData.LauncherType.BATTLE_BANNER
				&& isBannerTotem(stack)) {
			return 16;
		}
		return stack.getMaxStackSize();
	}

	public static void absorbOffhand(ServerPlayer player) {
		Inventory inventory = player.getInventory();
		ItemStack offhand = inventory.getItem(
				Inventory.SLOT_OFFHAND);
		if (offhand.isEmpty()) {
			return;
		}
		ItemStack backpack = BackpackPlatform.stack(player);
		ItemStack incoming = offhand.copy();
		inventory.setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
		storeIncoming(player, backpack, incoming);
		if (!incoming.isEmpty()) {
			inventory.placeItemBackInInventory(incoming);
		}
		markChanged(player);
	}

	public static boolean storeIncoming(ServerPlayer player,
			ItemStack incoming) {
		return storeIncoming(player, BackpackPlatform.stack(player),
				incoming);
	}

	private static boolean storeIncoming(ServerPlayer player,
			ItemStack backpack, ItemStack incoming) {
		if (!storageAccepts(player, incoming)) {
			return false;
		}
		net.minecraft.core.RegistryAccess registries =
				player.serverLevel().registryAccess();
		ItemStack current = stored(backpack, registries);
		if (!current.isEmpty()
				&& !ItemStack.isSameItemSameTags(current, incoming)) {
			return false;
		}
		int count = Math.min(incoming.getCount(),
				maxStoredCount(player, incoming) - current.getCount());
		if (count <= 0) {
			return false;
		}
		ItemStack merged = current.isEmpty()
				? incoming.copyWithCount(count) : current.copy();
		if (!current.isEmpty()) {
			merged.grow(count);
		}
		setStored(backpack, merged, registries);
		incoming.shrink(count);
		markChanged(player);
		return true;
	}

	public static boolean consumeOne(ServerPlayer player) {
		ItemStack backpack = BackpackPlatform.stack(player);
		net.minecraft.core.RegistryAccess registries =
				player.serverLevel().registryAccess();
		ItemStack stored = stored(backpack, registries);
		if (stored.isEmpty()) {
			return false;
		}
		stored.shrink(1);
		setStored(backpack, stored, registries);
		markChanged(player);
		return true;
	}

	public static void returnStoredIfUnsupported(ServerPlayer player) {
		ItemStack backpack = BackpackPlatform.stack(player);
		if (backpack.isEmpty()) {
			return;
		}
		net.minecraft.core.RegistryAccess registries =
				player.serverLevel().registryAccess();
		ItemStack stored = decodedStored(backpack, registries);
		if (stored.isEmpty() || storageAccepts(backpack, stored)) {
			return;
		}
		setStored(backpack, ItemStack.EMPTY, registries);
		player.getInventory().placeItemBackInInventory(stored);
		markChanged(player);
	}

	/**
	 * Removes the dedicated-slot contents from the stack that is leaving the
	 * accessory slot. The player inventory receives them first; offerOrDrop
	 * drops any remainder when no inventory space is available.
	 */
	public static void returnStoredOnUnequip(ItemStack backpack,
			LivingEntity entity) {
		if (!(entity instanceof ServerPlayer player)
				|| backpack == null || backpack.isEmpty()) {
			return;
		}
		net.minecraft.core.RegistryAccess registries =
				player.serverLevel().registryAccess();
		ItemStack stored = decodedStored(backpack, registries);
		if (stored.isEmpty()) {
			return;
		}
		BackpackAmmoReturnState state =
				BackpackAmmoReturnState.get(player);
		if (state == null) {
			return;
		}
		state.enqueue(player.getUUID(), backpackId(backpack),
				backpack, stored);
		processPendingAmmoReturns(player);
	}

	/** Clears only the persisted slot payload, without consuming the backpack. */
	public static void clearStored(ItemStack backpack) {
		if (backpack == null || backpack.isEmpty()
				|| !BackpackUpgradeData.isCarrier(backpack)) {
			return;
		}
		StackNbt.update(backpack,
				nbt -> nbt.remove(STORED_AMMO));
	}

	/** Assigns the identity used to find the real stack after an unequip. */
	public static void ensureBackpackId(ItemStack backpack) {
		if (backpack == null || backpack.isEmpty()
				|| !BackpackUpgradeData.isCarrier(backpack)
				|| backpackId(backpack) != null) {
			return;
		}
		UUID id = UUID.randomUUID();
		StackNbt.update(backpack,
				nbt -> nbt.putUUID(BACKPACK_ID, id));
	}

	public static void tickAmmoReturns(ServerPlayer player) {
		ensureBackpackId(BackpackPlatform.stack(player));
		processPendingAmmoReturns(player);
	}

	private static void processPendingAmmoReturns(
			ServerPlayer player) {
		BackpackAmmoReturnState state =
				BackpackAmmoReturnState.get(player);
		if (state == null) {
			return;
		}
		long now = System.currentTimeMillis();
		for (BackpackAmmoReturnState.Entry pending :
				state.entriesFor(player.getUUID())) {
			if (pending.nextRetryAt() > now) {
				continue;
			}
			ItemStack actual = findUnequippedBackpack(player, pending);
			if (actual.isEmpty()) {
				int attempts = pending.attempts() + 1;
				long delay = retryDelayMs(attempts);
				state.defer(pending.transactionId(), attempts,
						now + delay);
				continue;
			}
			ItemStack stored = pending.storedAmmo().copy();
			int maximum = maxStoredCount(actual, stored);
			if (maximum > 0 && stored.getCount() > maximum) {
				stored.setCount(maximum);
			}
			clearStored(actual);
			player.getInventory().placeItemBackInInventory(stored);
			markChanged(player);
			state.consume(pending.transactionId());
		}
	}

	private static long retryDelayMs(int attempts) {
		int shift = Math.min(10, Math.max(0, attempts - 1));
		long delay = RETURN_RETRY_BASE_MS << shift;
		return Math.min(RETURN_RETRY_MAX_MS, delay);
	}

	private static ItemStack findUnequippedBackpack(
			ServerPlayer player,
			BackpackAmmoReturnState.Entry pending) {
		ItemStack equipped = BackpackPlatform.stack(player);
		UUID equippedId = backpackId(equipped);
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack candidate = inventory.getItem(slot);
			if (matchesRemovedBackpack(candidate, pending, equipped,
					equippedId)) {
				return candidate;
			}
		}
		ItemStack cursor = player.containerMenu.getCarried();
		if (matchesRemovedBackpack(cursor, pending, equipped, equippedId)) {
			return cursor;
		}
		for (Slot slot : player.containerMenu.slots) {
			ItemStack candidate = slot.getItem();
			if (matchesRemovedBackpack(candidate, pending, equipped,
					equippedId)) {
				return candidate;
			}
		}
		for (ItemEntity item : player.level().getEntitiesOfClass(
				ItemEntity.class, player.getBoundingBox().inflate(8.0D),
				item -> matchesRemovedBackpack(
						item.getItem(), pending, equipped, equippedId))) {
			return item.getItem();
		}
		return ItemStack.EMPTY;
	}

	private static boolean matchesRemovedBackpack(ItemStack candidate,
			BackpackAmmoReturnState.Entry pending,
			ItemStack equipped, UUID equippedId) {
		if (candidate == null || candidate.isEmpty()
				|| !BackpackUpgradeData.isCarrier(candidate)
				|| candidate == equipped) {
			return false;
		}
		if (pending.backpackId() != null) {
			return pending.backpackId().equals(backpackId(candidate))
					&& !pending.backpackId().equals(equippedId);
		}
		return ItemStack.matches(candidate, pending.backpackTemplate());
	}

	public static void markChanged(ServerPlayer player) {
		BackpackPlatform.markSuitChanged(player);
		player.getInventory().setChanged();
		player.inventoryMenu.broadcastChanges();
		if (player.containerMenu != player.inventoryMenu) {
			player.containerMenu.broadcastChanges();
		}
	}

	private static CompoundTag rawStored(ItemStack backpack) {
		if (backpack == null || backpack.isEmpty()) {
			return new CompoundTag();
		}
		CompoundTag data = StackNbt.copy(backpack);
		if (!data.contains(STORED_AMMO, Tag.TAG_COMPOUND)) {
			return new CompoundTag();
		}
		return data.getCompound(STORED_AMMO);
	}

	private static ItemStack decodedStored(ItemStack backpack,
			net.minecraft.core.RegistryAccess registries) {
		CompoundTag raw = rawStored(backpack);
		if (raw.getAllKeys().isEmpty()) {
			return ItemStack.EMPTY;
		}
		return ItemStack.of(raw);
	}

	private static boolean isBannerTotem(ItemStack stack) {
		return stack != null && !stack.isEmpty()
				&& stack.is(Items.TOTEM_OF_UNDYING);
	}

	private static UUID backpackId(ItemStack backpack) {
		if (backpack == null || backpack.isEmpty()) {
			return null;
		}
		CompoundTag data = StackNbt.copy(backpack);
		return data.hasUUID(BACKPACK_ID)
				? data.getUUID(BACKPACK_ID) : null;
	}

	private BackpackAmmoData() {
	}
}
