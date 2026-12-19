package com.mechaniciancombat.item;

import com.mechaniciancombat.ArmorEquipmentTransaction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Central suit module state plus chestplate cooldown state. */
public final class ArmorUpgradeData {
	public static final int BASE_SHIELD_CHARGES = 3;
	public static final int MAX_SHIELD_CHARGES = 6;
	public static final int STRIDER_MISSILE_BASE_CAP = 4;
	public static final int STRIDER_MISSILE_MID_CAP = 6;
	public static final int STRIDER_MISSILE_MAX_CAP = 9;
	public static final int STRIDER_MISSILE_BASE_RECHARGE_TICKS = 30;
	public static final int STRIDER_MISSILE_MID_RECHARGE_TICKS = 16;
	public static final int STRIDER_MISSILE_FAST_RECHARGE_TICKS = 10;
	public static final int GUNNER_BASE_CHARGES = 10;
	public static final int GUNNER_ROTARY_CHARGES = 15;
	public static final int GUNNER_MAX_CHARGES = 32;
	public static final int GUNNER_BASE_FIRE_INTERVAL_TICKS = 30;
	public static final int GUNNER_FAST_FIRE_INTERVAL_TICKS = 16;
	public static final int GUNNER_BASE_COOLDOWN_TICKS = 120;
	public static final int GUNNER_FAST_COOLDOWN_TICKS = 60;
	public static final int GUNNER_BASE_IDLE_RECHARGE_TICKS = 20;
	public static final int GUNNER_FAST_IDLE_RECHARGE_TICKS = 10;
	public static final double GUNNER_BASE_RADAR_RANGE = 24.0D;
	public static final double GUNNER_BOOST_RADAR_RANGE = 32.0D;
	public static final double GUNNER_ATTACK_MARK_RANGE = 48.0D;
	public static final int GUNNER_ATTACK_MARK_TICKS = 100;
	public static final String HERALD_SUMMON_GOLEM = "golem";
	public static final String HERALD_SUMMON_FORTRESS = "fortress";
	public static final double HERALD_BASE_POSITION_RANGE = 20.0D;
	public static final double HERALD_ENTITY_LOCK_RANGE = 32.0D;
	public static final int HERALD_ANTENNA_BRIEF_COOLDOWN_TICKS = 30;
	/** Both authored helmet clips are 0.75 seconds at 20 ticks per second. */
	public static final int HELMET_EXPAND_TICKS = 15;
	public static final int HELMET_FOLD_TICKS = 15;

	public enum WardenSkill {
		TOTEM,
		SHOULDER,
		CHARGED_SHIELD,
		BANNER,
		IMMORTAL_LEGION,
		CHARGED_BANNER
	}

	public enum StriderSkill {
		LEG_BUFFER,
		JUMP_THRUST,
		HIGH_ENERGY_ENGINE,
		LOCK_STRIKE,
		BARRAGE_COVERAGE,
		FIRE_CONTROL_BARRAGE
	}

	public enum BinderSkill {
		SOUL_CHAIN,
		PAIN_LINK,
		SOUL_BIND,
		SOUL_ANCHOR,
		SOUL_HOOK,
		SOUL_VORTEX
	}

	public enum GunnerSkill {
		RADAR_PROBE,
		SIGNAL_BOOST,
		COMPUTE_OPTIMIZATION,
		LAUNCHER,
		ROTARY_MAGAZINE,
		EFFICIENT_RELOAD
	}

	public enum HeraldSkill {
		SUMMON_ANTENNA,
		ENTITY_LOCK,
		DISPATCH_GOLEM,
		DISPATCH_FORTRESS
	}

	private static final String SHIELD_COOLDOWN_UNTIL = "mechaniciancombat_shield_cooldown_until";
	private static final String TOTEM_COOLDOWN_UNTIL = "mechaniciancombat_totem_cooldown_until";
	private static final String SHIELD_CHARGES = "mechaniciancombat_shield_charges";
	private static final String SHIELD_RECHARGE_KILLS = "mechaniciancombat_shield_recharge_kills";
	private static final String SHIELD_RECHARGE_AT = "mechaniciancombat_shield_recharge_at";
	private static final String SHIELD_RECHARGE_WINDOW_UNTIL =
			"mechaniciancombat_shield_recharge_window_until";
	private static final String HELMET_EXPANDED = "mechaniciancombat_helmet_expanded";
	private static final String HELMET_TRANSITION_STARTED =
			"mechaniciancombat_helmet_transition_started";
	private static final String HELMET_TRANSITION_DURATION =
			"mechaniciancombat_helmet_transition_duration";
	private static final String PART_STACKS = "mechaniciancombat_armor_part_stacks";
	private static final String SUIT_PART_STACKS =
			"mechaniciancombat_suit_part_stacks";
	private static final String WARDEN_SKILLS =
			"mechaniciancombat_warden_skills";
	private static final String STRIDER_SKILLS =
			"mechaniciancombat_strider_skills";
	private static final String BINDER_SKILLS =
			"mechaniciancombat_binder_skills";
	private static final String GUNNER_SKILLS =
			"mechaniciancombat_gunner_skills";
	private static final String HERALD_SKILLS =
			"mechaniciancombat_herald_skills";
	private static final String HERALD_SELECTED_SUMMON =
			"mechaniciancombat_herald_selected_summon";
	private static final String STATION_LOCKED =
			"mechaniciancombat_station_locked";

	private ArmorUpgradeData() {
	}

	public static ItemStack equippedChestplate(Player player) {
		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		return isChestplate(chest) ? chest : ItemStack.EMPTY;
	}

	public static ItemStack suitController(Player player) {
		ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
		return head.getItem() instanceof MechanicianUndersuitItem
				? head : ItemStack.EMPTY;
	}

	private static boolean isSuitController(ItemStack stack) {
		return stack != null && !stack.isEmpty()
				&& stack.getItem() instanceof MechanicianUndersuitItem;
	}

	public static boolean hasSuitPart(Player player,
			ArmorPartItem.Kind kind) {
		ItemStack controller = suitController(player);
		return MechanicianUndersuitItem.isWearingFullSet(player)
				&& hasSuitPart(controller, kind);
	}

