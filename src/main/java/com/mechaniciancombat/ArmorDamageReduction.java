package com.mechaniciancombat;

import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Protection-like sequential damage reduction for the complete suit.
 * Each accepted hit adds one 8% step, capped at 64%.
 */
public final class ArmorDamageReduction {
	public static final int MAX_STACKS = 8;
	public static final float REDUCTION_PER_STACK = 0.08F;
	public static final int KEEP_TICKS = 100;
	public static final int DECAY_INTERVAL_TICKS = 20;

	private record State(int stacks, long nextDecayAt) {
	}

	private static final Map<UUID, State> STATES =
			new ConcurrentHashMap<>();

	private ArmorDamageReduction() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register(
				ArmorDamageReduction::afterDamage);
		ServerLivingEntityEvents.AFTER_DEATH.register(
				ArmorDamageReduction::afterDeath);
		ServerTickEvents.END_SERVER_TICK.register(
				ArmorDamageReduction::serverTick);
	}

	public static float applyIncoming(ServerPlayer player,
			DamageSource source, float damage) {
		if (damage <= 0.0F || !eligible(player)
				|| source.is(DamageTypeTags.BYPASSES_EFFECTS)
				|| source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
			return damage;
		}
		State state = STATES.get(player.getUUID());
		int stacks = state == null ? 0 : state.stacks();
		return damage * (1.0F - stacks * REDUCTION_PER_STACK);
	}

	public static int stacks(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state == null ? 0 : state.stacks();
	}

	private static void afterDamage(LivingEntity entity, DamageSource source,
			float baseDamageTaken, float damageTaken, boolean blocked) {
		if (!(entity instanceof ServerPlayer player)
				|| damageTaken <= 0.0F || !eligible(player)
				|| source.is(DamageTypeTags.BYPASSES_EFFECTS)
				|| source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
			return;
		}
		long now = player.level().getGameTime();
		int stacks = Math.min(MAX_STACKS, stacks(player) + 1);
		STATES.put(player.getUUID(),
				new State(stacks, now + KEEP_TICKS));
	}

	private static void afterDeath(LivingEntity entity,
			DamageSource source) {
		if (entity instanceof ServerPlayer player) {
			STATES.remove(player.getUUID());
		}
	}

	private static void serverTick(
			net.minecraft.server.MinecraftServer server) {
		Set<UUID> online = new HashSet<>();
		for (ServerPlayer player : server.getPlayerList()
				.getPlayers()) {
			online.add(player.getUUID());
			stripArmorEnchantments(player);
			State state = STATES.get(player.getUUID());
			if (state == null) {
				continue;
			}
			if (!eligible(player)) {
				STATES.remove(player.getUUID());
				continue;
			}
			long worldNow = player.level().getGameTime();
			if (worldNow < state.nextDecayAt()) {
				continue;
			}
			int next = state.stacks() - 1;
			if (next <= 0) {
				STATES.remove(player.getUUID());
			} else {
				STATES.put(player.getUUID(), new State(
						next, worldNow + DECAY_INTERVAL_TICKS));
			}
		}
		STATES.keySet().removeIf(uuid -> !online.contains(uuid));
	}

	private static void stripArmorEnchantments(ServerPlayer player) {
		MechanicianUndersuitItem.stripEnchantments(
				player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD));
		MechanicianArmorItem.stripEnchantments(
				player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
		MechanicianArmorItem.stripEnchantments(
				player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS));
		MechanicianArmorItem.stripEnchantments(
				player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET));
	}

	private static boolean eligible(ServerPlayer player) {
		return MechanicianUndersuitItem.isWearingFullSet(player);
	}
}
