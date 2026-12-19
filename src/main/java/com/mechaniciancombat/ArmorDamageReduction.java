package com.mechaniciancombat;

import com.mechaniciancombat.item.MechanicianArmorItem;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 全套机械师战甲的连续 8% 受击减伤；5 秒未受击后每秒衰减一层。 */
public final class ArmorDamageReduction {
	public static final int MAX_STACKS = 8;
	public static final float REDUCTION_PER_STACK = 0.08F;
	public static final int KEEP_TICKS = 100;
	public static final int DECAY_INTERVAL_TICKS = 20;

	private record State(int stacks, long nextDecayAt) {
	}

	private static final Map<UUID, State> STATES = new HashMap<>();

	private ArmorDamageReduction() {
	}

	public static int stacks(ServerPlayer player) {
		State state = STATES.get(player.getUUID());
		return state == null ? 0 : state.stacks();
	}

	public static float applyIncoming(ServerPlayer player, DamageSource source,
									  float damage) {
		if (damage <= 0.0F || !eligible(player)
				|| source.is(DamageTypeTags.BYPASSES_EFFECTS)
				|| source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
			return damage;
		}
		return damage * (1.0F - stacks(player) * REDUCTION_PER_STACK);
	}

	@SubscribeEvent
	public static void onLivingDamage(LivingDamageEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer player)
				|| event.getAmount() <= 0.0F || !eligible(player)
				|| event.getSource().is(DamageTypeTags.BYPASSES_EFFECTS)
				|| event.getSource().is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) {
			return;
		}
		event.setAmount(applyIncoming(player, event.getSource(), event.getAmount()));
		long now = player.level().getGameTime();
		int stacks = Math.min(MAX_STACKS, stacks(player) + 1);
		STATES.put(player.getUUID(), new State(stacks, now + KEEP_TICKS));
	}

	@SubscribeEvent
	public static void onDeath(LivingDeathEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			STATES.remove(player.getUUID());
		}
	}

	@SubscribeEvent
	public static void onServerTick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		MinecraftServer server = event.getServer();
		Set<UUID> online = new HashSet<>();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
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
			long now = player.level().getGameTime();
			if (now < state.nextDecayAt()) {
				continue;
			}
			int next = state.stacks() - 1;
			if (next <= 0) {
				STATES.remove(player.getUUID());
			} else {
				STATES.put(player.getUUID(), new State(next,
						now + DECAY_INTERVAL_TICKS));
			}
		}
		STATES.keySet().removeIf(uuid -> !online.contains(uuid));
	}

	private static void stripArmorEnchantments(ServerPlayer player) {
		MechanicianUndersuitItem.stripEnchantments(
				player.getItemBySlot(EquipmentSlot.HEAD));
		MechanicianArmorItem.stripEnchantments(
				player.getItemBySlot(EquipmentSlot.CHEST));
		MechanicianArmorItem.stripEnchantments(
				player.getItemBySlot(EquipmentSlot.LEGS));
		MechanicianArmorItem.stripEnchantments(
				player.getItemBySlot(EquipmentSlot.FEET));
	}

	private static boolean eligible(ServerPlayer player) {
		return MechanicianUndersuitItem.isWearingFullSet(player);
	}
}