	public static boolean hasSuitPart(ItemStack controller,
			ArmorPartItem.Kind kind) {
		if (!SuitProfessionRegistry.supportsArmorPart(controller, kind)) {
			return false;
		}
		if (kind == ArmorPartItem.Kind.C1
				&& hasWardenSkill(controller, WardenSkill.TOTEM)) {
			return true;
		}
		if (kind == ArmorPartItem.Kind.C2
				&& hasWardenSkill(controller, WardenSkill.SHOULDER)) {
			return true;
		}
		if (kind == ArmorPartItem.Kind.F1
				&& hasStriderSkill(controller, StriderSkill.LEG_BUFFER)) {
			return true;
		}
		if (kind == ArmorPartItem.Kind.C3
				&& hasBinderSkill(controller, BinderSkill.SOUL_CHAIN)) {
			return true;
		}
		if (kind == ArmorPartItem.Kind.T1
				&& hasBinderSkill(controller, BinderSkill.SOUL_ANCHOR)) {
			return true;
		}
		return !suitPartId(controller, kind).isEmpty();
	}

	public static boolean hasWardenSkill(Player player,
			WardenSkill skill) {
		return player != null
				&& MechanicianUndersuitItem.isWearingFullSet(player)
				&& hasWardenSkill(suitController(player), skill);
	}

	public static boolean hasWardenSkill(ItemStack controller,
			WardenSkill skill) {
		if (skill == null || !SuitProfessionRegistry.isWarden(controller)) {
			return false;
		}
		CompoundTag data = customData(controller);
		if (data.contains(WARDEN_SKILLS, Tag.TAG_COMPOUND)) {
			return data.getCompound(WARDEN_SKILLS).getBoolean(skill.name());
		}
		return hasLegacyWardenSkill(controller, skill);
	}

	private static boolean hasLegacyWardenSkill(ItemStack controller,
			WardenSkill skill) {
		return switch (skill) {
			case TOTEM -> !suitPartId(controller, ArmorPartItem.Kind.C1)
					.isEmpty();
			case SHOULDER -> !suitPartId(controller, ArmorPartItem.Kind.C2)
					.isEmpty();
			case BANNER -> BackpackUpgradeData.launcherType(controller)
					== BackpackUpgradeData.LauncherType.BATTLE_BANNER;
			default -> false;
		};
	}

