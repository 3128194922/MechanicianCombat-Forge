package com.mechaniciancombat.screen;

import com.mechaniciancombat.TkGunServer;
import com.mechaniciancombat.block.ArmorDressingStationBlockEntity;
import com.mechaniciancombat.block.BackpackWorkstationBinding;
import com.mechaniciancombat.block.BackpackWorkstationStorage;
import com.mechaniciancombat.item.BackpackPartItem;
import com.mechaniciancombat.item.BackpackUpgradeData;
import com.mechaniciancombat.item.CombatBackpackItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;

import java.util.UUID;
import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.Arrays;

/**
 * Persistent backpack component installer.
 *
 * <p>The backpack remains in the right-hand slot. The upper-left component slot
 * accepts only a core, the upper-right accepts one swappable launcher/thruster
 * module, and the lower two slots remain reserved. Closing the screen never
 * returns the backpack to the player.</p>
 */
public final class BackpackModificationTableScreenHandler extends AbstractContainerMenu {
	public static final int BACKPACK_SLOT_X = 152;
	public static final int BACKPACK_SLOT_Y = 66;
	public static final int BACKPACK_SLOT_INDEX =
			BackpackWorkstationStorage.BACKPACK_SLOT;
	public static final int FIRST_PART_SLOT_INDEX = 1;
	public static final int PLAYER_SLOT_START = 5;
	public static final int HOTBAR_SLOT_START = 32;
	public static final int CORE_PART_SLOT = 0;
	public static final int LAUNCHER_PART_SLOT = 1;
	public static final int MISSILE_BOX_PART_SLOT = 3;
	public static final int GOLEM_CAPSULE_PART_SLOT = 3;

	private static final int[][] PART_SLOT_POSITIONS = {
			{8, 30},
			{26, 30},
			{8, 48},
			{26, 48}
	};

	public static final MenuType<BackpackModificationTableScreenHandler> TYPE =
			net.minecraftforge.common.extensions.IForgeMenuType.create(
					(containerId, inventory, data) ->
							new BackpackModificationTableScreenHandler(
									containerId, inventory, data.readBlockPos()));

	private final BlockPos pos;
	private final Container tableInventory;
	private final Container backpackInventory;
	private final Player owner;
	private final ArmorDressingStationBlockEntity station;
	private ItemStack lastBackpack = ItemStack.EMPTY;
	private boolean installing;

