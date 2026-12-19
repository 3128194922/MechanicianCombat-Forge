package com.mechaniciancombat.screen;

import com.mechaniciancombat.ArmorAbilities;
import com.mechaniciancombat.ArmorEquipmentTransaction;
import com.mechaniciancombat.TkGun;
import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.block.ArmorDressingStationBlock;
import com.mechaniciancombat.block.ArmorDressingStationService;
import com.mechaniciancombat.item.ArmorPartItem;
import com.mechaniciancombat.item.ArmorUpgradeData;
import com.mechaniciancombat.item.BackpackUpgradeData;
import com.mechaniciancombat.item.BackpackPlatform;
import com.mechaniciancombat.item.FortressCapsuleBindingData;
import com.mechaniciancombat.item.MechanicianUndersuitItem;
import com.mechaniciancombat.item.SuitProfession;
import com.mechaniciancombat.item.SuitProfessionRegistry;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.Arrays;

/** Unified armor/backpack skill-tree handler opened from the dressing station with E. */
public final class EquipmentModificationScreenHandler extends AbstractContainerMenu {
	public static final int ARMOR_SLOT_START = 0;
	public static final int ARMOR_SLOT_COUNT = 3;
	public static final int UNDERSUIT_SLOT_INDEX = ARMOR_SLOT_COUNT;
	private static final int BACKPACK_DISPLAY_INDEX = ARMOR_SLOT_COUNT + 1;
	public static final int PLAYER_SLOT_START =
			ARMOR_SLOT_START + ARMOR_SLOT_COUNT + 2;
	public static final int HOTBAR_SLOT_START = PLAYER_SLOT_START + 27;
	private static final int PLAYER_INVENTORY_X = 8;
	/** First 16x16 item cell inside the frame's y=115 border. */
	private static final int INVENTORY_Y = 116;
	private static final int HOTBAR_Y = 174;
	/**
	 * Visible profession protocol slot showing and swapping the equipped
	 * undersuit. The authored frame has an 18x18 gear socket at (151,79),
	 * placing the 16x16 inner item cell at (152,80).
	 */
	public static final int UNDERSUIT_SLOT_X = 152;
	public static final int UNDERSUIT_SLOT_Y = 80;

	public static final MenuType<EquipmentModificationScreenHandler> TYPE =
			net.minecraftforge.common.extensions.IForgeMenuType.create(
					(containerId, inventory, data) ->
							new EquipmentModificationScreenHandler(
									containerId, inventory, data.readBlockPos()));

	private final BlockPos pos;
	private final Player owner;
	private final SimpleContainer armorInventory =
			new SimpleContainer(ARMOR_SLOT_COUNT + 2);