	public static void setWardenSkill(Player player, WardenSkill skill,
			boolean unlocked) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty() || skill == null) {
			return;
		}
		setWardenSkill(controller, skill, unlocked);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setWardenSkill(ItemStack controller, WardenSkill skill,
			boolean unlocked) {
		if (!isSuitController(controller) || skill == null) {
			return;
		}
		boolean hadLegacyTotem = hasLegacyWardenSkill(controller, WardenSkill.TOTEM);
		boolean hadLegacyShoulder = hasLegacyWardenSkill(controller, WardenSkill.SHOULDER);
		boolean hadLegacyBanner = hasLegacyWardenSkill(controller, WardenSkill.BANNER);
		StackNbt.update(controller, nbt -> {
			boolean hadTable = nbt.contains(WARDEN_SKILLS, Tag.TAG_COMPOUND);
			CompoundTag skills = hadTable
					? nbt.getCompound(WARDEN_SKILLS)
					: new CompoundTag();
			if (!hadTable) {
				if (hadLegacyTotem) {
					skills.putBoolean(WardenSkill.TOTEM.name(), true);
				}
				if (hadLegacyShoulder) {
					skills.putBoolean(WardenSkill.SHOULDER.name(), true);
				}
				if (hadLegacyBanner) {
					skills.putBoolean(WardenSkill.BANNER.name(), true);
				}
			}
			if (unlocked) {
				skills.putBoolean(skill.name(), true);
			} else {
				skills.remove(skill.name());
				if (skill == WardenSkill.TOTEM
						|| skill == WardenSkill.SHOULDER) {
					CompoundTag parts = nbt.getCompound(SUIT_PART_STACKS);
					parts.remove(skill == WardenSkill.TOTEM
							? ArmorPartItem.Kind.C1.name()
							: ArmorPartItem.Kind.C2.name());
					if (parts.getAllKeys().isEmpty()) {
						nbt.remove(SUIT_PART_STACKS);
					} else {
						nbt.put(SUIT_PART_STACKS, parts);
					}
				}
			}
			if (skills.getAllKeys().isEmpty()) {
				nbt.remove(WARDEN_SKILLS);
			} else {
				nbt.put(WARDEN_SKILLS, skills);
			}
		});
	}

	public static int maxShieldCharges(Player player) {
		return player != null
				&& hasWardenSkill(player, WardenSkill.CHARGED_SHIELD)
				? MAX_SHIELD_CHARGES : BASE_SHIELD_CHARGES;
	}

	public static int maxShieldCharges(ItemStack controller) {
		return hasWardenSkill(controller, WardenSkill.CHARGED_SHIELD)
				? MAX_SHIELD_CHARGES : BASE_SHIELD_CHARGES;
	}

	public static boolean hasStriderSkill(Player player,
			StriderSkill skill) {
		return player != null
				&& MechanicianUndersuitItem.isWearingFullSet(player)
				&& hasStriderSkill(suitController(player), skill);
	}

	public static boolean hasStriderSkill(ItemStack controller,
			StriderSkill skill) {
		if (skill == null || !SuitProfessionRegistry.isStrider(controller)) {
			return false;
		}
		CompoundTag data = customData(controller);
		// Once the new skill table exists on the undersuit, it is authoritative
		// so unlocking LEG_BUFFER (which enables JUMP_THRUSTER platform for
		// slides/glides/missiles) never falls back to auto-unlocking JUMP_THRUST.
		if (data.contains(STRIDER_SKILLS, Tag.TAG_COMPOUND)) {
			return data.getCompound(STRIDER_SKILLS).getBoolean(skill.name());
		}
		return hasLegacyStriderSkill(controller, skill);
	}

	private static boolean hasLegacyStriderSkill(ItemStack controller,
			StriderSkill skill) {
		boolean legacyThruster = BackpackUpgradeData.launcherType(controller)
				== BackpackUpgradeData.LauncherType.JUMP_THRUSTER;
		return switch (skill) {
			case LEG_BUFFER -> !suitPartId(controller, ArmorPartItem.Kind.F1)
					.isEmpty() || legacyThruster;
			case JUMP_THRUST -> legacyThruster;
			case LOCK_STRIKE -> legacyThruster
					&& BackpackUpgradeData.hasMissileBox(controller);
			default -> false;
		};
	}

	public static void setStriderSkill(Player player, StriderSkill skill,
			boolean unlocked) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty() || skill == null) {
			return;
		}
		setStriderSkill(controller, skill, unlocked);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setStriderSkill(ItemStack controller, StriderSkill skill,
			boolean unlocked) {
		if (!isSuitController(controller) || skill == null) {
			return;
		}
		boolean hadLegacyLegBuffer = hasLegacyStriderSkill(
				controller, StriderSkill.LEG_BUFFER);
		boolean hadLegacyJumpThrust = hasLegacyStriderSkill(
				controller, StriderSkill.JUMP_THRUST);
		boolean hadLegacyLockStrike = hasLegacyStriderSkill(
				controller, StriderSkill.LOCK_STRIKE);
		StackNbt.update(controller, nbt -> {
			boolean hadTable = nbt.contains(STRIDER_SKILLS, Tag.TAG_COMPOUND);
			CompoundTag skills = hadTable
					? nbt.getCompound(STRIDER_SKILLS)
					: new CompoundTag();
			if (!hadTable) {
				if (hadLegacyLegBuffer) {
					skills.putBoolean(StriderSkill.LEG_BUFFER.name(), true);
				}
				if (hadLegacyJumpThrust) {
					skills.putBoolean(StriderSkill.JUMP_THRUST.name(), true);
				}
				if (hadLegacyLockStrike) {
					skills.putBoolean(StriderSkill.LOCK_STRIKE.name(), true);
				}
			}
			if (unlocked) {
				skills.putBoolean(skill.name(), true);
			} else {
				skills.remove(skill.name());
				if (skill == StriderSkill.LEG_BUFFER) {
					CompoundTag parts = nbt.getCompound(SUIT_PART_STACKS);
					parts.remove(ArmorPartItem.Kind.F1.name());
					if (parts.getAllKeys().isEmpty()) {
						nbt.remove(SUIT_PART_STACKS);
					} else {
						nbt.put(SUIT_PART_STACKS, parts);
					}
				}
			}
			if (skills.getAllKeys().isEmpty()) {
				nbt.remove(STRIDER_SKILLS);
			} else {
				nbt.put(STRIDER_SKILLS, skills);
			}
		});
	}

	public static boolean canUseStriderFreeFlight(Player player) {
		if (player == null) {
			return false;
		}
		ItemStack backpack = BackpackPlatform.stack(player);
		return canUseStriderFreeFlight(backpack);
	}

	public static boolean canUseStriderFreeFlight(ItemStack carrier) {
		if (!BackpackUpgradeData.canUseJumpThruster(carrier)) {
			return false;
		}
		if (carrier.getItem() instanceof MechanicianUndersuitItem) {
			return hasStriderSkill(carrier, StriderSkill.JUMP_THRUST);
		}
		return true;
	}

	public static boolean hasStriderHighEnergyEngine(Player player) {
		return hasStriderSkill(player, StriderSkill.HIGH_ENERGY_ENGINE);
	}

	public static boolean hasStriderHighEnergyEngine(ItemStack controller) {
		return hasStriderSkill(controller, StriderSkill.HIGH_ENERGY_ENGINE);
	}

	public static int striderMissileCapacity(Player player) {
		if (player == null) {
			return 0;
		}
		return striderMissileCapacity(BackpackPlatform.stack(player));
	}

	public static int striderMissileCapacity(ItemStack carrier) {
		if (!BackpackUpgradeData.canUseMissileBox(carrier)) {
			return 0;
		}
		if (carrier.getItem() instanceof MechanicianUndersuitItem) {
			if (hasStriderSkill(carrier, StriderSkill.FIRE_CONTROL_BARRAGE)) {
				return STRIDER_MISSILE_MAX_CAP;
			}
			if (hasStriderSkill(carrier, StriderSkill.BARRAGE_COVERAGE)) {
				return STRIDER_MISSILE_MID_CAP;
			}
			return hasStriderSkill(carrier, StriderSkill.LOCK_STRIKE)
					? STRIDER_MISSILE_BASE_CAP : 0;
		}
		return STRIDER_MISSILE_MAX_CAP;
	}

	public static int striderMissileRechargeTicks(Player player) {
		if (player == null) {
			return STRIDER_MISSILE_BASE_RECHARGE_TICKS;
		}
		return striderMissileRechargeTicks(BackpackPlatform.stack(player));
	}

	public static int striderMissileRechargeTicks(ItemStack carrier) {
		if (carrier != null
				&& carrier.getItem() instanceof MechanicianUndersuitItem) {
			if (hasStriderSkill(carrier, StriderSkill.FIRE_CONTROL_BARRAGE)) {
				return STRIDER_MISSILE_FAST_RECHARGE_TICKS;
			}
			if (hasStriderSkill(carrier, StriderSkill.BARRAGE_COVERAGE)) {
				return STRIDER_MISSILE_MID_RECHARGE_TICKS;
			}
			return STRIDER_MISSILE_BASE_RECHARGE_TICKS;
		}
		return STRIDER_MISSILE_FAST_RECHARGE_TICKS;
	}

	public static boolean hasStriderMissileRetarget(Player player) {
		return hasStriderSkill(player, StriderSkill.FIRE_CONTROL_BARRAGE);
	}

	public static boolean hasBinderSkill(Player player,
			BinderSkill skill) {
		return player != null
				&& MechanicianUndersuitItem.isWearingFullSet(player)
				&& hasBinderSkill(suitController(player), skill);
	}

	public static boolean hasBinderSkill(ItemStack controller,
			BinderSkill skill) {
		if (skill == null || !SuitProfessionRegistry.isBinder(controller)) {
			return false;
		}
		CompoundTag data = customData(controller);
		if (data.contains(BINDER_SKILLS, Tag.TAG_COMPOUND)) {
			return data.getCompound(BINDER_SKILLS).getBoolean(skill.name());
		}
		return hasLegacyBinderSkill(controller, skill);
	}

	private static boolean hasLegacyBinderSkill(ItemStack controller,
			BinderSkill skill) {
		return switch (skill) {
			case SOUL_CHAIN -> !suitPartId(controller, ArmorPartItem.Kind.C3)
					.isEmpty();
			case SOUL_ANCHOR, SOUL_HOOK ->
					!suitPartId(controller, ArmorPartItem.Kind.T1).isEmpty();
			default -> false;
		};
	}

	public static void setBinderSkill(Player player, BinderSkill skill,
			boolean unlocked) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty() || skill == null) {
			return;
		}
		setBinderSkill(controller, skill, unlocked);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setBinderSkill(ItemStack controller, BinderSkill skill,
			boolean unlocked) {
		if (!isSuitController(controller) || skill == null) {
			return;
		}
		boolean hadLegacyChain = hasLegacyBinderSkill(
				controller, BinderSkill.SOUL_CHAIN);
		boolean hadLegacyAnchor = hasLegacyBinderSkill(
				controller, BinderSkill.SOUL_ANCHOR);
		boolean hadLegacyHook = hasLegacyBinderSkill(
				controller, BinderSkill.SOUL_HOOK);
		StackNbt.update(controller, nbt -> {
			boolean hadTable = nbt.contains(BINDER_SKILLS, Tag.TAG_COMPOUND);
			CompoundTag skills = hadTable
					? nbt.getCompound(BINDER_SKILLS)
					: new CompoundTag();
			if (!hadTable) {
				if (hadLegacyChain) {
					skills.putBoolean(BinderSkill.SOUL_CHAIN.name(), true);
				}
				if (hadLegacyAnchor) {
					skills.putBoolean(BinderSkill.SOUL_ANCHOR.name(), true);
				}
				if (hadLegacyHook) {
					skills.putBoolean(BinderSkill.SOUL_HOOK.name(), true);
				}
			}
			if (unlocked) {
				skills.putBoolean(skill.name(), true);
			} else {
				skills.remove(skill.name());
				if (skill == BinderSkill.SOUL_CHAIN
						|| skill == BinderSkill.SOUL_ANCHOR) {
					CompoundTag parts = nbt.getCompound(SUIT_PART_STACKS);
					parts.remove(skill == BinderSkill.SOUL_CHAIN
							? ArmorPartItem.Kind.C3.name()
							: ArmorPartItem.Kind.T1.name());
					if (parts.getAllKeys().isEmpty()) {
						nbt.remove(SUIT_PART_STACKS);
					} else {
						nbt.put(SUIT_PART_STACKS, parts);
					}
				}
			}
			if (skills.getAllKeys().isEmpty()) {
				nbt.remove(BINDER_SKILLS);
			} else {
				nbt.put(BINDER_SKILLS, skills);
			}
		});
	}

	public static boolean hasBinderPainLink(Player player) {
		return hasBinderSkill(player, BinderSkill.PAIN_LINK);
	}

	public static boolean hasBinderSoulBind(Player player) {
		return hasBinderSkill(player, BinderSkill.SOUL_BIND);
	}

	public static boolean hasBinderSoulHook(Player player) {
		return hasBinderSkill(player, BinderSkill.SOUL_HOOK);
	}

	public static boolean hasBinderSoulVortex(Player player) {
		return hasBinderSkill(player, BinderSkill.SOUL_VORTEX);
	}

	public static boolean hasGunnerSkill(Player player,
			GunnerSkill skill) {
		return player != null
				&& MechanicianUndersuitItem.isWearingFullSet(player)
				&& hasGunnerSkill(suitController(player), skill);
	}

	public static boolean hasGunnerSkill(ItemStack controller,
			GunnerSkill skill) {
		if (skill == null || !SuitProfessionRegistry.isGunner(controller)) {
			return false;
		}
		CompoundTag data = customData(controller);
		if (data.contains(GUNNER_SKILLS, Tag.TAG_COMPOUND)) {
			return data.getCompound(GUNNER_SKILLS).getBoolean(skill.name());
		}
		return hasLegacyGunnerSkill(controller, skill);
	}

	private static boolean hasLegacyGunnerSkill(ItemStack controller,
			GunnerSkill skill) {
		BackpackUpgradeData.LauncherType type =
				BackpackUpgradeData.launcherType(controller);
		boolean legacyTurret = type == BackpackUpgradeData.LauncherType.AUTO
				|| type == BackpackUpgradeData.LauncherType.PORTABLE;
		return switch (skill) {
			case RADAR_PROBE, LAUNCHER -> legacyTurret;
			default -> false;
		};
	}

	public static void setGunnerSkill(Player player, GunnerSkill skill,
			boolean unlocked) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty() || skill == null) {
			return;
		}
		setGunnerSkill(controller, skill, unlocked);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setGunnerSkill(ItemStack controller, GunnerSkill skill,
			boolean unlocked) {
		if (!isSuitController(controller) || skill == null) {
			return;
		}
		boolean hadLegacyRadar = hasLegacyGunnerSkill(
				controller, GunnerSkill.RADAR_PROBE);
		boolean hadLegacyLauncher = hasLegacyGunnerSkill(
				controller, GunnerSkill.LAUNCHER);
		StackNbt.update(controller, nbt -> {
			boolean hadTable = nbt.contains(GUNNER_SKILLS, Tag.TAG_COMPOUND);
			CompoundTag skills = hadTable
					? nbt.getCompound(GUNNER_SKILLS)
					: new CompoundTag();
			if (!hadTable) {
				if (hadLegacyRadar) {
					skills.putBoolean(GunnerSkill.RADAR_PROBE.name(), true);
				}
				if (hadLegacyLauncher) {
					skills.putBoolean(GunnerSkill.LAUNCHER.name(), true);
				}
			}
			if (unlocked) {
				skills.putBoolean(skill.name(), true);
			} else {
				skills.remove(skill.name());
			}
			if (skills.getAllKeys().isEmpty()) {
				nbt.remove(GUNNER_SKILLS);
			} else {
				nbt.put(GUNNER_SKILLS, skills);
			}
		});
	}

	public static boolean hasGunnerRadarProbe(Player player) {
		return hasGunnerSkill(player, GunnerSkill.RADAR_PROBE);
	}

	public static boolean hasGunnerRadarProbe(ItemStack controller) {
		return hasGunnerSkill(controller, GunnerSkill.RADAR_PROBE);
	}

	public static boolean hasGunnerLauncher(Player player) {
		return hasGunnerSkill(player, GunnerSkill.LAUNCHER);
	}

	public static boolean hasGunnerLauncher(ItemStack controller) {
		if (controller == null || controller.isEmpty()) {
			return false;
		}
		if (SuitProfessionRegistry.isGunner(controller)) {
			return hasGunnerSkill(controller, GunnerSkill.LAUNCHER);
		}
		return BackpackUpgradeData.launcherType(controller)
				== BackpackUpgradeData.LauncherType.AUTO;
	}

	public static boolean hasGunnerComputeOptimization(Player player) {
		return hasGunnerSkill(player, GunnerSkill.COMPUTE_OPTIMIZATION);
	}

	public static boolean hasGunnerOmniRadar(Player player) {
		return hasGunnerSkill(player, GunnerSkill.EFFICIENT_RELOAD);
	}

	public static double gunnerRadarRange(Player player) {
		return hasGunnerSkill(player, GunnerSkill.SIGNAL_BOOST)
				? GUNNER_BOOST_RADAR_RANGE : GUNNER_BASE_RADAR_RANGE;
	}

	public static int gunnerMaxCharges(Player player) {
		if (player == null) {
			return 0;
		}
		return gunnerMaxCharges(BackpackPlatform.stack(player));
	}

	public static int gunnerMaxCharges(ItemStack carrier) {
		if (!hasGunnerLauncher(carrier)) {
			return 0;
		}
		if (SuitProfessionRegistry.isGunner(carrier)) {
			if (hasGunnerSkill(carrier, GunnerSkill.EFFICIENT_RELOAD)) {
				return GUNNER_MAX_CHARGES;
			}
			if (hasGunnerSkill(carrier, GunnerSkill.ROTARY_MAGAZINE)) {
				return GUNNER_ROTARY_CHARGES;
			}
			return GUNNER_BASE_CHARGES;
		}
		return GUNNER_BASE_CHARGES;
	}

	public static int gunnerFireIntervalTicks(Player player) {
		return hasGunnerSkill(player, GunnerSkill.ROTARY_MAGAZINE)
				? GUNNER_FAST_FIRE_INTERVAL_TICKS
				: GUNNER_BASE_FIRE_INTERVAL_TICKS;
	}

	public static int gunnerDepletedCooldownTicks(Player player) {
		return hasGunnerSkill(player, GunnerSkill.EFFICIENT_RELOAD)
				? GUNNER_FAST_COOLDOWN_TICKS
				: GUNNER_BASE_COOLDOWN_TICKS;
	}

	public static int gunnerIdleRechargeTicks(Player player) {
		return hasGunnerSkill(player, GunnerSkill.EFFICIENT_RELOAD)
				? GUNNER_FAST_IDLE_RECHARGE_TICKS
				: GUNNER_BASE_IDLE_RECHARGE_TICKS;
	}

	public static boolean hasHeraldSkill(Player player,
			HeraldSkill skill) {
		return player != null
				&& MechanicianUndersuitItem.isWearingFullSet(player)
				&& hasHeraldSkill(suitController(player), skill);
	}

	public static boolean hasHeraldSkill(ItemStack controller,
			HeraldSkill skill) {
		if (skill == null || !SuitProfessionRegistry.isHerald(controller)) {
			return false;
		}
		CompoundTag data = customData(controller);
		if (data.contains(HERALD_SKILLS, Tag.TAG_COMPOUND)) {
			return data.getCompound(HERALD_SKILLS).getBoolean(skill.name());
		}
		return hasLegacyHeraldSkill(controller, skill);
	}

	private static boolean hasLegacyHeraldSkill(ItemStack controller,
			HeraldSkill skill) {
		boolean legacyAntenna = BackpackUpgradeData.launcherType(controller)
				== BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
		return switch (skill) {
			case SUMMON_ANTENNA -> legacyAntenna;
			case ENTITY_LOCK -> false;
			case DISPATCH_GOLEM -> legacyAntenna
					&& BackpackUpgradeData.hasGolemCapsule(controller);
			case DISPATCH_FORTRESS -> legacyAntenna
					&& BackpackUpgradeData.hasFortressCapsule(controller);
		};
	}

	public static void setHeraldSkill(Player player, HeraldSkill skill,
			boolean unlocked) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty() || skill == null) {
			return;
		}
		setHeraldSkill(controller, skill, unlocked);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setHeraldSkill(ItemStack controller, HeraldSkill skill,
			boolean unlocked) {
		if (!isSuitController(controller) || skill == null) {
			return;
		}
		boolean hadLegacyAntenna = hasLegacyHeraldSkill(
				controller, HeraldSkill.SUMMON_ANTENNA);
		boolean hadLegacyGolem = hasLegacyHeraldSkill(
				controller, HeraldSkill.DISPATCH_GOLEM);
		boolean hadLegacyFortress = hasLegacyHeraldSkill(
				controller, HeraldSkill.DISPATCH_FORTRESS);
		StackNbt.update(controller, nbt -> {
			boolean hadTable = nbt.contains(HERALD_SKILLS, Tag.TAG_COMPOUND);
			CompoundTag skills = hadTable
					? nbt.getCompound(HERALD_SKILLS)
					: new CompoundTag();
			if (!hadTable) {
				if (hadLegacyAntenna) {
					skills.putBoolean(HeraldSkill.SUMMON_ANTENNA.name(), true);
				}
				if (hadLegacyGolem) {
					skills.putBoolean(HeraldSkill.DISPATCH_GOLEM.name(), true);
				}
				if (hadLegacyFortress) {
					skills.putBoolean(HeraldSkill.DISPATCH_FORTRESS.name(), true);
				}
			}
			if (unlocked) {
				skills.putBoolean(skill.name(), true);
			} else {
				skills.remove(skill.name());
			}
			if (skills.getAllKeys().isEmpty()) {
				nbt.remove(HERALD_SKILLS);
			} else {
				nbt.put(HERALD_SKILLS, skills);
			}
		});
	}

	public static boolean hasHeraldAntenna(Player player) {
		return hasHeraldSkill(player, HeraldSkill.SUMMON_ANTENNA);
	}

	public static boolean hasHeraldAntenna(ItemStack controller) {
		return hasHeraldSkill(controller, HeraldSkill.SUMMON_ANTENNA);
	}

	public static boolean hasHeraldEntityLock(Player player) {
		return hasHeraldSkill(player, HeraldSkill.ENTITY_LOCK);
	}

	public static boolean hasHeraldGolem(Player player) {
		return hasHeraldSkill(player, HeraldSkill.DISPATCH_GOLEM);
	}

	public static boolean hasHeraldGolem(ItemStack controller) {
		return hasHeraldSkill(controller, HeraldSkill.DISPATCH_GOLEM);
	}

	public static boolean hasHeraldFortress(Player player) {
		return hasHeraldSkill(player, HeraldSkill.DISPATCH_FORTRESS);
	}

	public static boolean hasHeraldFortress(ItemStack controller) {
		return hasHeraldSkill(controller, HeraldSkill.DISPATCH_FORTRESS);
	}

	public static String heraldSelectedSummon(Player player) {
		if (player == null) {
			return "";
		}
		return heraldSelectedSummon(suitController(player));
	}

	public static String heraldSelectedSummon(ItemStack controller) {
		if (!isSuitController(controller)) {
			return "";
		}
		String stored = customData(controller).getString(HERALD_SELECTED_SUMMON);
		if (HERALD_SUMMON_GOLEM.equals(stored)
				&& hasHeraldGolem(controller)) {
			return HERALD_SUMMON_GOLEM;
		}
		if (HERALD_SUMMON_FORTRESS.equals(stored)
				&& hasHeraldFortress(controller)) {
			return HERALD_SUMMON_FORTRESS;
		}
		if (hasHeraldGolem(controller)) {
			return HERALD_SUMMON_GOLEM;
		}
		if (hasHeraldFortress(controller)) {
			return HERALD_SUMMON_FORTRESS;
		}
		return "";
	}

	public static void setHeraldSelectedSummon(Player player,
			String summonId) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty()) {
			return;
		}
		setHeraldSelectedSummon(controller, summonId);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setHeraldSelectedSummon(ItemStack controller,
			String summonId) {
		if (!isSuitController(controller)) {
			return;
		}
		StackNbt.update(controller, nbt -> {
			if (summonId == null || summonId.isEmpty()) {
				nbt.remove(HERALD_SELECTED_SUMMON);
			} else {
				nbt.putString(HERALD_SELECTED_SUMMON, summonId);
			}
		});
	}

	public static String suitPartId(ItemStack controller,
			ArmorPartItem.Kind kind) {
		if (!isSuitController(controller)) {
			return "";
		}
		CompoundTag parts = customData(controller).getCompound(SUIT_PART_STACKS);
		return parts.contains(kind.name(), Tag.TAG_COMPOUND)
				? kind.name() : "";
	}

	public static ItemStack suitStoredPart(ItemStack controller,
			ArmorPartItem.Kind kind, net.minecraft.core.RegistryAccess registries) {
		if (!isSuitController(controller)) {
			return ItemStack.EMPTY;
		}
		CompoundTag parts = customData(controller).getCompound(SUIT_PART_STACKS);
		if (!parts.contains(kind.name(), Tag.TAG_COMPOUND)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = ItemStack.of(parts.getCompound(kind.name()));
		return stack.getItem() instanceof ArmorPartItem part
				&& part.kind() == kind ? stack : ItemStack.EMPTY;
	}

	public static ItemStack suitStoredPart(Player player,
			ArmorPartItem.Kind kind) {
		return suitStoredPart(suitController(player), kind,
				player.level().registryAccess());
	}

	public static void setSuitStoredPart(Player player,
			ArmorPartItem.Kind kind, ItemStack stack) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty()) {
			return;
		}
		setSuitStoredPart(controller, kind, stack,
				player.level().registryAccess());
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
	}

	public static void setSuitStoredPart(ItemStack controller,
			ArmorPartItem.Kind kind, ItemStack stack,
			net.minecraft.core.RegistryAccess registries) {
		if (!isSuitController(controller)) {
			return;
		}
		boolean valid = stack.getItem() instanceof ArmorPartItem part
				&& part.kind() == kind;
		Tag encoded = valid
				? stack.copyWithCount(1).save(new CompoundTag()) : null;
		StackNbt.update(controller, nbt -> {
			CompoundTag parts = nbt.getCompound(SUIT_PART_STACKS);
			if (encoded == null) {
				parts.remove(kind.name());
			} else {
				parts.put(kind.name(), encoded.copy());
			}
			if (parts.getAllKeys().isEmpty()) {
				nbt.remove(SUIT_PART_STACKS);
			} else {
				nbt.put(SUIT_PART_STACKS, parts);
			}
		});
	}

	public static List<ItemStack> clearSuitParts(Player player) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty()) {
			return List.of();
		}
		net.minecraft.core.RegistryAccess registries =
				player.level().registryAccess();
		List<ItemStack> removed = new ArrayList<>();
		for (ArmorPartItem.Kind kind : ArmorPartItem.Kind.values()) {
			ItemStack stack = suitStoredPart(controller, kind, registries);
			if (!stack.isEmpty()) {
				removed.add(stack.copyWithCount(1));
			}
		}
		StackNbt.update(controller,
				nbt -> nbt.remove(SUIT_PART_STACKS));
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
		return removed;
	}

	public static boolean isStationLocked(ItemStack stack) {
		return stack != null && !stack.isEmpty()
				&& customData(stack).getBoolean(STATION_LOCKED);
	}

	public static void setStationLocked(ItemStack stack, boolean locked) {
		if (stack == null || stack.isEmpty()) {
			return;
		}
		StackNbt.update(stack, nbt -> {
			if (locked) {
				nbt.putBoolean(STATION_LOCKED, true);
			} else {
				nbt.remove(STATION_LOCKED);
			}
		});
	}

	public static boolean isChestplate(ItemStack stack) {
		return stack != null && !stack.isEmpty()
				&& stack.getItem() instanceof MechanicianArmorItem armor
				&& armor.piece() == MechanicianArmorPiece.CHESTPLATE;
	}

	public static String partId(ItemStack chest, ArmorPartItem.Kind kind) {
		if (!isPartContainer(chest, kind)) {
			return "";
		}
		return customData(chest).getString(partKey(kind));
	}

	public static boolean hasPart(ItemStack chest, ArmorPartItem.Kind kind) {
		return !partId(chest, kind).isEmpty();
	}

	public static void setPartId(ItemStack chest, ArmorPartItem.Kind kind,
								 String itemId) {
		if (!isPartContainer(chest, kind)) {
			return;
		}
		StackNbt.update(chest, nbt -> {
			if (itemId == null || itemId.isEmpty()) {
				nbt.remove(partKey(kind));
			} else {
				nbt.putString(partKey(kind), itemId);
			}
		});
	}

	/**
	 * Returns the currently equipped armor item that owns the requested module
	 * group. C parts live on the chestplate, T parts on the leggings and F parts
	 * on the boots.
	 */
	public static ItemStack equippedPartContainer(Player player,
			ArmorPartItem.Kind kind) {
		ItemStack stack = player.getItemBySlot(kind.equipmentSlot());
		return isPartContainer(stack, kind) ? stack : ItemStack.EMPTY;
	}

	public static boolean isPartContainer(ItemStack stack,
			ArmorPartItem.Kind kind) {
		if (stack == null || stack.isEmpty()
				|| !(stack.getItem() instanceof MechanicianArmorItem armor)) {
			return false;
		}
		return switch (kind.group()) {
			case CHEST -> armor.piece() == MechanicianArmorPiece.CHESTPLATE;
			case LEGS -> armor.piece() == MechanicianArmorPiece.LEGGINGS;
			case FEET -> armor.piece() == MechanicianArmorPiece.BOOTS;
		};
	}

	/**
	 * Stores the complete module stack so item components survive equipping,
	 * removing and re-equipping the armor piece.
	 */
	public static void setStoredPart(ItemStack container,
			ArmorPartItem.Kind kind, ItemStack stack,
			net.minecraft.core.RegistryAccess registries) {
		if (!isPartContainer(container, kind)) {
			return;
		}
		boolean valid = stack.getItem() instanceof ArmorPartItem part
				&& part.kind() == kind;
		String itemId = valid
				? BuiltInRegistries.ITEM.getKey(stack.getItem()).toString() : "";
		Tag encoded = valid
				? stack.copyWithCount(1).save(new CompoundTag()) : null;
		StackNbt.update(container, nbt -> {
			if (valid) {
				nbt.putString(partKey(kind), itemId);
			} else {
				nbt.remove(partKey(kind));
			}
			CompoundTag parts = nbt.getCompound(PART_STACKS);
			if (encoded == null) {
				parts.remove(kind.name());
			} else {
				parts.put(kind.name(), encoded.copy());
			}
			if (parts.getAllKeys().isEmpty()) {
				nbt.remove(PART_STACKS);
			} else {
				nbt.put(PART_STACKS, parts);
			}
		});
	}

	public static ItemStack storedPart(ItemStack container,
			ArmorPartItem.Kind kind, net.minecraft.core.RegistryAccess registries) {
		if (!isPartContainer(container, kind)) {
			return ItemStack.EMPTY;
		}
		CompoundTag parts = customData(container).getCompound(PART_STACKS);
		if (!parts.contains(kind.name(), Tag.TAG_COMPOUND)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = ItemStack.of(parts.getCompound(kind.name()));
		return stack.getItem() instanceof ArmorPartItem part
				&& part.kind() == kind ? stack : ItemStack.EMPTY;
	}

	/**
	 * Version-2 migration: move pre-r1522 module components from chest, legs and
	 * boots onto the undersuit controller without overwriting newer suit data.
	 */
	public static boolean migrateLegacyPartsToSuit(Player player) {
		ItemStack controller = suitController(player);
		if (controller.isEmpty()) {
			return false;
		}
		net.minecraft.core.RegistryAccess registries =
				player.level().registryAccess();
		boolean suitChanged = false;
		Set<EquipmentSlot> changedContainers = new HashSet<>();
		for (ArmorPartItem.Kind kind : ArmorPartItem.Kind.values()) {
			ItemStack container = equippedPartContainer(player, kind);
			if (container.isEmpty()) {
				continue;
			}
			ItemStack legacy = storedPart(container, kind, registries);
			if (legacy.isEmpty()) {
				String itemId = partId(container, kind);
				ResourceLocation id = itemId.isEmpty()
						? null : ResourceLocation.tryParse(itemId);
				if (id != null) {
					ItemStack candidate =
							new ItemStack(BuiltInRegistries.ITEM.get(id));
					if (candidate.getItem() instanceof ArmorPartItem part
							&& part.kind() == kind) {
						legacy = candidate;
					}
				}
			}
			if (legacy.isEmpty()) {
				continue;
			}
			if (suitPartId(controller, kind).isEmpty()) {
				setSuitStoredPart(controller, kind, legacy, registries);
				suitChanged = true;
			}
			setStoredPart(container, kind, ItemStack.EMPTY, registries);
			changedContainers.add(kind.equipmentSlot());
		}
		if (suitChanged) {
			ArmorEquipmentTransaction.begin(player);
			try {
				player.setItemSlot(EquipmentSlot.HEAD, controller.copy());
			} finally {
				ArmorEquipmentTransaction.end(player);
			}
		}
		for (EquipmentSlot slot : changedContainers) {
			ItemStack container = player.getItemBySlot(slot);
			if (container.isEmpty()) {
				continue;
			}
			ArmorEquipmentTransaction.begin(player);
			try {
				player.setItemSlot(slot, container.copy());
			} finally {
				ArmorEquipmentTransaction.end(player);
			}
		}
		return suitChanged || !changedContainers.isEmpty();
	}

	public static long shieldCooldownUntil(ItemStack chest) {
		return longValue(chest, SHIELD_COOLDOWN_UNTIL);
	}

	public static long totemCooldownUntil(ItemStack chest) {
		return longValue(chest, TOTEM_COOLDOWN_UNTIL);
	}

	public static long shieldRechargeAt(ItemStack chest) {
		return longValue(chest, SHIELD_RECHARGE_AT);
	}

	public static int shieldCharges(ItemStack chest) {
		return shieldCharges(chest, MAX_SHIELD_CHARGES);
	}

	public static int shieldCharges(ItemStack chest, int maxCharges) {
		if (!isChestplate(chest)) {
			return 0;
		}
		int cap = Math.max(0, Math.min(MAX_SHIELD_CHARGES, maxCharges));
		CompoundTag data = customData(chest);
		return data.contains(SHIELD_CHARGES)
				? Math.max(0, Math.min(cap, data.getInt(SHIELD_CHARGES)))
				: cap;
	}

	public static boolean helmetExpanded(ItemStack chest) {
		if (!isChestplate(chest)) {
			return false;
		}
		return customData(chest).getBoolean(HELMET_EXPANDED);
	}

	public static long helmetTransitionStarted(ItemStack chest) {
		return longValue(chest, HELMET_TRANSITION_STARTED);
	}

	public static int helmetTransitionDuration(ItemStack chest) {
		if (!isChestplate(chest)) {
			return 0;
		}
		CompoundTag data = customData(chest);
		return Math.max(0, data.getInt(HELMET_TRANSITION_DURATION));
	}

	public static void beginHelmetTransition(ItemStack chest, boolean expanded,
											 long startedAt) {
		if (!isChestplate(chest)) {
			return;
		}
		int duration = expanded ? HELMET_EXPAND_TICKS : HELMET_FOLD_TICKS;
		StackNbt.update(chest, nbt -> {
			nbt.putBoolean(HELMET_EXPANDED, expanded);
			nbt.putLong(HELMET_TRANSITION_STARTED, startedAt);
			nbt.putInt(HELMET_TRANSITION_DURATION, duration);
		});
	}

	/** Pins the helmet at its authored face-covered pose without a transition. */
	public static void setHelmetClosed(ItemStack chest) {
		if (!isChestplate(chest)) {
			return;
		}
		StackNbt.update(chest, nbt -> {
			// The authored "展开" tail covers the face. The historical NBT
			// name is retained for save compatibility.
			nbt.putBoolean(HELMET_EXPANDED, true);
			nbt.remove(HELMET_TRANSITION_STARTED);
			nbt.remove(HELMET_TRANSITION_DURATION);
		});
	}

	/** Clears the fold state when the chestplate leaves the equipped set. */
	public static void clearHelmetTransition(ItemStack chest) {
		if (!isChestplate(chest)) {
			return;
		}
		StackNbt.update(chest, nbt -> {
			nbt.remove(HELMET_EXPANDED);
			nbt.remove(HELMET_TRANSITION_STARTED);
			nbt.remove(HELMET_TRANSITION_DURATION);
		});
	}

	public static int shieldRechargeKills(ItemStack chest) {
		if (!isChestplate(chest)) {
			return 0;
		}
		CompoundTag data = customData(chest);
		return data.contains(SHIELD_RECHARGE_KILLS)
				? Math.max(0, Math.min(3, data.getInt(SHIELD_RECHARGE_KILLS)))
				: 0;
	}

	public static long shieldRechargeWindowUntil(ItemStack chest) {
		return longValue(chest, SHIELD_RECHARGE_WINDOW_UNTIL);
	}

	public static void setShieldCooldownUntil(ItemStack chest, long until) {
		setLong(chest, SHIELD_COOLDOWN_UNTIL, until);
	}

	public static void setTotemCooldownUntil(ItemStack chest, long until) {
		setLong(chest, TOTEM_COOLDOWN_UNTIL, until);
	}

	public static void setShieldRechargeAt(ItemStack chest, long until) {
		setLong(chest, SHIELD_RECHARGE_AT, until);
	}

	public static void setShieldCharges(ItemStack chest, int charges) {
		if (!isChestplate(chest)) {
			return;
		}
		int clamped = Math.max(0, Math.min(MAX_SHIELD_CHARGES, charges));
		StackNbt.update(chest,
				nbt -> nbt.putInt(SHIELD_CHARGES, clamped));
	}

	public static void setShieldRechargeKills(ItemStack chest, int kills) {
		if (!isChestplate(chest)) {
			return;
		}
		int clamped = Math.max(0, Math.min(3, kills));
		StackNbt.update(chest, nbt -> {
			if (clamped == 0) {
				nbt.remove(SHIELD_RECHARGE_KILLS);
			} else {
				nbt.putInt(SHIELD_RECHARGE_KILLS, clamped);
			}
		});
	}

	public static void setShieldRechargeWindowUntil(ItemStack chest, long until) {
		setLong(chest, SHIELD_RECHARGE_WINDOW_UNTIL, until);
	}

	private static String partKey(ArmorPartItem.Kind kind) {
		return "mechaniciancombat_armor_part_" + kind.name().toLowerCase(Locale.ROOT);
	}

	private static long longValue(ItemStack stack, String key) {
		if (!isChestplate(stack)) {
			return 0L;
		}
		CompoundTag data = customData(stack);
		return data.contains(key) ? data.getLong(key) : 0L;
	}

	private static void setLong(ItemStack stack, String key, long value) {
		if (!isChestplate(stack)) {
			return;
		}
		StackNbt.update(stack, nbt -> {
			if (value > 0L) {
				nbt.putLong(key, value);
			} else {
				nbt.remove(key);
			}
		});
	}

	private static CompoundTag customData(ItemStack stack) {
		return StackNbt.copy(stack);
	}
}