	public BackpackModificationTableScreenHandler(
			int containerId,
			Inventory playerInventory,
			BlockPos pos) {
		super(TYPE, containerId);
		this.pos = pos.immutable();
		this.owner = playerInventory.player;
		if (playerInventory.player instanceof ServerPlayer
				&& playerInventory.player.level()
						.getBlockEntity(this.pos)
						instanceof ArmorDressingStationBlockEntity station) {
			this.station = station;
			tableInventory = station.backpackInventory();
			backpackInventory = new EquippedBackpackInventory(
					(ServerPlayer) playerInventory.player, station);
			station.bindBackpackOwner(playerInventory.player.getUUID());
			bindExistingBackpack((ServerPlayer) playerInventory.player,
					station);
			migrateStoredBackpack((ServerPlayer) playerInventory.player,
					station);
		} else {
			this.station = null;
			tableInventory = new SimpleContainer(
					BackpackWorkstationStorage.SIZE);
			backpackInventory = new SimpleContainer(1);
		}

		addSlot(new Slot(backpackInventory,
				BackpackWorkstationStorage.BACKPACK_SLOT,
				BACKPACK_SLOT_X, BACKPACK_SLOT_Y) {
			@Override
			public boolean mayPlace(ItemStack stack) {
				return stack.getItem() instanceof CombatBackpackItem
						&& BackpackWorkstationBinding.equipped(owner)
								.isEmpty();
			}
		});
		for (int index = 0; index < PART_SLOT_POSITIONS.length; index++) {
			int slotIndex = BackpackWorkstationStorage.PART_SLOT_START
					+ index;
			int[] position = PART_SLOT_POSITIONS[index];
			int fixedIndex = index;
			addSlot(new Slot(tableInventory, slotIndex, position[0], position[1]) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return stack.getItem() instanceof BackpackPartItem part
								&& acceptsPart(fixedIndex, part.kind())
								&& upgradeSlotAccepts(fixedIndex, part.kind());
				}
			});
		}
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(playerInventory, column + row * 9 + 9,
						8 + column * 18, 84 + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			addSlot(new Slot(playerInventory, column, 8 + column * 18, 142));
		}
		syncTableState();
		normalizeFixedPartSlots();
	}

	private BackpackModificationTableScreenHandler(
			int containerId, Inventory playerInventory) {
		this(containerId, playerInventory, BlockPos.ZERO);
	}

	@Override
	public MenuType<?> getType() {
		return TYPE;
	}

	public BlockPos pos() {
		return pos;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		if (slotIndex < 0 || slotIndex >= slots.size()) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		ItemStack original = slot.getItem();
		ItemStack copy = original.copy();
		boolean moved = false;
		if (slotIndex < PLAYER_SLOT_START) {
			moved = moveItemStackTo(
					original,
					PLAYER_SLOT_START,
					slots.size(),
					true);
		} else if (original.getItem() instanceof CombatBackpackItem) {
			moved = moveItemStackTo(
					original,
					BackpackWorkstationStorage.BACKPACK_SLOT,
					BackpackWorkstationStorage.BACKPACK_SLOT + 1,
					true);
		} else if (original.getItem() instanceof BackpackPartItem) {
			BackpackPartItem.Kind kind =
					((BackpackPartItem) original.getItem()).kind();
			int target = BackpackWorkstationStorage.PART_SLOT_START
					+ fixedSlot(kind);
			moved = moveItemStackTo(original, target, target + 1, true);
		} else if (slotIndex < HOTBAR_SLOT_START) {
			moved = moveItemStackTo(original, HOTBAR_SLOT_START, slots.size(), true);
		} else {
			moved = moveItemStackTo(original, PLAYER_SLOT_START, HOTBAR_SLOT_START, true);
		}
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (original.isEmpty()) {
			slot.set(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		syncTableState();
		return copy;
	}

	@Override
	public void clicked(
			int slotIndex,
			int button,
			ClickType actionType,
			Player player) {
		if (station != null
				&& owner instanceof ServerPlayer
				&& slotIndex == BACKPACK_SLOT_INDEX
				&& actionType == ClickType.PICKUP
				&& button == 0
				&& getCarried().getItem() instanceof CombatBackpackItem
				&& slots.get(slotIndex).hasItem()) {
			replaceEquippedBackpackFromCursor();
			return;
		}
		super.clicked(slotIndex, button, actionType, player);
		syncTableState();
	}

	private void replaceEquippedBackpackFromCursor() {
		ItemStack incoming = getCarried().copyWithCount(1);
		ItemStack outgoing = slots.get(BACKPACK_SLOT_INDEX)
				.getItem().copyWithCount(1);
		installing = true;
		try {
			backpackInventory.setItem(
					BackpackWorkstationStorage.BACKPACK_SLOT, incoming);
			ItemStack installed = backpackInventory.getItem(
					BackpackWorkstationStorage.BACKPACK_SLOT);
			if (!ItemStack.matches(installed, incoming)) {
				return;
			}
			setCarried(outgoing);
			populatePartSlotsFromInstalled(installed);
			lastBackpack = installed.copy();
			tableInventory.setChanged();
		} finally {
			installing = false;
		}
		broadcastChanges();
	}

	private void populatePartSlotsFromInstalled(ItemStack backpack) {
		for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
				slot < BackpackWorkstationStorage.SIZE; slot++) {
			tableInventory.setItem(slot, ItemStack.EMPTY);
		}
		if (BackpackUpgradeData.hasCore(backpack)) {
			tableInventory.setItem(
					BackpackWorkstationStorage.PART_SLOT_START
							+ CORE_PART_SLOT,
					newPart(BackpackPartItem.Kind.CORE));
		}
		if (BackpackUpgradeData.hasLauncher(backpack)) {
			tableInventory.setItem(
					BackpackWorkstationStorage.PART_SLOT_START
							+ LAUNCHER_PART_SLOT,
					ItemStack.EMPTY);
		}
	}

	@Override
	public void slotsChanged(Container inventory) {
		super.slotsChanged(inventory);
		syncTableState();
	}

	private void syncTableState() {
		if (installing || !(owner instanceof ServerPlayer)) {
			return;
		}
		ItemStack backpack = backpackInventory.getItem(
				BackpackWorkstationStorage.BACKPACK_SLOT);
		if (!(backpack.getItem() instanceof CombatBackpackItem)) {
			if (!lastBackpack.isEmpty()) {
				stowInstalledPart(lastBackpack, BackpackPartItem.Kind.CORE);
					stowInstalledLauncher(lastBackpack);
					stowInstalledMissileBox(lastBackpack);
					stowInstalledGolemCapsule(lastBackpack);
					stowInstalledFortressCapsule(lastBackpack);
				tableInventory.setChanged();
				broadcastChanges();
			}
			lastBackpack = ItemStack.EMPTY;
			return;
		}
		installing = true;
		try {
			boolean replaced = !ItemStack.matches(backpack, lastBackpack);
			boolean preserveCore = false;
			boolean preserveLauncher = false;
				boolean preserveMissileBox = false;
				boolean preserveGolemCapsule = false;
				boolean preserveFortressCapsule = false;
			if (replaced) {
				if (BackpackUpgradeData.hasCore(backpack)
						&& !hasPart(BackpackPartItem.Kind.CORE)) {
					if (insertPart(
							BackpackPartItem.Kind.CORE)) {
						preserveCore = false;
					} else {
						preserveCore = true;
					}
				}
				if (BackpackUpgradeData.hasLauncher(backpack)
						&& !hasLauncherPart()) {
					BackpackUpgradeData.LauncherType existingLauncher =
							BackpackUpgradeData.launcherType(backpack);
					if (isSkillTreeRetiredLauncher(existingLauncher)) {
						preserveLauncher = false;
					} else if (insertLauncherPart(existingLauncher)) {
						preserveLauncher = false;
					} else {
						preserveLauncher = true;
					}
				}
					if (BackpackUpgradeData.hasMissileBox(backpack)) {
						// Retired module: clear legacy flag without minting items.
						preserveMissileBox = false;
					}
					if (BackpackUpgradeData.hasGolemCapsule(backpack)
							&& !hasGolemCapsulePart()) {
						if (insertPart(BackpackPartItem.Kind.GOLEM_CAPSULE)) {
							preserveGolemCapsule = false;
						} else {
							preserveGolemCapsule = true;
						}
					}
					if (BackpackUpgradeData.hasFortressCapsule(backpack)
							&& !hasFortressCapsulePart()) {
						if (insertPart(BackpackPartItem.Kind.FORTRESS_CAPSULE)) {
							ItemStack restored = fortressCapsulePartStack();
							com.mechaniciancombat.item.FortressCapsuleBindingData.setCapsuleBinding(
									restored,
									BackpackUpgradeData.fortressCapsuleGunUuid(backpack),
									BackpackUpgradeData.fortressCapsuleCode(backpack),
									BackpackUpgradeData.fortressCapsuleVariant(backpack));
							preserveFortressCapsule = false;
						} else {
							preserveFortressCapsule = true;
						}
					}
			}
			int coreSlot = partSlot(BackpackPartItem.Kind.CORE);
			ItemStack launcherPart = launcherPartStack();
			BackpackUpgradeData.LauncherType launcherType =
					launcherPart.isEmpty() && preserveLauncher
							? BackpackUpgradeData.launcherType(backpack)
							: launcherType(launcherPart);
			boolean core = coreSlot >= 0 || preserveCore;
			boolean launcher = core
					&& (!launcherPart.isEmpty() || preserveLauncher);
				boolean missileBox = launcher
						&& launcherType == BackpackUpgradeData.LauncherType.JUMP_THRUSTER
						&& (!missileBoxPartStack().isEmpty() || preserveMissileBox);
				boolean golemCapsule = launcher
						&& launcherType == BackpackUpgradeData.LauncherType.SUMMON_ANTENNA
						&& (!golemCapsulePartStack().isEmpty()
								|| preserveGolemCapsule);
				boolean fortressCapsule = launcher
						&& launcherType == BackpackUpgradeData.LauncherType.SUMMON_ANTENNA
						&& !golemCapsule
						&& (!fortressCapsulePartStack().isEmpty()
								|| preserveFortressCapsule);
			BackpackUpgradeData.setCore(backpack, core);
			BackpackUpgradeData.setLauncherType(backpack,
					launcher ? launcherType : BackpackUpgradeData.LauncherType.NONE);
			BackpackUpgradeData.setCoreSlot(
					backpack,
					coreSlot >= 0 ? coreSlot
							: (preserveCore ? BackpackUpgradeData.coreSlot(backpack) : -1));
			BackpackUpgradeData.setLauncherSlot(
					backpack,
					launcher ? LAUNCHER_PART_SLOT
							: (preserveLauncher ? BackpackUpgradeData.launcherSlot(backpack) : -1));
				BackpackUpgradeData.setMissileBox(backpack, missileBox);
				BackpackUpgradeData.setMissileBoxSlot(
						backpack, missileBox ? MISSILE_BOX_PART_SLOT : -1);
				BackpackUpgradeData.setGolemCapsule(backpack, golemCapsule);
				BackpackUpgradeData.setGolemCapsuleSlot(
						backpack, golemCapsule ? GOLEM_CAPSULE_PART_SLOT : -1);
				BackpackUpgradeData.setFortressCapsule(backpack, fortressCapsule);
				BackpackUpgradeData.setFortressCapsuleSlot(
						backpack, fortressCapsule ? GOLEM_CAPSULE_PART_SLOT : -1);
				if (fortressCapsule) {
					ItemStack capsuleStack = fortressCapsulePartStack();
					if (!capsuleStack.isEmpty()) {
						BackpackUpgradeData.setFortressCapsuleBinding(
								backpack,
								com.mechaniciancombat.item.FortressCapsuleBindingData
										.capsuleGunUuid(capsuleStack),
								com.mechaniciancombat.item.FortressCapsuleBindingData
										.capsuleCode(capsuleStack),
								com.mechaniciancombat.item.FortressCapsuleBindingData
										.capsuleVariant(capsuleStack));
					}
				}
			boolean backpackChanged = !ItemStack.matches(
					backpack, lastBackpack);
			if (backpackChanged) {
				backpackInventory.setItem(
						BackpackWorkstationStorage.BACKPACK_SLOT, backpack);
			}
			lastBackpack = backpack.copy();
			tableInventory.setChanged();
		} finally {
			installing = false;
		}
		broadcastChanges();
	}

	private void bindExistingBackpack(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		ItemStack backpack = BackpackWorkstationBinding.equipped(player);
		if (backpack.isEmpty()) {
			return;
		}
		UUID binding = BackpackUpgradeData.workstationBinding(backpack);
		if (binding == null) {
			binding = UUID.randomUUID();
			BackpackUpgradeData.setWorkstationBinding(backpack, binding);
			BackpackWorkstationBinding.update(player, backpack);
		}
		station.markBackpackEquipped(player.getUUID(), binding);
	}

	private void migrateStoredBackpack(ServerPlayer player,
			ArmorDressingStationBlockEntity station) {
		ItemStack stored = station.backpackInventory().getItem(
				BackpackWorkstationStorage.BACKPACK_SLOT);
		if (stored.isEmpty()) {
			return;
		}
		ItemStack equipped = BackpackWorkstationBinding.equipped(player);
		if (equipped.isEmpty() && stored.getItem()
				instanceof CombatBackpackItem) {
			UUID binding = UUID.randomUUID();
			if (BackpackWorkstationBinding.equip(player, stored, binding)) {
				station.markBackpackEquipped(player.getUUID(), binding);
				station.backpackInventory().setItem(
						BackpackWorkstationStorage.BACKPACK_SLOT,
						ItemStack.EMPTY);
				return;
			}
		}
		player.getInventory().placeItemBackInInventory(stored.copy());
		station.backpackInventory().setItem(
				BackpackWorkstationStorage.BACKPACK_SLOT, ItemStack.EMPTY);
	}

	private final class EquippedBackpackInventory
			extends SimpleContainer {
		private final ServerPlayer player;
		private final ArmorDressingStationBlockEntity workstation;

		private EquippedBackpackInventory(ServerPlayer player,
				ArmorDressingStationBlockEntity workstation) {
			super(1);
			this.player = player;
			this.workstation = workstation;
		}

		@Override
		public int getContainerSize() {
			return 1;
		}

		@Override
		public ItemStack getItem(int slot) {
			return slot == 0
					? BackpackWorkstationBinding.equipped(player)
					: ItemStack.EMPTY;
		}

		@Override
		public boolean isEmpty() {
			return BackpackWorkstationBinding.equipped(player).isEmpty();
		}

		@Override
		public ItemStack removeItem(int slot, int amount) {
			if (slot != 0 || amount <= 0) {
				return ItemStack.EMPTY;
			}
			ItemStack removed = BackpackWorkstationBinding.remove(player);
			if (!removed.isEmpty()) {
				workstation.clearBackpackBinding();
				broadcastChanges();
			}
			return removed;
		}

		@Override
		public void setItem(int slot, ItemStack stack) {
			if (slot != 0) {
				return;
			}
			ItemStack current = BackpackWorkstationBinding.equipped(player);
			if (stack.isEmpty()) {
				if (!current.isEmpty()) {
					BackpackWorkstationBinding.remove(player);
					workstation.clearBackpackBinding();
					broadcastChanges();
				}
				return;
			}
			if (!(stack.getItem() instanceof CombatBackpackItem)) {
				return;
			}
			UUID binding = BackpackUpgradeData.workstationBinding(stack);
			if (binding == null) {
				binding = current.isEmpty()
						? UUID.randomUUID()
						: BackpackUpgradeData.workstationBinding(current);
			}
			if (binding == null) {
				binding = UUID.randomUUID();
			}
			BackpackUpgradeData.setWorkstationBinding(stack, binding);
			boolean changed = current.isEmpty()
					? BackpackWorkstationBinding.equip(player, stack,
							binding)
					: BackpackWorkstationBinding.update(player, stack);
			if (changed) {
				workstation.markBackpackEquipped(player.getUUID(), binding);
				broadcastChanges();
			}
		}

		@Override
		public void setChanged() {
			workstation.setChanged();
		}
	}

	private void stowInstalledLauncher(ItemStack backpack) {
		if (!BackpackUpgradeData.hasLauncher(backpack)) {
			return;
		}
		for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
				slot < BackpackWorkstationStorage.SIZE; slot++) {
			ItemStack stack = tableInventory.getItem(slot);
			if (stack.getItem() instanceof BackpackPartItem part && part.isLauncherKind()) {
				removeOne(tableInventory, slot, stack);
				return;
			}
		}
	}

	private void stowInstalledMissileBox(ItemStack backpack) {
		if (!BackpackUpgradeData.hasMissileBox(backpack)) {
			return;
		}
		for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
				slot < BackpackWorkstationStorage.SIZE; slot++) {
			ItemStack stack = tableInventory.getItem(slot);
			if (stack.getItem() instanceof BackpackPartItem part
					&& part.kind() == BackpackPartItem.Kind.MISSILE_BOX) {
				removeOne(tableInventory, slot, stack);
				return;
			}
		}
	}

	private void stowInstalledGolemCapsule(ItemStack backpack) {
		if (!BackpackUpgradeData.hasGolemCapsule(backpack)) {
			return;
		}
		for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
				slot < BackpackWorkstationStorage.SIZE; slot++) {
			ItemStack stack = tableInventory.getItem(slot);
			if (stack.getItem() instanceof BackpackPartItem part
					&& part.kind() == BackpackPartItem.Kind.GOLEM_CAPSULE) {
				removeOne(tableInventory, slot, stack);
				return;
			}
		}
	}

	private void stowInstalledFortressCapsule(ItemStack backpack) {
		if (!BackpackUpgradeData.hasFortressCapsule(backpack)) {
			return;
		}
		for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
				slot < BackpackWorkstationStorage.SIZE; slot++) {
			ItemStack stack = tableInventory.getItem(slot);
			if (stack.getItem() instanceof BackpackPartItem part
					&& part.kind() == BackpackPartItem.Kind.FORTRESS_CAPSULE) {
				removeOne(tableInventory, slot, stack);
				return;
			}
		}
	}

	private void stowInstalledPart(ItemStack backpack, BackpackPartItem.Kind kind) {
		boolean installed = kind == BackpackPartItem.Kind.CORE
				? BackpackUpgradeData.hasCore(backpack)
				: BackpackUpgradeData.hasLauncher(backpack);
		if (!installed) {
			return;
		}
		for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
				slot < BackpackWorkstationStorage.SIZE;
				slot++) {
			ItemStack stack = tableInventory.getItem(slot);
			if (stack.getItem() instanceof BackpackPartItem part
					&& part.kind() == kind) {
				removeOne(tableInventory, slot, stack);
				return;
			}
		}
	}

	private void removeOne(Container inventory, int slot, ItemStack stack) {
		stack.shrink(1);
		if (stack.isEmpty()) {
			inventory.setItem(slot, ItemStack.EMPTY);
		}
	}

	private boolean hasPart(BackpackPartItem.Kind kind) {
		return partSlot(kind) >= 0;
	}

	private boolean hasLauncherPart() {
		return !launcherPartStack().isEmpty();
	}

	private ItemStack launcherPartStack() {
		ItemStack stack = tableInventory.getItem(
				BackpackWorkstationStorage.PART_SLOT_START + LAUNCHER_PART_SLOT);
		return stack.getItem() instanceof BackpackPartItem part && part.isLauncherKind()
				? stack : ItemStack.EMPTY;
	}

	private ItemStack missileBoxPartStack() {
		ItemStack stack = tableInventory.getItem(
				BackpackWorkstationStorage.PART_SLOT_START
						+ MISSILE_BOX_PART_SLOT);
		return stack.getItem() instanceof BackpackPartItem part
				&& part.kind() == BackpackPartItem.Kind.MISSILE_BOX
				? stack : ItemStack.EMPTY;
	}

	private ItemStack golemCapsulePartStack() {
		ItemStack stack = tableInventory.getItem(
				BackpackWorkstationStorage.PART_SLOT_START
						+ GOLEM_CAPSULE_PART_SLOT);
		return stack.getItem() instanceof BackpackPartItem part
				&& part.kind() == BackpackPartItem.Kind.GOLEM_CAPSULE
				? stack : ItemStack.EMPTY;
	}

	private ItemStack fortressCapsulePartStack() {
		ItemStack stack = tableInventory.getItem(
				BackpackWorkstationStorage.PART_SLOT_START
						+ GOLEM_CAPSULE_PART_SLOT);
		return stack.getItem() instanceof BackpackPartItem part
				&& part.kind() == BackpackPartItem.Kind.FORTRESS_CAPSULE
				? stack : ItemStack.EMPTY;
	}

	private boolean hasMissileBoxPart() {
		return !missileBoxPartStack().isEmpty();
	}

	private boolean hasGolemCapsulePart() {
		return !golemCapsulePartStack().isEmpty();
	}

	private boolean hasFortressCapsulePart() {
		return !fortressCapsulePartStack().isEmpty();
	}

	private boolean hasJumpThrusterInstalled() {
		return launcherType(launcherPartStack())
				== BackpackUpgradeData.LauncherType.JUMP_THRUSTER;
	}

	private boolean hasSummonAntennaInstalled() {
		return launcherType(launcherPartStack())
				== BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
	}

	private boolean upgradeSlotAccepts(int slot, BackpackPartItem.Kind kind) {
		if (slot != MISSILE_BOX_PART_SLOT) {
			return true;
		}
		return switch (kind) {
			case MISSILE_BOX -> hasJumpThrusterInstalled();
			case GOLEM_CAPSULE, FORTRESS_CAPSULE -> hasSummonAntennaInstalled();
			default -> false;
		};
	}

	private int partSlot(BackpackPartItem.Kind kind) {
		ItemStack stack = tableInventory.getItem(
				BackpackWorkstationStorage.PART_SLOT_START + fixedSlot(kind));
		return stack.getItem() instanceof BackpackPartItem part && part.kind() == kind
				? fixedSlot(kind) : -1;
	}

	private boolean insertPart(BackpackPartItem.Kind kind) {
		int fixedIndex = BackpackWorkstationStorage.PART_SLOT_START
				+ fixedSlot(kind);
		if (tableInventory.getItem(fixedIndex).isEmpty()) {
			tableInventory.setItem(fixedIndex, newPart(kind));
			return true;
		}
		return false;
	}

	private boolean insertLauncherPart(BackpackUpgradeData.LauncherType type) {
		if (type == BackpackUpgradeData.LauncherType.NONE) {
			return false;
		}
		return insertPart(switch (type) {
			case AUTO -> BackpackPartItem.Kind.AUTO_LAUNCHER;
			case SUMMON_ANTENNA -> BackpackPartItem.Kind.SUMMON_ANTENNA;
			case JUMP_THRUSTER -> BackpackPartItem.Kind.JUMP_THRUSTER;
			case BATTLE_BANNER -> BackpackPartItem.Kind.BATTLE_BANNER;
			default -> BackpackPartItem.Kind.LAUNCHER;
		});
	}

	private void normalizeFixedPartSlots() {
		if (installing || !(owner instanceof ServerPlayer)) {
			return;
		}
		installing = true;
		try {
			ItemStack core = ItemStack.EMPTY;
			ItemStack launcher = ItemStack.EMPTY;
				ItemStack missileBox = ItemStack.EMPTY;
				ItemStack golemCapsule = ItemStack.EMPTY;
			for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
					slot < BackpackWorkstationStorage.SIZE; slot++) {
				ItemStack stack = tableInventory.getItem(slot);
				if (stack.isEmpty()) {
					continue;
				}
				BackpackPartItem.Kind kind = stack.getItem() instanceof BackpackPartItem part
						? part.kind() : null;
				if (kind == BackpackPartItem.Kind.CORE && core.isEmpty()) {
					core = stack.copy();
				} else if ((kind == BackpackPartItem.Kind.LAUNCHER
						|| kind == BackpackPartItem.Kind.AUTO_LAUNCHER
						|| kind == BackpackPartItem.Kind.SUMMON_ANTENNA
						|| kind == BackpackPartItem.Kind.JUMP_THRUSTER
						|| kind == BackpackPartItem.Kind.BATTLE_BANNER)
						&& launcher.isEmpty()) {
					launcher = stack.copy();
					} else if (kind == BackpackPartItem.Kind.MISSILE_BOX
							&& missileBox.isEmpty()) {
						missileBox = stack.copy();
					} else if ((kind == BackpackPartItem.Kind.GOLEM_CAPSULE
							|| kind == BackpackPartItem.Kind.FORTRESS_CAPSULE)
							&& golemCapsule.isEmpty()) {
						golemCapsule = stack.copy();
				} else {
					owner.getInventory().placeItemBackInInventory(stack.copy());
				}
				tableInventory.setItem(slot, ItemStack.EMPTY);
			}
			tableInventory.setItem(
					BackpackWorkstationStorage.PART_SLOT_START + CORE_PART_SLOT,
					core);
			tableInventory.setItem(
					BackpackWorkstationStorage.PART_SLOT_START + LAUNCHER_PART_SLOT,
					launcher);
				tableInventory.setItem(
						BackpackWorkstationStorage.PART_SLOT_START
								+ MISSILE_BOX_PART_SLOT,
						missileBox.isEmpty() ? golemCapsule : missileBox);
			tableInventory.setChanged();
		} finally {
			installing = false;
		}
		broadcastChanges();
	}

	private static int fixedSlot(BackpackPartItem.Kind kind) {
		return switch (kind) {
			case CORE -> CORE_PART_SLOT;
			case MISSILE_BOX -> MISSILE_BOX_PART_SLOT;
			case GOLEM_CAPSULE, FORTRESS_CAPSULE -> GOLEM_CAPSULE_PART_SLOT;
			default -> LAUNCHER_PART_SLOT;
		};
	}

	private static boolean isSkillTreeRetiredLauncher(
			BackpackUpgradeData.LauncherType type) {
		return type == BackpackUpgradeData.LauncherType.JUMP_THRUSTER
				|| type == BackpackUpgradeData.LauncherType.BATTLE_BANNER
				|| type == BackpackUpgradeData.LauncherType.PORTABLE
				|| type == BackpackUpgradeData.LauncherType.AUTO
				|| type == BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
	}

	private static boolean isSkillTreeRetiredKind(
			BackpackPartItem.Kind kind) {
		return kind == BackpackPartItem.Kind.JUMP_THRUSTER
				|| kind == BackpackPartItem.Kind.BATTLE_BANNER
				|| kind == BackpackPartItem.Kind.MISSILE_BOX
				|| kind == BackpackPartItem.Kind.LAUNCHER
				|| kind == BackpackPartItem.Kind.AUTO_LAUNCHER
				|| kind == BackpackPartItem.Kind.SUMMON_ANTENNA
				|| kind == BackpackPartItem.Kind.GOLEM_CAPSULE
				|| kind == BackpackPartItem.Kind.FORTRESS_CAPSULE;
	}

	private static boolean acceptsPart(int slot, BackpackPartItem.Kind kind) {
		if (isSkillTreeRetiredKind(kind)) {
			return false;
		}
		return slot == CORE_PART_SLOT && kind == BackpackPartItem.Kind.CORE;
	}

	private static BackpackUpgradeData.LauncherType launcherType(ItemStack stack) {
		if (!(stack.getItem() instanceof BackpackPartItem part)) {
			return BackpackUpgradeData.LauncherType.NONE;
		}
		return switch (part.kind()) {
			case AUTO_LAUNCHER -> BackpackUpgradeData.LauncherType.AUTO;
			case SUMMON_ANTENNA -> BackpackUpgradeData.LauncherType.SUMMON_ANTENNA;
			case JUMP_THRUSTER -> BackpackUpgradeData.LauncherType.JUMP_THRUSTER;
			case BATTLE_BANNER -> BackpackUpgradeData.LauncherType.BATTLE_BANNER;
			case LAUNCHER -> BackpackUpgradeData.LauncherType.PORTABLE;
			default -> BackpackUpgradeData.LauncherType.NONE;
		};
	}

	private ItemStack newPart(BackpackPartItem.Kind kind) {
		return switch (kind) {
			case CORE -> new ItemStack(TkGunServer.BACKPACK_CORE);
			case LAUNCHER -> new ItemStack(TkGunServer.PORTABLE_LAUNCHER);
			case AUTO_LAUNCHER -> new ItemStack(TkGunServer.AUTO_PORTABLE_LAUNCHER);
			case SUMMON_ANTENNA -> new ItemStack(TkGunServer.SUMMON_ANTENNA);
			case JUMP_THRUSTER -> new ItemStack(TkGunServer.JUMP_BACKPACK_THRUSTER);
			case MISSILE_BOX -> new ItemStack(TkGunServer.MISSILE_BOX);
			case BATTLE_BANNER -> new ItemStack(TkGunServer.WAR_BANNER);
			case GOLEM_CAPSULE ->
					new ItemStack(TkGunServer.GOLEM_DISPATCH_CAPSULE);
			case FORTRESS_CAPSULE ->
					new ItemStack(TkGunServer.FORTRESS_DISPATCH_CAPSULE);
		};
	}

	@Override
	public void removed(Player player) {
		syncTableState();
		if (backpackInventory.getItem(
				BackpackWorkstationStorage.BACKPACK_SLOT).isEmpty()) {
			for (int slot = BackpackWorkstationStorage.PART_SLOT_START;
					slot < BackpackWorkstationStorage.SIZE; slot++) {
				ItemStack stack = tableInventory.getItem(slot);
				if (!stack.isEmpty()) {
					player.getInventory().placeItemBackInInventory(stack.copy());
				}
			}
		}
		tableInventory.clearContent();
		tableInventory.setChanged();
		super.removed(player);
	}

	@Override
	public boolean stillValid(Player player) {
		var state = player.level().getBlockState(pos);
		return com.mechaniciancombat.block.ArmorDressingStationBlock.isStation(state)
				&& player instanceof ServerPlayer serverPlayer
				&& com.mechaniciancombat.block.ArmorDressingStationService
						.isMounted(serverPlayer)
				&& player.distanceToSqr(
						pos.getX() + 0.5D,
						pos.getY() + 0.5D,
						pos.getZ() + 0.5D) <= 64.0D;
	}

}
