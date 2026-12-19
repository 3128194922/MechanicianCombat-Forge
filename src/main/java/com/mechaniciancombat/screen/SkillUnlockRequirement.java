package com.mechaniciancombat.screen;

import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Pluggable unlock and clear policy for skill-tree nodes.
 *
 * <p>Warden nodes currently default to {@link #CREATIVE_ONLY} so creative
 * testing can freely unlock or clear skills while survival progression costs
 * (materials, XP, advancements, or skill points) remain pending. Future
 * survival requirements can be registered per node via
 * {@link #registerOverride(EquipmentTreeNode, SkillUnlockRequirement)} without
 * changing handler or screen flow.</p>
 */
public interface SkillUnlockRequirement {
	record CheckResult(boolean allowed, Component reason) {
		public static CheckResult ok() {
			return new CheckResult(true, Component.empty());
		}

		public static CheckResult denied(Component reason) {
			return new CheckResult(false, reason == null ? Component.empty() : reason);
		}
	}

	/** Checks whether the player may unlock the node once parent and carrier are met. */
	CheckResult canUnlock(Player player, EquipmentTreeNode node,
			EquipmentTreeNode.ArmorDisplay display);

	/** Checks whether the player may clear an already-active node. */
	CheckResult canClear(Player player, EquipmentTreeNode node,
			EquipmentTreeNode.ArmorDisplay display);

	/** Consumes any unlock cost on the server; returns false if payment failed. */
	default boolean consumeCost(ServerPlayer player,
			EquipmentTreeNode node) {
		return true;
	}

	/** Refunds any refundable cost when a node is cleared on the server. */
	default void refundCost(ServerPlayer player,
			EquipmentTreeNode node) {
	}

	/** True when this policy consumes and counts a matching inventory item. */
	default boolean usesInventoryItem() {
		return false;
	}

	/** Extra tooltip lines explaining current unlock/clear conditions. */
	default List<Component> tooltipLines(Player player,
			EquipmentTreeNode node, EquipmentTreeNode.ArmorDisplay display) {
		return List.of();
	}

	/**
	 * Temporary creative-only policy for reworked Warden skill nodes until
	 * survival upgrade conditions are defined.
	 */
	SkillUnlockRequirement CREATIVE_ONLY = new SkillUnlockRequirement() {
		@Override
		public CheckResult canUnlock(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			if (player != null && player.getAbilities().instabuild) {
				return CheckResult.ok();
			}
			return CheckResult.denied(Component.translatable(
					"equipment_tree.mechaniciancombat.creative_only")
					.withStyle(ChatFormatting.GOLD));
		}

		@Override
		public CheckResult canClear(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			if (player != null && player.getAbilities().instabuild) {
				return CheckResult.ok();
			}
			return CheckResult.denied(Component.translatable(
					"message.mechaniciancombat.equipment_tree.creative_only"));
		}

		@Override
		public List<Component> tooltipLines(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			if (player != null && player.getAbilities().instabuild) {
				return List.of(Component.translatable(
						"equipment_tree.mechaniciancombat.creative_toggle_hint")
						.withStyle(ChatFormatting.DARK_GRAY));
			}
			return List.of(Component.translatable(
					"equipment_tree.mechaniciancombat.survival_todo_hint")
					.withStyle(ChatFormatting.DARK_GRAY));
		}
	};

	/** Legacy item-backed module policy kept for non-Warden profession trees. */
	SkillUnlockRequirement ITEM_MODULE = new SkillUnlockRequirement() {
		@Override
		public CheckResult canUnlock(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			if (player != null && node.inventoryCount(player) > 0) {
				return CheckResult.ok();
			}
			return CheckResult.denied(Component.translatable(
					"equipment_tree.mechaniciancombat.missing_item",
					node.displayName()).withStyle(ChatFormatting.GOLD));
		}

		@Override
		public CheckResult canClear(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			return CheckResult.ok();
		}

		@Override
		public boolean usesInventoryItem() {
			return true;
		}

		@Override
		public List<Component> tooltipLines(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			return List.of(Component.translatable(
					"equipment_tree.mechaniciancombat.drag_hint")
					.withStyle(ChatFormatting.DARK_GRAY));
		}
	};

	/** Locked placeholder policy for reserved or core nodes. */
	SkillUnlockRequirement NONE = new SkillUnlockRequirement() {
		@Override
		public CheckResult canUnlock(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			return CheckResult.denied(Component.translatable(
					node.receiverRequirementKey()).withStyle(ChatFormatting.RED));
		}

		@Override
		public CheckResult canClear(Player player,
				EquipmentTreeNode node,
				EquipmentTreeNode.ArmorDisplay display) {
			return CheckResult.denied(Component.translatable(
					"message.mechaniciancombat.equipment_tree.reserved"));
		}
	};

	Map<EquipmentTreeNode, SkillUnlockRequirement> OVERRIDES =
			new EnumMap<>(EquipmentTreeNode.class);

	static void registerOverride(EquipmentTreeNode node,
			SkillUnlockRequirement requirement) {
		if (node != null && requirement != null) {
			OVERRIDES.put(node, requirement);
		}
	}

	static SkillUnlockRequirement forNode(EquipmentTreeNode node) {
		if (node == null || node.isCoreNode() || node.isReservedNode()) {
			return NONE;
		}
		SkillUnlockRequirement override = OVERRIDES.get(node);
		if (override != null) {
			return override;
		}
		return node.usesSkillUnlockPolicy() ? CREATIVE_ONLY : ITEM_MODULE;
	}
}
