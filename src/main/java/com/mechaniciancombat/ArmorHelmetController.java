package com.mechaniciancombat;

import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.net.HelmetStatePayload;
import com.mechaniciancombat.net.HelmetTogglePayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import com.mechaniciancombat.net.ModNetwork;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative expansion state for the head piece included with the full suit. */
public final class ArmorHelmetController {
	private static final Map<UUID, HelmetSound> HELMET_SOUNDS =
			new HashMap<>();
	private static final Set<UUID> DIRTY_HELMETS =
			ConcurrentHashMap.newKeySet();
	private static final Map<UUID, HelmetWireState> LAST_SENT_STATES =
			new HashMap<>();
	private static final int[] FOLD_SOUND_TICKS = {0, 8, 9};
	private static final net.minecraft.resources.ResourceLocation[] FOLD_SOUNDS = {
			TkGun.SND_HELMET_STEAM_HISS,
			TkGun.SND_HELMET_MECH5,
			TkGun.SND_HELMET_MECH3
	};
	private static final int[] EXPAND_SOUND_TICKS = {2, 3, 7};
	private static final net.minecraft.resources.ResourceLocation[] EXPAND_SOUNDS = {
			TkGun.SND_HELMET_MECH5,
			TkGun.SND_HELMET_MECH2,
			TkGun.SND_HELMET_MECH3
	};

	private static final class HelmetSound {
		final long startedAt;
		final int durationTicks;
		final boolean expanded;
		int mask;

		private HelmetSound(long startedAt, int durationTicks,
				boolean expanded) {
			this.startedAt = startedAt;
			this.durationTicks = durationTicks;
			this.expanded = expanded;
		}
	}

	private record HelmetWireState(
			boolean expanded, long transitionStarted, int transitionDuration,
			String dimension) {
	}

	private ArmorHelmetController() {
	}