	public EquipmentModificationScreenHandler(int containerId,
			Inventory playerInventory, BlockPos pos) {
		super(TYPE, containerId);
		this.pos = pos.immutable();
		this.owner = playerInventory.player;
		EquipmentSlot[] armorSlots = {
				EquipmentSlot.CHEST,
				EquipmentSlot.LEGS,
				EquipmentSlot.FEET
		};
		for (int index = 0; index < armorSlots.length; index++) {
			addSlot(new Slot(armorInventory, index,
					-1016 - index * 18, -1000) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return false;
				}

				@Override
				public boolean mayPickup(Player playerEntity) {
					return false;
				}

				@Override
				public boolean isActive() {
					return false;
				}
			});
		}
		addSlot(new Slot(armorInventory, UNDERSUIT_SLOT_INDEX,
				UNDERSUIT_SLOT_X, UNDERSUIT_SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(Player playerEntity) {
				return false;
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		addSlot(new Slot(armorInventory, BACKPACK_DISPLAY_INDEX,
				-1070, -1000) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return false;
			}

			@Override
			public boolean mayPickup(Player playerEntity) {
				return false;
			}

			@Override
			public boolean isActive() {
				return false;
			}
		});
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(playerInventory,
						column + row * 9 + 9,
						PLAYER_INVENTORY_X + column * 18,
						INVENTORY_Y + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			addSlot(new Slot(playerInventory, column,
					PLAYER_INVENTORY_X + column * 18, HOTBAR_Y));
		}
		if (owner instanceof ServerPlayer player) {
			TkGun.ensureWardenEnergyCore(player);
		}
		syncArmorDisplay();
	}

	private EquipmentModificationScreenHandler(int containerId,
			Inventory playerInventory) {
		this(containerId, playerInventory, BlockPos.ZERO);
	}

	public BlockPos pos() {
		return pos;
	}

	public ItemStack armorDisplayStack(int index) {
		if (index < 0 || index >= armorInventory.getContainerSize()) {
			return ItemStack.EMPTY;
		}
		return armorInventory.getItem(index).copy();
	}

	@Override
	public MenuType<?> getType() {
		return TYPE;
	}

	@Override
	public boolean stillValid(Player player) {
		return player instanceof ServerPlayer serverPlayer
				&& ArmorDressingStationBlock.isStation(
						player.level().getBlockState(pos))
				&& ArmorDressingStationService.isMounted(serverPlayer)
				&& player.distanceToSqr(
						pos.getX() + 0.5D, pos.getY() + 0.5D,
						pos.getZ() + 0.5D) <= 64.0D;
	}

	public SuitProfession activeProfession() {
		return SuitProfessionRegistry.resolve(
				armorDisplayStack(UNDERSUIT_SLOT_INDEX));
	}

	@Override
	public void clicked(int slotIndex, int button,
			ClickType actionType, Player player) {
		if (slotIndex >= 0 && slotIndex < PLAYER_SLOT_START) {
			if (slotIndex == UNDERSUIT_SLOT_INDEX) {
				handleUndersuitSlotClick(button, actionType, player);
			} else if (player instanceof ServerPlayer) {
				broadcastChanges();
			}
			return;
		}
		super.clicked(slotIndex, button, actionType, player);
	}

	private void handleUndersuitSlotClick(int button,
			ClickType actionType, Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (!stillValid(serverPlayer)) {
			broadcastChanges();
			return;
		}
		if (actionType == ClickType.PICKUP
				&& (button == 0 || button == 1)) {
			ItemStack cursor = getCarried();
			if (cursor.isEmpty()) {
				message(serverPlayer,
						"message.mechaniciancombat.equipment_tree.undersuit_replace_only");
				broadcastChanges();
				return;
			}
			if (!(cursor.getItem() instanceof MechanicianUndersuitItem)) {
				message(serverPlayer,
						"message.mechaniciancombat.equipment_tree.undersuit_only");
				broadcastChanges();
				return;
			}
			ItemStack replaced = replaceEquippedUndersuit(
					serverPlayer, cursor.copyWithCount(1));
			if (!replaced.isEmpty()) {
				cursor.shrink(1);
				if (cursor.isEmpty()) {
					setCarried(ItemStack.EMPTY);
				}
				returnStack(serverPlayer, replaced);
			}
			syncEquipmentToClient(serverPlayer);
			broadcastChanges();
			broadcastChanges();
			return;
		}
		if (actionType == ClickType.SWAP
				&& ((button >= 0 && button < 9) || button == 40)) {
			Inventory inventory = serverPlayer.getInventory();
			ItemStack source = inventory.getItem(button);
			if (source.isEmpty()) {
				message(serverPlayer,
						"message.mechaniciancombat.equipment_tree.undersuit_replace_only");
				broadcastChanges();
				return;
			}
			if (!(source.getItem() instanceof MechanicianUndersuitItem)) {
				message(serverPlayer,
						"message.mechaniciancombat.equipment_tree.undersuit_only");
				broadcastChanges();
				return;
			}
			ItemStack replaced = replaceEquippedUndersuit(
					serverPlayer, source.copyWithCount(1));
			if (!replaced.isEmpty()) {
				source.shrink(1);
				if (source.isEmpty()) {
					inventory.setItem(button, replaced);
				} else {
					returnStack(serverPlayer, replaced);
				}
				inventory.setChanged();
			}
			syncEquipmentToClient(serverPlayer);
			broadcastChanges();
			broadcastChanges();
			return;
		}
		if (actionType == ClickType.QUICK_MOVE) {
			message(serverPlayer,
					"message.mechaniciancombat.equipment_tree.undersuit_replace_only");
		}
		broadcastChanges();
	}

	private ItemStack replaceEquippedUndersuit(ServerPlayer player,
			ItemStack incoming) {
		if (incoming == null || incoming.isEmpty()
				|| !(incoming.getItem() instanceof MechanicianUndersuitItem)) {
			return ItemStack.EMPTY;
		}
		ItemStack current = player.getItemBySlot(EquipmentSlot.HEAD);
		if (!(current.getItem() instanceof MechanicianUndersuitItem)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.armor_missing");
			return ItemStack.EMPTY;
		}
		SuitProfession oldProfession = SuitProfessionRegistry.resolve(current);
		SuitProfession newProfession = SuitProfessionRegistry.resolve(incoming);
		ItemStack returnedOld = current.copyWithCount(1);
		ArmorUpgradeData.setStationLocked(returnedOld, false);
		ItemStack toEquip = incoming.copyWithCount(1);
		MechanicianUndersuitItem.stripEnchantments(toEquip);
		ArmorUpgradeData.setStationLocked(toEquip, false);
		ArmorEquipmentTransaction.begin(player);
		try {
			player.setItemSlot(EquipmentSlot.HEAD, toEquip);
		} finally {
			ArmorEquipmentTransaction.end(player);
		}
		BackpackPlatform.ensureDataCurrent(player);
		BackpackPlatform.markSuitChanged(player);
		TkGunServer.onUndersuitReplaced(player, oldProfession, newProfession);
		if (!oldProfession.id().equals(newProfession.id())) {
			message(player,
					"message.mechaniciancombat.equipment_tree.profession_switched",
					newProfession.displayName());
		} else {
			message(player,
					"message.mechaniciancombat.equipment_tree.undersuit_swapped",
					newProfession.displayName());
		}
		return returnedOld;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		if (slotIndex < 0 || slotIndex >= slots.size()) {
			return ItemStack.EMPTY;
		}
		if (slotIndex < PLAYER_SLOT_START) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack original = slot.getItem();
		if (original.getItem() instanceof MechanicianUndersuitItem) {
			if (player instanceof ServerPlayer serverPlayer
					&& stillValid(serverPlayer)) {
				ItemStack replaced = replaceEquippedUndersuit(
						serverPlayer, original.copyWithCount(1));
				if (!replaced.isEmpty()) {
					original.shrink(1);
					if (original.isEmpty()) {
						slot.set(replaced);
					} else {
						slot.setChanged();
						returnStack(serverPlayer, replaced);
					}
					syncEquipmentToClient(serverPlayer);
					broadcastChanges();
					broadcastChanges();
				}
			}
			return ItemStack.EMPTY;
		}
		ItemStack copy = original.copy();
		boolean moved = slotIndex < HOTBAR_SLOT_START
				? moveItemStackTo(original, HOTBAR_SLOT_START, slots.size(), true)
				: moveItemStackTo(original, PLAYER_SLOT_START, HOTBAR_SLOT_START, true);
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (original.isEmpty()) {
			slot.set(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public void broadcastChanges() {
		syncArmorDisplay();
		super.broadcastChanges();
	}

	private void syncArmorDisplay() {
		if (!(owner instanceof ServerPlayer player)) {
			return;
		}
		EquipmentSlot[] armorSlots = {
				EquipmentSlot.CHEST,
				EquipmentSlot.LEGS,
				EquipmentSlot.FEET
		};
		for (int index = 0; index < armorSlots.length; index++) {
			ItemStack equipped = player.getItemBySlot(armorSlots[index]);
			armorInventory.setItem(index,
					equipped.isEmpty() ? ItemStack.EMPTY : equipped.copy());
		}
		ItemStack undersuit = player.getItemBySlot(EquipmentSlot.HEAD);
		armorInventory.setItem(UNDERSUIT_SLOT_INDEX,
				undersuit.getItem() instanceof
						com.mechaniciancombat.item.MechanicianUndersuitItem
						? undersuit.copy() : ItemStack.EMPTY);
		ItemStack backpack = BackpackPlatform.stack(player);
		armorInventory.setItem(BACKPACK_DISPLAY_INDEX,
				backpack.isEmpty() ? ItemStack.EMPTY : backpack.copy());
	}

	public void handleNode(ServerPlayer player, String nodeId) {
		SuitProfession activeProfession = SuitProfessionRegistry.resolve(player);
		EquipmentTreeNode node = EquipmentTreeNode.fromId(nodeId);
		if (node == null || !node.isDisplayedInProfession(activeProfession)
				|| !stillValid(player)) {
			return;
		}
		boolean active = node.isActive(player);
		if (!active && !node.parentActive(player)) {
			message(player, "message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() == null ? Component.empty()
							: node.parent().displayName());
			return;
		}
		switch (node) {
			case WARDEN_CORE, BINDER_CORE, STRIDER_CORE, GUNNER_CORE,
					HERALD_CORE -> {
				TkGun.ensureWardenEnergyCore(player);
				if (!node.isActive(player)) {
					message(player, node.receiverRequirementKey());
				}
			}
			case WARDEN_TOTEM, WARDEN_SHOULDER, WARDEN_CHARGED_SHIELD,
					WARDEN_BANNER, WARDEN_IMMORTAL_LEGION,
					WARDEN_CHARGED_BANNER -> handleWardenSkill(player, node);
			case BINDER_CHAIN, BINDER_PAIN_LINK, BINDER_SOUL_BIND,
					BINDER_ANCHOR, BINDER_SOUL_HOOK, BINDER_SOUL_VORTEX ->
					handleBinderSkill(player, node);
			case STRIDER_LEG_BUFFER, STRIDER_JUMP_THRUST,
					STRIDER_HIGH_ENERGY_ENGINE, STRIDER_LOCK_STRIKE,
					STRIDER_BARRAGE_COVERAGE,
					STRIDER_FIRE_CONTROL_BARRAGE ->
					handleStriderSkill(player, node);
			case GUNNER_RADAR_PROBE, GUNNER_SIGNAL_BOOST,
					GUNNER_COMPUTE_OPT, GUNNER_LAUNCHER,
					GUNNER_ROTARY_MAG, GUNNER_EFFICIENT_RELOAD ->
					handleGunnerSkill(player, node);
			case HERALD_ANTENNA, HERALD_ENTITY_LOCK,
					HERALD_GOLEM, HERALD_FORTRESS ->
					handleHeraldSkill(player, node);
			case WARDEN_RESERVED, WARDEN_PASSIVE_RESERVED_2,
					WARDEN_PASSIVE_RESERVED_3, WARDEN_PASSIVE_RESERVED_4,
					WARDEN_ACTIVE_RESERVED_1, WARDEN_ACTIVE_RESERVED_2,
					WARDEN_ACTIVE_RESERVED_3, WARDEN_ACTIVE_RESERVED_4,
					STRIDER_RESERVED, STRIDER_PASSIVE_RESERVED_2,
					STRIDER_PASSIVE_RESERVED_3, STRIDER_PASSIVE_RESERVED_4,
					STRIDER_ACTIVE_RESERVED_1, STRIDER_ACTIVE_RESERVED_2,
					STRIDER_ACTIVE_RESERVED_3, STRIDER_ACTIVE_RESERVED_4,
					BINDER_RESERVED, BINDER_PASSIVE_RESERVED_2,
					BINDER_PASSIVE_RESERVED_3, BINDER_PASSIVE_RESERVED_4,
					BINDER_ACTIVE_RESERVED_1, BINDER_ACTIVE_RESERVED_2,
					BINDER_ACTIVE_RESERVED_3, BINDER_ACTIVE_RESERVED_4,
					GUNNER_RESERVED, GUNNER_PASSIVE_RESERVED_2,
					GUNNER_PASSIVE_RESERVED_3, GUNNER_PASSIVE_RESERVED_4,
					GUNNER_ACTIVE_RESERVED_1, GUNNER_ACTIVE_RESERVED_2,
					GUNNER_ACTIVE_RESERVED_3, GUNNER_ACTIVE_RESERVED_4,
					HERALD_RESERVED, HERALD_PASSIVE_RESERVED_2,
					HERALD_PASSIVE_RESERVED_3, HERALD_PASSIVE_RESERVED_4,
					HERALD_PASSIVE_RESERVED_5,
					HERALD_ACTIVE_RESERVED_1, HERALD_ACTIVE_RESERVED_2,
					HERALD_ACTIVE_RESERVED_3, HERALD_ACTIVE_RESERVED_4,
					HERALD_ACTIVE_RESERVED_5,
					RESERVED_PROTOCOL ->
					message(player,
							"message.mechaniciancombat.equipment_tree.reserved");
			default -> {
				return;
			}
		}
		ArmorAbilities.sendSnapshot(player);
		BackpackPlatform.markSuitChanged(player);
		syncEquipmentToClient(player);
		broadcastChanges();
		broadcastChanges();
	}

	/**
	 * Pushes the server player's live armor slots (HEAD/CHEST/LEGS/FEET) to
	 * the owning client immediately while this non-player ScreenHandler is
	 * open, so the GUI player preview and client backpack state stay in sync.
	 */
	private static void syncEquipmentToClient(ServerPlayer player) {
		if (player == null) {
			return;
		}
		player.getInventory().setChanged();
		player.inventoryMenu.broadcastChanges();
		player.inventoryMenu.broadcastChanges();
	}

	private void handleWardenSkill(ServerPlayer player,
			EquipmentTreeNode node) {
		ArmorUpgradeData.WardenSkill skill = node.wardenSkill();
		if (skill == null) {
			return;
		}
		EquipmentTreeNode.ArmorDisplay display =
				EquipmentTreeNode.ArmorDisplay.from(player);
		SkillUnlockRequirement requirement = node.unlockRequirement();
		boolean active = node.isActive(player, display);
		if (active) {
			SkillUnlockRequirement.CheckResult check =
					requirement.canClear(player, node, display);
			if (!check.allowed()) {
				if (!check.reason().getString().isEmpty()) {
					player.displayClientMessage(check.reason(), true);
				}
				return;
			}
			clearWardenNodeRecursive(player, node);
			requirement.refundCost(player, node);
			ArmorAbilities.syncShieldCap(player, false);
			return;
		}
		if (!display.isFullSet()) {
			message(player, node.receiverRequirementKey());
			return;
		}
		SkillUnlockRequirement.CheckResult check =
				requirement.canUnlock(player, node, display);
		if (!check.allowed()) {
			if (!check.reason().getString().isEmpty()) {
				player.displayClientMessage(check.reason(), true);
			}
			return;
		}
		if (!requirement.consumeCost(player, node)) {
			return;
		}
		ArmorUpgradeData.setWardenSkill(player, skill, true);
		if (skill == ArmorUpgradeData.WardenSkill.BANNER) {
			TkGun.ensureWardenEnergyCore(player);
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.BATTLE_BANNER);
				BackpackUpgradeData.setLauncherSlot(backpack, 1);
			}
		} else if (skill == ArmorUpgradeData.WardenSkill.SHOULDER
				|| skill == ArmorUpgradeData.WardenSkill.CHARGED_SHIELD) {
			ArmorAbilities.syncShieldCap(player, true);
		}
	}

	private void clearWardenNodeRecursive(ServerPlayer player,
			EquipmentTreeNode node) {
		for (EquipmentTreeNode child : EquipmentTreeNode.values()) {
			if (child.category() == EquipmentTreeNode.Category.WARDEN
					&& child.parent() == node
					&& child.usesWardenSkillTree()) {
				clearWardenNodeRecursive(player, child);
			}
		}
		ArmorUpgradeData.WardenSkill skill = node.wardenSkill();
		if (skill == null) {
			return;
		}
		ArmorUpgradeData.setWardenSkill(player, skill, false);
		if (skill == ArmorUpgradeData.WardenSkill.BANNER) {
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()
					&& BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.BATTLE_BANNER) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.NONE);
				BackpackUpgradeData.setLauncherSlot(backpack, -1);
			}
			TkGunServer.clearWarBannerForPlayer(player);
		}
	}

	private void handleStriderSkill(ServerPlayer player,
			EquipmentTreeNode node) {
		ArmorUpgradeData.StriderSkill skill = node.striderSkill();
		if (skill == null) {
			return;
		}
		EquipmentTreeNode.ArmorDisplay display =
				EquipmentTreeNode.ArmorDisplay.from(player);
		SkillUnlockRequirement requirement = node.unlockRequirement();
		boolean active = node.isActive(player, display);
		if (active) {
			SkillUnlockRequirement.CheckResult check =
					requirement.canClear(player, node, display);
			if (!check.allowed()) {
				if (!check.reason().getString().isEmpty()) {
					player.displayClientMessage(check.reason(), true);
				}
				return;
			}
			clearStriderNodeRecursive(player, node);
			requirement.refundCost(player, node);
			TkGunServer.syncMissileBoxCap(player, false);
			return;
		}
		if (!display.isFullSet()) {
			message(player, node.receiverRequirementKey());
			return;
		}
		SkillUnlockRequirement.CheckResult check =
				requirement.canUnlock(player, node, display);
		if (!check.allowed()) {
			if (!check.reason().getString().isEmpty()) {
				player.displayClientMessage(check.reason(), true);
			}
			return;
		}
		if (!requirement.consumeCost(player, node)) {
			return;
		}
		ArmorUpgradeData.setStriderSkill(player, skill, true);
		if (skill == ArmorUpgradeData.StriderSkill.LEG_BUFFER) {
			TkGun.ensureWardenEnergyCore(player);
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.JUMP_THRUSTER);
				BackpackUpgradeData.setLauncherSlot(backpack, 1);
			}
		} else if (skill == ArmorUpgradeData.StriderSkill.LOCK_STRIKE) {
			TkGun.ensureWardenEnergyCore(player);
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.JUMP_THRUSTER);
				BackpackUpgradeData.setLauncherSlot(backpack, 1);
				BackpackUpgradeData.setMissileBox(backpack, true);
				BackpackUpgradeData.setMissileBoxSlot(backpack, 3);
			}
			TkGunServer.syncMissileBoxCap(player, true);
		} else if (skill == ArmorUpgradeData.StriderSkill.BARRAGE_COVERAGE
				|| skill == ArmorUpgradeData.StriderSkill.FIRE_CONTROL_BARRAGE) {
			TkGunServer.syncMissileBoxCap(player, true);
		}
	}

	private void clearStriderNodeRecursive(ServerPlayer player,
			EquipmentTreeNode node) {
		for (EquipmentTreeNode child : EquipmentTreeNode.values()) {
			if (child.category() == EquipmentTreeNode.Category.STRIDER
					&& child.parent() == node
					&& child.usesStriderSkillTree()) {
				clearStriderNodeRecursive(player, child);
			}
		}
		ArmorUpgradeData.StriderSkill skill = node.striderSkill();
		if (skill == null) {
			return;
		}
		ArmorUpgradeData.setStriderSkill(player, skill, false);
		ItemStack backpack = BackpackPlatform.stack(player);
		if (skill == ArmorUpgradeData.StriderSkill.LOCK_STRIKE) {
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setMissileBox(backpack, false);
				BackpackUpgradeData.setMissileBoxSlot(backpack, -1);
			}
		} else if (skill == ArmorUpgradeData.StriderSkill.JUMP_THRUST) {
			TkGunServer.clearJumpFlightForPlayer(player);
		} else if (skill == ArmorUpgradeData.StriderSkill.LEG_BUFFER) {
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setMissileBox(backpack, false);
				BackpackUpgradeData.setMissileBoxSlot(backpack, -1);
				if (BackpackUpgradeData.launcherType(backpack)
						== BackpackUpgradeData.LauncherType.JUMP_THRUSTER) {
					BackpackUpgradeData.setLauncherType(
							backpack, BackpackUpgradeData.LauncherType.NONE);
					BackpackUpgradeData.setLauncherSlot(backpack, -1);
				}
			}
			ArmorAbilities.clearBootState(player);
			TkGunServer.clearJumpFlightForPlayer(player);
		}
	}

	private void handleBinderSkill(ServerPlayer player,
			EquipmentTreeNode node) {
		ArmorUpgradeData.BinderSkill skill = node.binderSkill();
		if (skill == null) {
			return;
		}
		EquipmentTreeNode.ArmorDisplay display =
				EquipmentTreeNode.ArmorDisplay.from(player);
		SkillUnlockRequirement requirement = node.unlockRequirement();
		boolean active = node.isActive(player, display);
		if (active) {
			SkillUnlockRequirement.CheckResult check =
					requirement.canClear(player, node, display);
			if (!check.allowed()) {
				if (!check.reason().getString().isEmpty()) {
					player.displayClientMessage(check.reason(), true);
				}
				return;
			}
			clearBinderNodeRecursive(player, node);
			requirement.refundCost(player, node);
			return;
		}
		if (!display.isFullSet()) {
			message(player, node.receiverRequirementKey());
			return;
		}
		SkillUnlockRequirement.CheckResult check =
				requirement.canUnlock(player, node, display);
		if (!check.allowed()) {
			if (!check.reason().getString().isEmpty()) {
				player.displayClientMessage(check.reason(), true);
			}
			return;
		}
		if (!requirement.consumeCost(player, node)) {
			return;
		}
		ArmorUpgradeData.setBinderSkill(player, skill, true);
	}

	private void clearBinderNodeRecursive(ServerPlayer player,
			EquipmentTreeNode node) {
		for (EquipmentTreeNode child : EquipmentTreeNode.values()) {
			if (child.category() == EquipmentTreeNode.Category.BINDER
					&& child.parent() == node
					&& child.usesBinderSkillTree()) {
				clearBinderNodeRecursive(player, child);
			}
		}
		ArmorUpgradeData.BinderSkill skill = node.binderSkill();
		if (skill == null) {
			return;
		}
		ArmorUpgradeData.setBinderSkill(player, skill, false);
		if (skill == ArmorUpgradeData.BinderSkill.SOUL_ANCHOR
				|| skill == ArmorUpgradeData.BinderSkill.SOUL_CHAIN) {
			com.mechaniciancombat.SoulAnchorSkillService.finishForPlayer(player);
		}
	}

	private void handleGunnerSkill(ServerPlayer player,
			EquipmentTreeNode node) {
		ArmorUpgradeData.GunnerSkill skill = node.gunnerSkill();
		if (skill == null) {
			return;
		}
		EquipmentTreeNode.ArmorDisplay display =
				EquipmentTreeNode.ArmorDisplay.from(player);
		SkillUnlockRequirement requirement = node.unlockRequirement();
		boolean active = node.isActive(player, display);
		if (active) {
			SkillUnlockRequirement.CheckResult check =
					requirement.canClear(player, node, display);
			if (!check.allowed()) {
				if (!check.reason().getString().isEmpty()) {
					player.displayClientMessage(check.reason(), true);
				}
				return;
			}
			clearGunnerNodeRecursive(player, node);
			requirement.refundCost(player, node);
			TkGunServer.syncGunnerCap(player, false);
			return;
		}
		if (!display.isFullSet()) {
			message(player, node.receiverRequirementKey());
			return;
		}
		SkillUnlockRequirement.CheckResult check =
				requirement.canUnlock(player, node, display);
		if (!check.allowed()) {
			if (!check.reason().getString().isEmpty()) {
				player.displayClientMessage(check.reason(), true);
			}
			return;
		}
		if (!requirement.consumeCost(player, node)) {
			return;
		}
		ArmorUpgradeData.setGunnerSkill(player, skill, true);
		if (skill == ArmorUpgradeData.GunnerSkill.RADAR_PROBE
				|| skill == ArmorUpgradeData.GunnerSkill.LAUNCHER) {
			TkGun.ensureWardenEnergyCore(player);
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.AUTO);
				BackpackUpgradeData.setLauncherSlot(backpack, 1);
			}
		}
		boolean refill = skill == ArmorUpgradeData.GunnerSkill.LAUNCHER
				|| skill == ArmorUpgradeData.GunnerSkill.ROTARY_MAGAZINE
				|| skill == ArmorUpgradeData.GunnerSkill.EFFICIENT_RELOAD;
		TkGunServer.syncGunnerCap(player, refill);
	}

	private void clearGunnerNodeRecursive(ServerPlayer player,
			EquipmentTreeNode node) {
		for (EquipmentTreeNode child : EquipmentTreeNode.values()) {
			if (child.category() == EquipmentTreeNode.Category.GUNNER
					&& child.parent() == node
					&& child.usesGunnerSkillTree()) {
				clearGunnerNodeRecursive(player, child);
			}
		}
		ArmorUpgradeData.GunnerSkill skill = node.gunnerSkill();
		if (skill == null) {
			return;
		}
		ArmorUpgradeData.setGunnerSkill(player, skill, false);
		if (skill == ArmorUpgradeData.GunnerSkill.RADAR_PROBE) {
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()
					&& BackpackUpgradeData.launcherType(backpack)
							== BackpackUpgradeData.LauncherType.AUTO) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.NONE);
				BackpackUpgradeData.setLauncherSlot(backpack, -1);
			}
		}
	}

	private void handleHeraldSkill(ServerPlayer player,
			EquipmentTreeNode node) {
		ArmorUpgradeData.HeraldSkill skill = node.heraldSkill();
		if (skill == null) {
			return;
		}
		EquipmentTreeNode.ArmorDisplay display =
				EquipmentTreeNode.ArmorDisplay.from(player);
		boolean active = node.isActive(player, display);
		// Clicking Dispatch Fortress while holding a heavy cannon on the cursor
		// binds that cannon directly to the Herald undersuit (works in Survival too).
		if (skill == ArmorUpgradeData.HeraldSkill.DISPATCH_FORTRESS
				&& FortressCapsuleBindingData.isFortressGun(getCarried())) {
			if (!active) {
				message(player,
						"message.mechaniciancombat.equipment_tree.herald_fortress_unlock_first");
				return;
			}
			ItemStack carrier = BackpackPlatform.stack(player);
			if (!carrier.isEmpty() && FortressCapsuleBindingData
					.bindGunToCarrier(player, carrier, getCarried())) {
				ArmorEquipmentTransaction.begin(player);
				try {
					player.setItemSlot(EquipmentSlot.HEAD, carrier.copy());
				} finally {
					ArmorEquipmentTransaction.end(player);
				}
			}
			return;
		}
		SkillUnlockRequirement requirement = node.unlockRequirement();
		if (active) {
			SkillUnlockRequirement.CheckResult check =
					requirement.canClear(player, node, display);
			if (!check.allowed()) {
				if (!check.reason().getString().isEmpty()) {
					player.displayClientMessage(check.reason(), true);
				}
				return;
			}
			clearHeraldNodeRecursive(player, node);
			requirement.refundCost(player, node);
			TkGunServer.syncHeraldState(player);
			return;
		}
		if (!display.isFullSet()) {
			message(player, node.receiverRequirementKey());
			return;
		}
		SkillUnlockRequirement.CheckResult check =
				requirement.canUnlock(player, node, display);
		if (!check.allowed()) {
			if (!check.reason().getString().isEmpty()) {
				player.displayClientMessage(check.reason(), true);
			}
			return;
		}
		if (!requirement.consumeCost(player, node)) {
			return;
		}
		ArmorUpgradeData.setHeraldSkill(player, skill, true);
		if (skill == ArmorUpgradeData.HeraldSkill.SUMMON_ANTENNA
				|| skill == ArmorUpgradeData.HeraldSkill.DISPATCH_GOLEM
				|| skill == ArmorUpgradeData.HeraldSkill.DISPATCH_FORTRESS) {
			TkGun.ensureWardenEnergyCore(player);
			ItemStack backpack = BackpackPlatform.stack(player);
			if (!backpack.isEmpty()) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.SUMMON_ANTENNA);
				BackpackUpgradeData.setLauncherSlot(backpack, 1);
				if (skill == ArmorUpgradeData.HeraldSkill.DISPATCH_GOLEM) {
					BackpackUpgradeData.setGolemCapsule(backpack, true);
					BackpackUpgradeData.setGolemCapsuleSlot(backpack, 3);
					if (ArmorUpgradeData.heraldSelectedSummon(backpack).isEmpty()) {
						ArmorUpgradeData.setHeraldSelectedSummon(
								player, ArmorUpgradeData.HERALD_SUMMON_GOLEM);
					}
				} else if (skill == ArmorUpgradeData.HeraldSkill.DISPATCH_FORTRESS) {
					BackpackUpgradeData.setFortressCapsule(backpack, true);
					BackpackUpgradeData.setFortressCapsuleSlot(backpack, 3);
					if (ArmorUpgradeData.heraldSelectedSummon(backpack).isEmpty()) {
						ArmorUpgradeData.setHeraldSelectedSummon(
								player, ArmorUpgradeData.HERALD_SUMMON_FORTRESS);
					}
				}
			}
		}
		TkGunServer.syncHeraldState(player);
	}

	private void clearHeraldNodeRecursive(ServerPlayer player,
			EquipmentTreeNode node) {
		for (EquipmentTreeNode child : EquipmentTreeNode.values()) {
			if (child.category() == EquipmentTreeNode.Category.HERALD
					&& child.parent() == node
					&& child.usesHeraldSkillTree()) {
				clearHeraldNodeRecursive(player, child);
			}
		}
		ArmorUpgradeData.HeraldSkill skill = node.heraldSkill();
		if (skill == null) {
			return;
		}
		ArmorUpgradeData.setHeraldSkill(player, skill, false);
		ItemStack backpack = BackpackPlatform.stack(player);
		if (backpack.isEmpty()) {
			return;
		}
		if (skill == ArmorUpgradeData.HeraldSkill.DISPATCH_GOLEM) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
		} else if (skill == ArmorUpgradeData.HeraldSkill.DISPATCH_FORTRESS) {
			BackpackUpgradeData.setFortressCapsule(backpack, false);
			BackpackUpgradeData.setFortressCapsuleSlot(backpack, -1);
		} else if (skill == ArmorUpgradeData.HeraldSkill.SUMMON_ANTENNA) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
			BackpackUpgradeData.setFortressCapsule(backpack, false);
			BackpackUpgradeData.setFortressCapsuleSlot(backpack, -1);
			if (BackpackUpgradeData.launcherType(backpack)
					== BackpackUpgradeData.LauncherType.SUMMON_ANTENNA) {
				BackpackUpgradeData.setLauncherType(
						backpack, BackpackUpgradeData.LauncherType.NONE);
				BackpackUpgradeData.setLauncherSlot(backpack, -1);
			}
		}
	}

	private void toggleArmor(ServerPlayer player,
			EquipmentTreeNode node, ArmorPartItem.Kind kind) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.armor_missing");
			return;
		}
		if (!SuitProfessionRegistry.resolve(player).supportsArmorPart(kind)) {
			return;
		}
		if (ArmorUpgradeData.hasSuitPart(player, kind)) {
			if (kind == ArmorPartItem.Kind.C1) {
				removeArmorPart(player, ArmorPartItem.Kind.C2);
				ItemStack backpack = BackpackPlatform.stack(player);
				if (BackpackUpgradeData.launcherType(backpack)
						== BackpackUpgradeData.LauncherType.BATTLE_BANNER) {
					returnLauncherTree(player, backpack);
				}
			}
			if (kind == ArmorPartItem.Kind.C3) {
				removeArmorPart(player, ArmorPartItem.Kind.T1);
			}
			removeArmorPart(player, kind);
			return;
		}
		if (kind == ArmorPartItem.Kind.F1
				&& BackpackUpgradeData.launcherType(
						BackpackPlatform.stack(player))
						!= BackpackUpgradeData.LauncherType.JUMP_THRUSTER) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.STRIDER_LEG_BUFFER.displayName());
			return;
		}
		if (kind == ArmorPartItem.Kind.C2
				&& !ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.C1)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.WARDEN_TOTEM.displayName());
			return;
		}
		if (kind == ArmorPartItem.Kind.T1
				&& !ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.C3)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.BINDER_CHAIN.displayName());
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getHoverName());
			return;
		}
		ArmorUpgradeData.setSuitStoredPart(player, kind, consumed);
	}

	private void removeArmorPart(ServerPlayer player,
			ArmorPartItem.Kind kind) {
		if (!ArmorUpgradeData.hasSuitPart(player, kind)) {
			return;
		}
		ItemStack removed = ArmorUpgradeData.suitStoredPart(player, kind);
		if (removed.isEmpty()) {
			ResourceLocation id = ResourceLocation.tryParse("tkgun:"
					+ switch (kind) {
						case C1 -> "undying_totem";
						case C2 -> "pauldorn_left";
						case C3 -> "soul_chain";
						case T1 -> "soul_anchor";
						case F1 -> "boot_thruster";
						default -> "";
					});
			removed = id == null ? ItemStack.EMPTY
					: new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id));
		}
		ArmorUpgradeData.setSuitStoredPart(
				player, kind, ItemStack.EMPTY);
		returnStack(player, removed);
	}

	private void toggleBackpackRoot(ServerPlayer player,
			EquipmentTreeNode node, boolean active) {
		ItemStack backpack = BackpackPlatform.stack(player);
		if (!BackpackUpgradeData.isCarrier(backpack)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.backpack_missing");
			return;
		}
		if (active) {
			returnLauncherTree(player, backpack);
			BackpackUpgradeData.setCore(backpack, false);
			BackpackUpgradeData.setCoreSlot(backpack, -1);
			returnStack(player, node.iconStack());
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getHoverName());
			return;
		}
		BackpackUpgradeData.setCore(backpack, true);
		BackpackUpgradeData.setCoreSlot(backpack, 0);
	}

	private void toggleLauncher(ServerPlayer player,
			EquipmentTreeNode node,
			BackpackUpgradeData.LauncherType type, boolean active) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			message(player, node.receiverRequirementKey());
			return;
		}
		ItemStack backpack = BackpackPlatform.stack(player);
		if (!SuitProfessionRegistry.supportsLauncher(backpack, type)) {
			return;
		}
		if (!BackpackUpgradeData.hasCore(backpack)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.WARDEN_CORE.displayName());
			return;
		}
		if (active) {
			returnLauncherTree(player, backpack);
			return;
		}
		if (node == EquipmentTreeNode.WARDEN_BANNER
				&& !ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.C1)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					EquipmentTreeNode.WARDEN_TOTEM.displayName());
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.displayName());
			return;
		}
		returnLauncherTree(player, backpack);
		BackpackUpgradeData.setLauncherType(backpack, type);
		BackpackUpgradeData.setLauncherSlot(backpack, 1);
	}

	private void toggleCapsule(ServerPlayer player,
			EquipmentTreeNode node, boolean active) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			message(player, node.receiverRequirementKey());
			return;
		}
		ItemStack backpack = BackpackPlatform.stack(player);
		if (!SuitProfessionRegistry.supportsGolemCapsule(backpack)) {
			return;
		}
		if (active) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
			returnStack(player, node.iconStack());
			return;
		}
		if (BackpackUpgradeData.launcherType(backpack)
				!= BackpackUpgradeData.LauncherType.SUMMON_ANTENNA) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.HERALD_ANTENNA.displayName());
			return;
		}
		if (BackpackUpgradeData.hasFortressCapsule(backpack)) {
			returnFortressCapsule(player, backpack);
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.displayName());
			return;
		}
		BackpackUpgradeData.setGolemCapsule(backpack, true);
		BackpackUpgradeData.setGolemCapsuleSlot(backpack, 3);
	}

	private void toggleFortressCapsule(ServerPlayer player,
			EquipmentTreeNode node, boolean active) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			message(player, node.receiverRequirementKey());
			return;
		}
		ItemStack backpack = BackpackPlatform.stack(player);
		if (!SuitProfessionRegistry.supportsFortressCapsule(backpack)) {
			return;
		}
		if (active) {
			returnFortressCapsule(player, backpack);
			return;
		}
		if (BackpackUpgradeData.launcherType(backpack)
				!= BackpackUpgradeData.LauncherType.SUMMON_ANTENNA) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.HERALD_ANTENNA.displayName());
			return;
		}
		if (BackpackUpgradeData.hasGolemCapsule(backpack)) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
			returnStack(player, EquipmentTreeNode.HERALD_GOLEM.iconStack());
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.displayName());
			return;
		}
		BackpackUpgradeData.setFortressCapsule(backpack, true);
		BackpackUpgradeData.setFortressCapsuleSlot(backpack, 3);
		BackpackUpgradeData.setFortressCapsuleBinding(backpack,
				FortressCapsuleBindingData.capsuleGunUuid(consumed),
				FortressCapsuleBindingData.capsuleCode(consumed),
				FortressCapsuleBindingData.capsuleVariant(consumed));
	}

	private void toggleMissileBox(ServerPlayer player,
			EquipmentTreeNode node, boolean active) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			message(player, node.receiverRequirementKey());
			return;
		}
		ItemStack backpack = BackpackPlatform.stack(player);
		if (!SuitProfessionRegistry.supportsMissileBox(backpack)) {
			return;
		}
		if (active) {
			BackpackUpgradeData.setMissileBox(backpack, false);
			BackpackUpgradeData.setMissileBoxSlot(backpack, -1);
			returnStack(player, node.iconStack());
			return;
		}
		if (BackpackUpgradeData.launcherType(backpack)
				!= BackpackUpgradeData.LauncherType.JUMP_THRUSTER) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() != null
							? node.parent().displayName()
							: EquipmentTreeNode.STRIDER_LEG_BUFFER.displayName());
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.displayName());
			return;
		}
		BackpackUpgradeData.setMissileBox(backpack, true);
		BackpackUpgradeData.setMissileBoxSlot(backpack, 3);
	}

	private void returnLauncherTree(ServerPlayer player,
			ItemStack backpack) {
		if (BackpackUpgradeData.hasMissileBox(backpack)) {
			BackpackUpgradeData.setMissileBox(backpack, false);
			BackpackUpgradeData.setMissileBoxSlot(backpack, -1);
			if (!SuitProfessionRegistry.isStrider(backpack)) {
				returnStack(player, new ItemStack(TkGunServer.MISSILE_BOX));
			}
		}
		if (BackpackUpgradeData.hasGolemCapsule(backpack)) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
		}
		if (BackpackUpgradeData.hasFortressCapsule(backpack)) {
			BackpackUpgradeData.setFortressCapsule(backpack, false);
			BackpackUpgradeData.setFortressCapsuleSlot(backpack, -1);
		}
		BackpackUpgradeData.setLauncherType(
				backpack, BackpackUpgradeData.LauncherType.NONE);
		BackpackUpgradeData.setLauncherSlot(backpack, -1);
	}

	private void returnFortressCapsule(ServerPlayer player,
			ItemStack backpack) {
		ItemStack capsule = EquipmentTreeNode.BACKPACK_FORTRESS.iconStack();
		FortressCapsuleBindingData.setCapsuleBinding(capsule,
				BackpackUpgradeData.fortressCapsuleGunUuid(backpack),
				BackpackUpgradeData.fortressCapsuleCode(backpack),
				BackpackUpgradeData.fortressCapsuleVariant(backpack));
		BackpackUpgradeData.setFortressCapsule(backpack, false);
		BackpackUpgradeData.setFortressCapsuleSlot(backpack, -1);
		returnStack(player, capsule);
	}

	private ItemStack consumeOne(ServerPlayer player,
			ItemStack required) {
		if (required.isEmpty()) {
			return ItemStack.EMPTY;
		}
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty() && ItemStack.isSameItem(stack, required)) {
				ItemStack consumed = stack.copyWithCount(1);
				stack.shrink(1);
				if (stack.isEmpty()) {
					inventory.setItem(slot, ItemStack.EMPTY);
				}
				return consumed;
			}
		}
		return ItemStack.EMPTY;
	}

	private void returnStack(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		ItemStack copy = stack.copyWithCount(1);
		if (!player.getInventory().add(copy)) {
			player.drop(copy, false);
		}
	}

	private static void message(ServerPlayer player, String key,
			Object... args) {
		player.displayClientMessage(Component.translatable(key, args), true);
	}

}
