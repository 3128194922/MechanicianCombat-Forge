package com.tk.gun.screen;

import com.tk.gun.TkGun;
import com.tk.gun.item.ArmorPartItem;
import com.tk.gun.item.ArmorUpgradeData;
import com.tk.gun.item.BackpackUpgradeData;
import com.tk.gun.item.CombatBackpackItem;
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
	ARMOR_ROOT("armor_root", "mechanician_undersuit",
			16, 16, null, true, Category.ARMOR),
	ARMOR_TOTEM("armor_totem", "undying_totem",
			48, 16, "armor_root", true, Category.ARMOR),
	ARMOR_SHOULDER("armor_shoulder", "pauldorn_left",
			80, 16, "armor_totem", true, Category.ARMOR),
	ARMOR_SOUL_CHAIN("armor_soul_chain", "soul_chain",
			48, 48, "armor_root", true, Category.ARMOR),
	ARMOR_SOUL_ANCHOR("armor_soul_anchor", "soul_anchor",
			80, 48, "armor_soul_chain", true, Category.ARMOR),
	BACKPACK_ROOT("backpack_root", "backpack_core",
			16, 80, null, true, Category.BACKPACK),
	BACKPACK_BANNER("backpack_banner", "war_banner",
			48, 80, "backpack_root", true, Category.BACKPACK),
	BACKPACK_PORTABLE("backpack_portable", "portable_launcher",
			80, 80, "backpack_root", false, Category.BACKPACK),
	BACKPACK_AUTO("backpack_auto", "auto_portable_launcher",
			112, 80, "backpack_root", false, Category.BACKPACK),
	BACKPACK_ANTENNA("backpack_antenna", "summon_antenna",
			144, 80, "backpack_root", false, Category.BACKPACK),
	BACKPACK_JUMP("backpack_jump", "jump_backpack_thruster",
			176, 80, "backpack_root", false, Category.BACKPACK),
	BACKPACK_GOLEM("backpack_golem", "golem_dispatch_capsule",
			112, 112, "backpack_antenna", false, Category.BACKPACK),
	BACKPACK_FORTRESS("backpack_fortress", "fortress_dispatch_capsule",
			144, 112, "backpack_antenna", false, Category.BACKPACK),
	BACKPACK_BOOT("backpack_boot", "boot_thruster",
			176, 112, "backpack_jump", false, Category.BACKPACK),
	BACKPACK_MISSILE("backpack_missile", "missile_box",
			208, 112, "backpack_jump", false, Category.BACKPACK);

	public enum Category {
		ARMOR,
		BACKPACK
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
	private final boolean bakedIcon;
	private final Category category;

	EquipmentTreeNode(String id, String itemPath, int cellX, int cellY,
			String parentId, boolean bakedIcon, Category category) {
		this.id = id;
		this.itemPath = itemPath;
		this.cellX = cellX;
		this.cellY = cellY;
		this.parentId = parentId;
		this.bakedIcon = bakedIcon;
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

	public boolean bakedIcon() {
		return bakedIcon;
	}

	public Category category() {
		return category;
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
		EquipmentTreeNode parent = parent();
		return parent == null || parent.isActive(player);
	}

	public boolean isActive(PlayerEntity player) {
		ItemStack chest = ArmorUpgradeData.equippedChestplate(player);
		ItemStack backpack = CombatBackpackItem.equippedStack(player);
		return switch (this) {
			case ARMOR_ROOT -> MechanicianUndersuitItem.isWearingFullSet(player);
			case ARMOR_TOTEM ->
					ArmorUpgradeData.hasPart(chest, ArmorPartItem.Kind.C1);
			case ARMOR_SHOULDER ->
					ArmorUpgradeData.hasPart(chest, ArmorPartItem.Kind.C2);
			case ARMOR_SOUL_CHAIN ->
					ArmorUpgradeData.hasPart(chest, ArmorPartItem.Kind.C3);
			case ARMOR_SOUL_ANCHOR ->
					ArmorUpgradeData.hasPart(
							player.getEquippedStack(EquipmentSlot.LEGS),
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
					ArmorUpgradeData.hasPart(
							player.getEquippedStack(EquipmentSlot.FEET),
							ArmorPartItem.Kind.F1);
			case BACKPACK_MISSILE ->
					BackpackUpgradeData.hasMissileBox(backpack);
		};
	}

	public static EquipmentTreeNode fromId(String id) {
		return BY_ID.get(id);
	}
}
