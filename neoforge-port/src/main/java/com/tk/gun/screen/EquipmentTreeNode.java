package com.tk.gun.screen;

import com.tk.gun.TkGun;
import com.tk.gun.item.ArmorPartItem;
import com.tk.gun.item.ArmorUpgradeData;
import com.tk.gun.item.BackpackUpgradeData;
import com.tk.gun.item.BackpackPlatform;
import com.tk.gun.item.MechanicianArmorItem;
import com.tk.gun.item.MechanicianArmorPiece;
import com.tk.gun.item.MechanicianUndersuitItem;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Shared client/server definition and state query for the unified armor-backpack tree. */
public enum EquipmentTreeNode {
	WARDEN_CORE("warden_core", "backpack_core",
			16, 16, null, Category.WARDEN),
	WARDEN_TOTEM("warden_totem", "undying_totem",
			48, 16, "warden_core", Category.WARDEN),
	WARDEN_SHOULDER("warden_shoulder", "pauldorn_left",
			80, 16, "warden_totem", Category.WARDEN),
	WARDEN_BANNER("warden_banner", "war_banner",
			48, 48, "warden_totem", Category.WARDEN),
	WARDEN_RESERVED("warden_reserved", "mechanician_scrap",
			112, 16, "warden_shoulder", Category.WARDEN),
	ARMOR_ROOT("armor_root", "mechanician_undersuit",
			4, 31, null, Category.ARMOR),
	ARMOR_TOTEM("armor_totem", "undying_totem",
			22, 12, "armor_root", Category.ARMOR),
	ARMOR_SHOULDER("armor_shoulder", "pauldorn_left",
			40, 12, "armor_totem", Category.ARMOR),
	ARMOR_SOUL_CHAIN("armor_soul_chain", "soul_chain",
			22, 31, "armor_root", Category.ARMOR),
	ARMOR_SOUL_ANCHOR("armor_soul_anchor", "soul_anchor",
			40, 31, "armor_soul_chain", Category.ARMOR),
	BACKPACK_ROOT("backpack_root", "backpack_core",
			4, 31, null, Category.BACKPACK),
	BACKPACK_BANNER("backpack_banner", "war_banner",
			22, 12, "backpack_root", Category.BACKPACK),
	BACKPACK_PORTABLE("backpack_portable", "portable_launcher",
			40, 12, "backpack_root", Category.BACKPACK),
	BACKPACK_AUTO("backpack_auto", "auto_portable_launcher",
			58, 12, "backpack_root", Category.BACKPACK),
	BACKPACK_ANTENNA("backpack_antenna", "summon_antenna",
			22, 31, "backpack_root", Category.BACKPACK),
	BACKPACK_GOLEM("backpack_golem", "golem_dispatch_capsule",
			40, 31, "backpack_antenna", Category.BACKPACK),
	BACKPACK_FORTRESS("backpack_fortress", "fortress_dispatch_capsule",
			58, 31, "backpack_antenna", Category.BACKPACK),
	BACKPACK_JUMP("backpack_jump", "jump_backpack_thruster",
			22, 50, "backpack_root", Category.BACKPACK),
	BACKPACK_BOOT("backpack_boot", "boot_thruster",
			40, 50, "backpack_jump", Category.BACKPACK),
	BACKPACK_MISSILE("backpack_missile", "missile_box",
			58, 50, "backpack_jump", Category.BACKPACK);

	public enum Category {
		ARMOR,
		BACKPACK,
		WARDEN,
		RESERVED
	}

	public enum SkillRole {
		CORE,
		PREREQUISITE,
		PASSIVE,
		ACTIVE,
		RESERVED,
		MODULE
	}

	public enum InstallationState {
		ACTIVE,
		READY,
		MISSING_PARENT,
		MISSING_RECEIVER,
		MISSING_ITEM
	}

