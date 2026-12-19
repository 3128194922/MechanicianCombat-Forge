package com.mechaniciancombat.gametest;

import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.registry.ModRegistries;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** Shared FakePlayer setup helpers for Forge GameTests. */
final class GameTestFixtures {
	static FakePlayer player(GameTestHelper helper, String name) {
		return FakePlayerFactory.get(helper.getLevel(),
				new GameProfile(UUID.randomUUID(), name));
	}

	static String itemId(Item item) {
		return BuiltInRegistries.ITEM.getKey(item).toString();
	}

	static void withArmorTransaction(ServerPlayer player, Runnable action) {
		ArmorEquipmentTransaction.begin(player);
		try {
			action.run();
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	static void equip(ServerPlayer player, EquipmentSlot slot, ItemStack stack) {
		withArmorTransaction(player, () -> player.setItemSlot(slot, stack));
	}

	static void equipFullSuit(ServerPlayer player, Item undersuit) {
		equipFullSuit(player, new ItemStack(undersuit));
	}

	static void equipFullSuit(ServerPlayer player, ItemStack undersuit) {
		withArmorTransaction(player, () -> {
			player.setItemSlot(EquipmentSlot.HEAD, undersuit);
			player.setItemSlot(EquipmentSlot.CHEST,
					new ItemStack(ModRegistries.MECHANICIAN_CHESTPLATE.get()));
			player.setItemSlot(EquipmentSlot.LEGS,
					new ItemStack(ModRegistries.MECHANICIAN_LEGGINGS.get()));
			player.setItemSlot(EquipmentSlot.FEET,
					new ItemStack(ModRegistries.MECHANICIAN_BOOTS.get()));
		});
	}

	static void holdHeavyGun(ServerPlayer player, ItemStack gun) {
		player.setItemInHand(InteractionHand.OFF_HAND, gun);
		TkGunServer.activateOffhandHeavyGun(player);
	}

	static void completeHipAimRaise(ServerPlayer player) {
		player.startUsingItem(InteractionHand.OFF_HAND);
		TkGunServer.PState state = TkGunServer.state(player);
		state.hipAimUsingLast = true;
		state.hipAimReadyAt = 0L;
	}

	private GameTestFixtures() {
	}
}