	public static void register() {
		PayloadTypeRegistry.playC2S().register(
				HelmetTogglePayload.ID, HelmetTogglePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(
				HelmetStatePayload.ID, HelmetStatePayload.CODEC);

		ModNetwork.registerGlobalReceiver(
				HelmetTogglePayload.ID,
				(payload, context) -> context.server().execute(
						() -> toggle(context.player())));

		ServerPlayConnectionEvents.JOIN.register(
				(handler, sender, server) ->
						onPlayerJoin(handler.getPlayer(), server));
		ServerPlayConnectionEvents.DISCONNECT.register(
				(handler, server) ->
						onPlayerDisconnect(handler.getPlayer().getUUID()));

		// A low-frequency reconciliation catches third-party chest mutations;
		// normal toggles are sent immediately through the dirty queue.
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			tickHelmetSounds(server);
			if (server.getTickCount() % 20 == 0) {
				for (ServerPlayer target :
						server.getPlayerList().getPlayers()) {
					if (!state(target).equals(
							LAST_SENT_STATES.get(target.getUUID()))) {
						DIRTY_HELMETS.add(target.getUUID());
					}
				}
			}
			if (DIRTY_HELMETS.isEmpty()) {
				return;
			}
			for (UUID uuid : Set.copyOf(DIRTY_HELMETS)) {
				ServerPlayer target =
						server.getPlayerList().getPlayer(uuid);
				if (target == null) {
					DIRTY_HELMETS.remove(uuid);
					LAST_SENT_STATES.remove(uuid);
					continue;
				}
				HelmetWireState state = state(target);
				if (state.equals(LAST_SENT_STATES.get(uuid))) {
					DIRTY_HELMETS.remove(uuid);
					continue;
				}
				broadcastTarget(target, state);
			}
		});
	}

	/**
	 * True while the player is wearing the full Mechanician armor set with the
	 * helmet visor closed (expanded). Used to pause underwater oxygen countdown.
	 */
	public static boolean isHelmetClosed(
			net.minecraft.world.entity.player.Player player) {
		if (player == null) {
			return false;
		}
		boolean wearing = player.level().isClientSide
				? MechanicianUndersuitItem.isWearingOuterSet(player)
				: MechanicianUndersuitItem.isWearingFullSet(player);
		if (!wearing) {
			return false;
		}
		ItemStack chest = ArmorUpgradeData.equippedChestplate(player);
		return ArmorUpgradeData.helmetExpanded(chest);
	}

	private static void toggle(ServerPlayer player) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			return;
		}
		ItemStack chest = ArmorUpgradeData.equippedChestplate(player);
		long now = player.level().getGameTime();
		long startedAt = ArmorUpgradeData.helmetTransitionStarted(chest);
		int duration = ArmorUpgradeData.helmetTransitionDuration(chest);
		if (startedAt > 0L && duration > 0 && now < startedAt + duration) {
			// Deliberately discard the press instead of queueing it. The next
			// accepted toggle must start only after the current tail frame.
			TkGun.LOGGER.info(
					"[mechaniciancombat] helmet toggle ignored while animation is active "
							+ "(remaining {} ticks)",
					startedAt + duration - now);
			return;
		}
		ArmorUpgradeData.beginHelmetTransition(
				chest, !ArmorUpgradeData.helmetExpanded(chest), now);
		boolean expanded = ArmorUpgradeData.helmetExpanded(chest);
		HELMET_SOUNDS.put(player.getUUID(), new HelmetSound(
				now, expanded ? ArmorUpgradeData.HELMET_EXPAND_TICKS
						: ArmorUpgradeData.HELMET_FOLD_TICKS,
				expanded));
		broadcastTarget(player);
	}

	/**
	 * Mirrors the helmet state of the chestplate selected for the dressing
	 * sequence, including a chestplate still waiting in the player inventory.
	 */
	public static void syncForDressingStation(
			ServerPlayer player) {
		ItemStack chest = stationChestplate(player);
		if (chest.isEmpty()) {
			return;
		}
		HelmetWireState state = state(chest, player);
		for (ServerPlayer viewer :
				player.serverLevel().players()) {
			send(viewer, player, state);
		}
	}

	/**
	 * Commits the closed pose authored by the dressing animation to the real
	 * equipped chestplate. The station animation owns the visual transition;
	 * this call only persists its completed final state.
	 */
	public static boolean finishClosedForDressingStation(
			ServerPlayer player) {
		ItemStack equipped = player.getItemBySlot(EquipmentSlot.CHEST);
		if (!ArmorUpgradeData.isChestplate(equipped)) {
			TkGun.LOGGER.warn(
					"[mechaniciancombat] Dressing finished without an equipped chestplate; "
							+ "helmet state cannot be committed player={}",
					player.getGameProfile().getName());
			return false;
		}
		boolean coveredBefore = ArmorUpgradeData.helmetExpanded(equipped);
		ItemStack closed = equipped.copy();
		ArmorUpgradeData.setHelmetClosed(closed);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.CHEST, closed);
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
		player.containerMenu.broadcastChanges();

		ItemStack committed = player.getItemBySlot(EquipmentSlot.CHEST);
		boolean coveredAfter = ArmorUpgradeData.helmetExpanded(committed);
		if (!coveredAfter) {
			TkGun.LOGGER.error(
					"[mechaniciancombat] Failed to commit closed helmet state "
							+ "to equipped chestplate player={} before={} after={}",
					player.getGameProfile().getName(),
					coveredBefore, coveredAfter);
			return false;
		}
		HELMET_SOUNDS.remove(player.getUUID());
		broadcastTarget(player);
		TkGun.LOGGER.info(
				"[mechaniciancombat] Dressing helmet committed closed "
						+ "player={} before={} after={}",
				player.getGameProfile().getName(),
				coveredBefore, coveredAfter);
		return true;
	}

	private static ItemStack stationChestplate(
			ServerPlayer player) {
		ItemStack equipped = ArmorUpgradeData.equippedChestplate(player);
		if (!equipped.isEmpty()) {
			return equipped;
		}
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (ArmorUpgradeData.isChestplate(stack)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	private static void tickHelmetSounds(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		Iterator<Map.Entry<UUID, HelmetSound>> iterator =
				HELMET_SOUNDS.entrySet().iterator();
		while (iterator.hasNext()) {
			Map.Entry<UUID, HelmetSound> entry = iterator.next();
			ServerPlayer player = server.getPlayerList()
					.getPlayer(entry.getKey());
			HelmetSound sound = entry.getValue();
			if (player == null) {
				iterator.remove();
				continue;
			}
			long elapsed = now - sound.startedAt;
			if (elapsed > sound.durationTicks + 2L) {
				iterator.remove();
				continue;
			}
			int[] ticks = sound.expanded
					? EXPAND_SOUND_TICKS : FOLD_SOUND_TICKS;
			net.minecraft.resources.ResourceLocation[] sounds = sound.expanded
					? EXPAND_SOUNDS : FOLD_SOUNDS;
			for (int index = 0; index < ticks.length; index++) {
				int bit = 1 << index;
				if (elapsed >= ticks[index]
						&& (sound.mask & bit) == 0) {
					sound.mask |= bit;
					playHelmetSound(player, sounds[index]);
				}
			}
		}
	}

	private static void playHelmetSound(ServerPlayer player,
			net.minecraft.resources.ResourceLocation soundId) {
		player.serverLevel().playSound(null,
				player.getX(), player.getY() + 1.6D, player.getZ(),
				SoundEvent.createVariableRangeEvent(soundId), SoundSource.PLAYERS,
				1.0F, 1.0F);
	}

	private static void onPlayerJoin(ServerPlayer viewer,
			MinecraftServer server) {
		for (ServerPlayer target :
				server.getPlayerList().getPlayers()) {
			if (viewer.serverLevel() != target.serverLevel()) {
				continue;
			}
			HelmetWireState state = state(target);
			send(viewer, target, state);
			LAST_SENT_STATES.put(target.getUUID(), state);
		}
		broadcastTarget(viewer);
	}

	private static void onPlayerDisconnect(UUID playerUuid) {
		DIRTY_HELMETS.remove(playerUuid);
		LAST_SENT_STATES.remove(playerUuid);
	}

	public static void clearServerState() {
		DIRTY_HELMETS.clear();
		LAST_SENT_STATES.clear();
		HELMET_SOUNDS.clear();
	}

	private static void broadcastTarget(ServerPlayer target) {
		broadcastTarget(target, state(target));
	}

	private static void broadcastTarget(ServerPlayer target,
			HelmetWireState state) {
		for (ServerPlayer viewer :
				target.serverLevel().players()) {
			send(viewer, target, state);
		}
		LAST_SENT_STATES.put(target.getUUID(), state);
		DIRTY_HELMETS.remove(target.getUUID());
	}

	private static HelmetWireState state(ServerPlayer player) {
		return state(ArmorUpgradeData.equippedChestplate(player), player);
	}

	private static HelmetWireState state(ItemStack chest,
			ServerPlayer player) {
		return new HelmetWireState(
				ArmorUpgradeData.helmetExpanded(chest),
				ArmorUpgradeData.helmetTransitionStarted(chest),
				ArmorUpgradeData.helmetTransitionDuration(chest),
				player.level().dimension().location().toString());
	}

	private static void send(ServerPlayer viewer,
			ServerPlayer target, HelmetWireState state) {
		ModNetwork.send(viewer, new HelmetStatePayload(
				target.getUUID(),
				state.expanded(),
				state.transitionStarted(),
				state.transitionDuration()));
	}
}