	public record ArmorDisplay(
			ItemStack undersuit,
			ItemStack chest,
			ItemStack legs,
			ItemStack feet,
			ItemStack backpack) {
		public static ArmorDisplay from(PlayerEntity player) {
			return new ArmorDisplay(
					player.getEquippedStack(EquipmentSlot.HEAD),
					ArmorUpgradeData.equippedChestplate(player),
					player.getEquippedStack(EquipmentSlot.LEGS),
					player.getEquippedStack(EquipmentSlot.FEET),
					BackpackPlatform.stack(player));
		}

		public boolean isFullSet() {
			return undersuit.getItem() instanceof MechanicianUndersuitItem
					&& chest.getItem() instanceof MechanicianArmorItem chestArmor
					&& chestArmor.piece() == MechanicianArmorPiece.CHESTPLATE
					&& legs.getItem() instanceof MechanicianArmorItem legsArmor
					&& legsArmor.piece() == MechanicianArmorPiece.LEGGINGS
					&& feet.getItem() instanceof MechanicianArmorItem feetArmor
					&& feetArmor.piece() == MechanicianArmorPiece.BOOTS;
		}
	}

	private static final Map<String, EquipmentTreeNode> BY_ID = new HashMap<>();

	static {
		for (EquipmentTreeNode node : values()) {
			BY_ID.put(node.id, node);
		}
	}

	private final String id;
	private final String itemPath;
	private final int cellX;
	private final int cellY;
	private final String parentId;
	private final Category category;

	EquipmentTreeNode(String id, String itemPath, int cellX, int cellY,
			String parentId, Category category) {
		this.id = id;
		this.itemPath = itemPath;
		this.cellX = cellX;
		this.cellY = cellY;
		this.parentId = parentId;
		this.category = category;
	}

	public String id() {
		return id;
	}

	public String itemPath() {
		return itemPath;
	}

	public int cellX() {
		return cellX;
	}

	public int cellY() {
		return cellY;
	}

	public Category category() {
		return category;
	}

	public SkillRole skillRole() {
		return switch (this) {
			case WARDEN_CORE -> SkillRole.CORE;
			case WARDEN_TOTEM -> SkillRole.PREREQUISITE;
			case WARDEN_SHOULDER -> SkillRole.PASSIVE;
			case WARDEN_BANNER -> SkillRole.ACTIVE;
			case WARDEN_RESERVED -> SkillRole.RESERVED;
			default -> SkillRole.MODULE;
		};
	}

	public EquipmentTreeNode parent() {
		return parentId == null ? null : BY_ID.get(parentId);
	}

	public ItemStack iconStack() {
		return new ItemStack(Registries.ITEM.get(TkGun.id(itemPath)));
	}

	public String translationKey() {
		return "equipment_tree.mechaniciancombat."
				+ id.toLowerCase(Locale.ROOT);
	}

	public boolean parentActive(PlayerEntity player) {
		return parentActive(player, ArmorDisplay.from(player));
	}

	public boolean parentActive(PlayerEntity player,
			ArmorDisplay armorDisplay) {
		EquipmentTreeNode parent = parent();
		return parent == null || parent.isActive(player, armorDisplay);
	}

	public boolean isInstallable(PlayerEntity player) {
		return installationState(player) == InstallationState.READY;
	}

	public InstallationState installationState(PlayerEntity player) {
		return installationState(player, ArmorDisplay.from(player));
	}

	public InstallationState installationState(PlayerEntity player,
			ArmorDisplay armorDisplay) {
		if (isActive(player, armorDisplay)) {
			return InstallationState.ACTIVE;
		}
		if (!parentActive(player, armorDisplay)) {
			return InstallationState.MISSING_PARENT;
		}
		if (!hasReceiver(player, armorDisplay)) {
			return InstallationState.MISSING_RECEIVER;
		}
		return inventoryCount(player) > 0
				? InstallationState.READY
				: InstallationState.MISSING_ITEM;
	}

	public int inventoryCount(PlayerEntity player) {
		ItemStack required = iconStack();
		int count = 0;
		for (int slot = 0; slot < player.getInventory().size(); slot++) {
			ItemStack stack = player.getInventory().getStack(slot);
			if (!stack.isEmpty()
					&& ItemStack.areItemsEqual(stack, required)) {
				count += stack.getCount();
			}
		}
		return count;
	}

	public String receiverRequirementKey() {
		return switch (this) {
			case WARDEN_CORE ->
					"message.mechaniciancombat.equipment_tree.warden_core_missing";
			case WARDEN_TOTEM, WARDEN_SHOULDER ->
					"message.mechaniciancombat.equipment_tree.armor_missing";
			case WARDEN_BANNER ->
					"message.mechaniciancombat.equipment_tree.backpack_missing";
			case WARDEN_RESERVED ->
					"equipment_tree.mechaniciancombat.reserved";
			case ARMOR_ROOT, ARMOR_TOTEM, ARMOR_SHOULDER, ARMOR_SOUL_CHAIN ->
					"message.mechaniciancombat.equipment_tree.armor_missing";
			case ARMOR_SOUL_ANCHOR ->
					"message.mechaniciancombat.equipment_tree.legs_missing";
			case BACKPACK_ROOT ->
					"message.mechaniciancombat.equipment_tree.backpack_missing";
			case BACKPACK_BOOT ->
					"message.mechaniciancombat.equipment_tree.boots_missing";
			default ->
					"equipment_tree.mechaniciancombat.missing_receiver";
		};
	}

	private boolean hasReceiver(PlayerEntity player,
			ArmorDisplay armorDisplay) {
		return switch (this) {
			case WARDEN_CORE ->
					armorDisplay.isFullSet()
							&& BackpackUpgradeData.isCarrier(
									armorDisplay.backpack());
			case WARDEN_TOTEM, WARDEN_SHOULDER ->
					armorDisplay.isFullSet();
			case WARDEN_BANNER ->
					BackpackUpgradeData.isCarrier(
							armorDisplay.backpack());
			case WARDEN_RESERVED -> false;
			case ARMOR_ROOT ->
					armorDisplay.isFullSet();
			case ARMOR_TOTEM, ARMOR_SHOULDER, ARMOR_SOUL_CHAIN ->
					armorDisplay.isFullSet();
			case ARMOR_SOUL_ANCHOR ->
					armorDisplay.isFullSet();
			case BACKPACK_ROOT ->
					BackpackUpgradeData.isCarrier(
							BackpackPlatform.stack(player));
			case BACKPACK_BOOT ->
					armorDisplay.isFullSet();
			default -> true;
		};
	}

	public boolean isActive(PlayerEntity player) {
		return isActive(player, ArmorDisplay.from(player));
	}

	public boolean isActive(PlayerEntity player,
			ArmorDisplay armorDisplay) {
		ItemStack backpack = armorDisplay.backpack();
		return switch (this) {
			case WARDEN_CORE ->
					armorDisplay.isFullSet()
							&& BackpackUpgradeData.hasCore(backpack);
			case WARDEN_TOTEM ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.C1);
			case WARDEN_SHOULDER ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.C2);
			case WARDEN_BANNER ->
					BackpackUpgradeData.launcherType(
							backpack)
							== BackpackUpgradeData.LauncherType.BATTLE_BANNER;
			case WARDEN_RESERVED -> false;
			case ARMOR_ROOT -> armorDisplay.isFullSet();
			case ARMOR_TOTEM ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.C1);
			case ARMOR_SHOULDER ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.C2);
			case ARMOR_SOUL_CHAIN ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.C3);
			case ARMOR_SOUL_ANCHOR ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.T1);
			case BACKPACK_ROOT -> BackpackUpgradeData.hasCore(backpack);
			case BACKPACK_BANNER ->
					BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.BATTLE_BANNER;
			case BACKPACK_PORTABLE ->
					BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.PORTABLE;
			case BACKPACK_AUTO ->
					BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.AUTO;
			case BACKPACK_ANTENNA ->
					BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
			case BACKPACK_JUMP ->
					BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.JUMP_THRUSTER;
			case BACKPACK_GOLEM ->
					BackpackUpgradeData.hasGolemCapsule(backpack);
			case BACKPACK_FORTRESS ->
					BackpackUpgradeData.hasFortressCapsule(backpack);
			case BACKPACK_BOOT ->
					armorDisplay.isFullSet()
							&& ArmorUpgradeData.hasSuitPart(
									armorDisplay.undersuit(),
									ArmorPartItem.Kind.F1);
			case BACKPACK_MISSILE ->
					BackpackUpgradeData.hasMissileBox(backpack);
		};
	}

	public static EquipmentTreeNode fromId(String id) {
		return BY_ID.get(id);
	}
}
