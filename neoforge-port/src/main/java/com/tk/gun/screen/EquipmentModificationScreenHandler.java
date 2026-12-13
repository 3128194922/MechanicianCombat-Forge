package com.tk.gun.screen;

import com.tk.gun.ArmorAbilities;
import com.tk.gun.TkGun;
import com.tk.gun.block.ArmorDressingStationBlock;
import com.tk.gun.block.ArmorDressingStationService;
import com.tk.gun.item.ArmorPartItem;
import com.tk.gun.item.ArmorUpgradeData;
import com.tk.gun.item.BackpackUpgradeData;
import com.tk.gun.item.BackpackPlatform;
import com.tk.gun.item.FortressCapsuleBindingData;
import com.tk.gun.item.MechanicianUndersuitItem;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.Arrays;

/** Unified armor/backpack skill-tree handler opened from the dressing station with E. */
public final class EquipmentModificationScreenHandler extends ScreenHandler {
	public static final int ARMOR_SLOT_START = 0;
	public static final int ARMOR_SLOT_COUNT = 3;
	private static final int UNDERSUIT_DISPLAY_INDEX = ARMOR_SLOT_COUNT;
	private static final int BACKPACK_DISPLAY_INDEX = ARMOR_SLOT_COUNT + 1;
	public static final int PLAYER_SLOT_START =
			ARMOR_SLOT_START + ARMOR_SLOT_COUNT + 2;
	public static final int HOTBAR_SLOT_START = PLAYER_SLOT_START + 27;
	private static final int INVENTORY_Y = 120;
	private static final int HOTBAR_Y = 174;
	private static final int[] ARMOR_SLOT_X = {98, 116, 134};
	private static final int ARMOR_SLOT_Y = 80;

	public static final ScreenHandlerType<EquipmentModificationScreenHandler> TYPE =
			createVanillaType();

	private final BlockPos pos;
	private final PlayerEntity owner;
	private final SimpleInventory armorInventory =
			new SimpleInventory(ARMOR_SLOT_COUNT + 2);

	public EquipmentModificationScreenHandler(int syncId,
			PlayerInventory playerInventory, BlockPos pos) {
		super(TYPE, syncId);
		this.pos = pos.toImmutable();
		this.owner = playerInventory.player;
		EquipmentSlot[] armorSlots = {
				EquipmentSlot.CHEST,
				EquipmentSlot.LEGS,
				EquipmentSlot.FEET
		};
		for (int index = 0; index < armorSlots.length; index++) {
			addSlot(new Slot(armorInventory, index,
					ARMOR_SLOT_X[index], ARMOR_SLOT_Y) {
				@Override
				public boolean canInsert(ItemStack stack) {
					return false;
				}

				@Override
				public boolean canTakeItems(PlayerEntity playerEntity) {
					return false;
				}
			});
		}
		addSlot(new Slot(armorInventory, UNDERSUIT_DISPLAY_INDEX,
				-1000, -1000) {
			@Override
			public boolean canInsert(ItemStack stack) {
				return false;
			}

			@Override
			public boolean canTakeItems(PlayerEntity playerEntity) {
				return false;
			}
		});
		addSlot(new Slot(armorInventory, BACKPACK_DISPLAY_INDEX,
				-1016, -1000) {
			@Override
			public boolean canInsert(ItemStack stack) {
				return false;
			}

			@Override
			public boolean canTakeItems(PlayerEntity playerEntity) {
				return false;
			}
		});
		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 9; column++) {
				addSlot(new Slot(playerInventory,
						column + row * 9 + 9,
						8 + column * 18,
						INVENTORY_Y + row * 18));
			}
		}
		for (int column = 0; column < 9; column++) {
			addSlot(new Slot(playerInventory, column,
					8 + column * 18, HOTBAR_Y));
		}
		if (owner instanceof ServerPlayerEntity player) {
			TkGun.ensureWardenEnergyCore(player);
		}
		syncArmorDisplay();
	}

	private EquipmentModificationScreenHandler(int syncId,
			PlayerInventory playerInventory) {
		this(syncId, playerInventory, BlockPos.ORIGIN);
	}

	public BlockPos pos() {
		return pos;
	}

	public ItemStack armorDisplayStack(int index) {
		if (index < 0 || index >= armorInventory.size()) {
			return ItemStack.EMPTY;
		}
		return armorInventory.getStack(index).copy();
	}

	@Override
	public ScreenHandlerType<?> getType() {
		return TYPE;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return player instanceof ServerPlayerEntity serverPlayer
				&& ArmorDressingStationBlock.isStation(
						player.getWorld().getBlockState(pos))
				&& ArmorDressingStationService.isMounted(serverPlayer)
				&& player.squaredDistanceTo(
						pos.getX() + 0.5D, pos.getY() + 0.5D,
						pos.getZ() + 0.5D) <= 64.0D;
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int slotIndex) {
		if (slotIndex < 0 || slotIndex >= slots.size()) {
			return ItemStack.EMPTY;
		}
		if (slotIndex < PLAYER_SLOT_START) {
			return ItemStack.EMPTY;
		}
		Slot slot = slots.get(slotIndex);
		if (!slot.hasStack()) {
			return ItemStack.EMPTY;
		}
		ItemStack original = slot.getStack();
		ItemStack copy = original.copy();
		boolean moved = slotIndex < HOTBAR_SLOT_START
				? insertItem(original, HOTBAR_SLOT_START, slots.size(), true)
				: insertItem(original, PLAYER_SLOT_START, HOTBAR_SLOT_START, true);
		if (!moved) {
			return ItemStack.EMPTY;
		}
		if (original.isEmpty()) {
			slot.setStack(ItemStack.EMPTY);
		} else {
			slot.markDirty();
		}
		return copy;
	}

	@Override
	public void sendContentUpdates() {
		syncArmorDisplay();
		super.sendContentUpdates();
	}

	private void syncArmorDisplay() {
		if (!(owner instanceof ServerPlayerEntity player)) {
			return;
		}
		EquipmentSlot[] armorSlots = {
				EquipmentSlot.CHEST,
				EquipmentSlot.LEGS,
				EquipmentSlot.FEET
		};
		for (int index = 0; index < armorSlots.length; index++) {
			ItemStack equipped = player.getEquippedStack(armorSlots[index]);
			armorInventory.setStack(index,
					equipped.isEmpty() ? ItemStack.EMPTY : equipped.copy());
		}
		ItemStack undersuit = player.getEquippedStack(EquipmentSlot.HEAD);
		armorInventory.setStack(UNDERSUIT_DISPLAY_INDEX,
				undersuit.getItem() instanceof
						com.tk.gun.item.MechanicianUndersuitItem
						? undersuit.copy() : ItemStack.EMPTY);
		ItemStack backpack = BackpackPlatform.stack(player);
		armorInventory.setStack(BACKPACK_DISPLAY_INDEX,
				backpack.isEmpty() ? ItemStack.EMPTY : backpack.copy());
	}

	public void handleNode(ServerPlayerEntity player, String nodeId) {
		EquipmentTreeNode node = EquipmentTreeNode.fromId(nodeId);
		if (node == null || !canUse(player)) {
			return;
		}
		boolean active = node.isActive(player);
		if (!active && !node.parentActive(player)) {
			message(player, "message.mechaniciancombat.equipment_tree.prerequisite",
					node.parent() == null ? Text.empty()
							: node.parent().iconStack().getName());
			return;
		}
		switch (node) {
			case WARDEN_CORE -> TkGun.ensureWardenEnergyCore(player);
			case WARDEN_TOTEM ->
					toggleArmor(player, node, ArmorPartItem.Kind.C1);
			case WARDEN_SHOULDER ->
					toggleArmor(player, node, ArmorPartItem.Kind.C2);
			case WARDEN_BANNER -> toggleLauncher(player, node,
					BackpackUpgradeData.LauncherType.BATTLE_BANNER,
					active);
			case WARDEN_RESERVED -> message(player,
					"message.mechaniciancombat.equipment_tree.reserved");
			case ARMOR_ROOT -> {
				if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
					message(player,
							"message.mechaniciancombat.equipment_tree.armor_missing");
				}
			}
			case ARMOR_TOTEM ->
					toggleArmor(player, node, ArmorPartItem.Kind.C1);
			case ARMOR_SHOULDER ->
					toggleArmor(player, node, ArmorPartItem.Kind.C2);
			case ARMOR_SOUL_CHAIN ->
					toggleArmor(player, node, ArmorPartItem.Kind.C3);
			case ARMOR_SOUL_ANCHOR ->
					toggleArmor(player, node, ArmorPartItem.Kind.T1);
			case BACKPACK_ROOT -> toggleBackpackRoot(player, node, active);
			case BACKPACK_BANNER -> toggleLauncher(player, node,
					BackpackUpgradeData.LauncherType.BATTLE_BANNER, active);
			case BACKPACK_PORTABLE -> toggleLauncher(player, node,
					BackpackUpgradeData.LauncherType.PORTABLE, active);
			case BACKPACK_AUTO -> toggleLauncher(player, node,
					BackpackUpgradeData.LauncherType.AUTO, active);
			case BACKPACK_ANTENNA -> toggleLauncher(player, node,
					BackpackUpgradeData.LauncherType.SUMMON_ANTENNA, active);
			case BACKPACK_JUMP -> toggleLauncher(player, node,
					BackpackUpgradeData.LauncherType.JUMP_THRUSTER, active);
			case BACKPACK_GOLEM -> toggleCapsule(player, node, active);
			case BACKPACK_FORTRESS -> toggleFortressCapsule(player, node, active);
			case BACKPACK_BOOT ->
					toggleArmor(player, node, ArmorPartItem.Kind.F1);
			case BACKPACK_MISSILE -> toggleMissileBox(player, node, active);
		}
		ArmorAbilities.sendSnapshot(player);
		BackpackPlatform.markSuitChanged(player);
		sendContentUpdates();
		syncState();
	}

	private void toggleArmor(ServerPlayerEntity player,
			EquipmentTreeNode node, ArmorPartItem.Kind kind) {
		if (!MechanicianUndersuitItem.isWearingFullSet(player)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.armor_missing");
			return;
		}
		if (ArmorUpgradeData.hasSuitPart(player, kind)) {
			if (kind == ArmorPartItem.Kind.C1) {
				removeArmorPart(player, ArmorPartItem.Kind.C2);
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
					EquipmentTreeNode.BACKPACK_JUMP.iconStack().getName());
			return;
		}
		if (kind == ArmorPartItem.Kind.C2
				&& !ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.C1)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					EquipmentTreeNode.ARMOR_TOTEM.iconStack().getName());
			return;
		}
		if (kind == ArmorPartItem.Kind.T1
				&& !ArmorUpgradeData.hasSuitPart(
						player, ArmorPartItem.Kind.C3)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					EquipmentTreeNode.ARMOR_SOUL_CHAIN.iconStack().getName());
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getName());
			return;
		}
		ArmorUpgradeData.setSuitStoredPart(player, kind, consumed);
	}

	private void removeArmorPart(ServerPlayerEntity player,
			ArmorPartItem.Kind kind) {
		if (!ArmorUpgradeData.hasSuitPart(player, kind)) {
			return;
		}
		ItemStack removed = ArmorUpgradeData.suitStoredPart(player, kind);
		if (removed.isEmpty()) {
			Identifier id = Identifier.tryParse("mechaniciancombat:"
					+ switch (kind) {
						case C1 -> "undying_totem";
						case C2 -> "pauldorn_left";
						case C3 -> "soul_chain";
						case T1 -> "soul_anchor";
						case F1 -> "boot_thruster";
						default -> "";
					});
			removed = id == null ? ItemStack.EMPTY
					: new ItemStack(net.minecraft.registry.Registries.ITEM.get(id));
		}
		ArmorUpgradeData.setSuitStoredPart(
				player, kind, ItemStack.EMPTY);
		returnStack(player, removed);
	}

	private void toggleBackpackRoot(ServerPlayerEntity player,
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
					node.iconStack().getName());
			return;
		}
		BackpackUpgradeData.setCore(backpack, true);
		BackpackUpgradeData.setCoreSlot(backpack, 0);
	}

	private void toggleLauncher(ServerPlayerEntity player,
			EquipmentTreeNode node,
			BackpackUpgradeData.LauncherType type, boolean active) {
		ItemStack backpack = BackpackPlatform.stack(player);
		if (!BackpackUpgradeData.hasCore(backpack)) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					EquipmentTreeNode.BACKPACK_ROOT.iconStack().getName());
			return;
		}
		if (active) {
			returnLauncherTree(player, backpack);
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getName());
			return;
		}
		returnLauncherTree(player, backpack);
		BackpackUpgradeData.setLauncherType(backpack, type);
		BackpackUpgradeData.setLauncherSlot(backpack, 1);
	}

	private void toggleCapsule(ServerPlayerEntity player,
			EquipmentTreeNode node, boolean active) {
		ItemStack backpack = BackpackPlatform.stack(player);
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
					EquipmentTreeNode.BACKPACK_ANTENNA.iconStack().getName());
			return;
		}
		if (BackpackUpgradeData.hasFortressCapsule(backpack)) {
			returnFortressCapsule(player, backpack);
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getName());
			return;
		}
		BackpackUpgradeData.setGolemCapsule(backpack, true);
		BackpackUpgradeData.setGolemCapsuleSlot(backpack, 3);
	}

	private void toggleFortressCapsule(ServerPlayerEntity player,
			EquipmentTreeNode node, boolean active) {
		ItemStack backpack = BackpackPlatform.stack(player);
		if (active) {
			returnFortressCapsule(player, backpack);
			return;
		}
		if (BackpackUpgradeData.launcherType(backpack)
				!= BackpackUpgradeData.LauncherType.SUMMON_ANTENNA) {
			message(player,
					"message.mechaniciancombat.equipment_tree.prerequisite",
					EquipmentTreeNode.BACKPACK_ANTENNA.iconStack().getName());
			return;
		}
		if (BackpackUpgradeData.hasGolemCapsule(backpack)) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
			returnStack(player, EquipmentTreeNode.BACKPACK_GOLEM.iconStack());
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getName());
			return;
		}
		BackpackUpgradeData.setFortressCapsule(backpack, true);
		BackpackUpgradeData.setFortressCapsuleSlot(backpack, 3);
		BackpackUpgradeData.setFortressCapsuleBinding(backpack,
				FortressCapsuleBindingData.capsuleGunUuid(consumed),
				FortressCapsuleBindingData.capsuleCode(consumed),
				FortressCapsuleBindingData.capsuleVariant(consumed));
	}

	private void toggleMissileBox(ServerPlayerEntity player,
			EquipmentTreeNode node, boolean active) {
		ItemStack backpack = BackpackPlatform.stack(player);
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
					EquipmentTreeNode.BACKPACK_JUMP.iconStack().getName());
			return;
		}
		ItemStack consumed = consumeOne(player, node.iconStack());
		if (consumed.isEmpty()) {
			message(player,
					"message.mechaniciancombat.equipment_tree.missing_item",
					node.iconStack().getName());
			return;
		}
		BackpackUpgradeData.setMissileBox(backpack, true);
		BackpackUpgradeData.setMissileBoxSlot(backpack, 3);
	}

	private void returnLauncherTree(ServerPlayerEntity player,
			ItemStack backpack) {
		if (BackpackUpgradeData.hasMissileBox(backpack)) {
			BackpackUpgradeData.setMissileBox(backpack, false);
			BackpackUpgradeData.setMissileBoxSlot(backpack, -1);
			returnStack(player, EquipmentTreeNode.BACKPACK_MISSILE.iconStack());
		}
		if (BackpackUpgradeData.hasGolemCapsule(backpack)) {
			BackpackUpgradeData.setGolemCapsule(backpack, false);
			BackpackUpgradeData.setGolemCapsuleSlot(backpack, -1);
			returnStack(player, EquipmentTreeNode.BACKPACK_GOLEM.iconStack());
		}
		if (BackpackUpgradeData.hasFortressCapsule(backpack)) {
			returnFortressCapsule(player, backpack);
		}
		BackpackUpgradeData.LauncherType type =
				BackpackUpgradeData.launcherType(backpack);
		if (type != BackpackUpgradeData.LauncherType.NONE) {
			if (type == BackpackUpgradeData.LauncherType.JUMP_THRUSTER) {
				removeArmorPart(player, ArmorPartItem.Kind.F1);
			}
			EquipmentTreeNode node = switch (type) {
				case PORTABLE -> EquipmentTreeNode.BACKPACK_PORTABLE;
				case AUTO -> EquipmentTreeNode.BACKPACK_AUTO;
				case SUMMON_ANTENNA -> EquipmentTreeNode.BACKPACK_ANTENNA;
				case JUMP_THRUSTER -> EquipmentTreeNode.BACKPACK_JUMP;
				case BATTLE_BANNER -> EquipmentTreeNode.BACKPACK_BANNER;
				case NONE -> null;
			};
			if (node != null) {
				returnStack(player, node.iconStack());
			}
		}
		BackpackUpgradeData.setLauncherType(
				backpack, BackpackUpgradeData.LauncherType.NONE);
		BackpackUpgradeData.setLauncherSlot(backpack, -1);
	}

	private void returnFortressCapsule(ServerPlayerEntity player,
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

	private ItemStack consumeOne(ServerPlayerEntity player,
			ItemStack required) {
		if (required.isEmpty()) {
			return ItemStack.EMPTY;
		}
		PlayerInventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.size(); slot++) {
			ItemStack stack = inventory.getStack(slot);
			if (!stack.isEmpty() && ItemStack.areItemsEqual(stack, required)) {
				ItemStack consumed = stack.copyWithCount(1);
				stack.decrement(1);
				if (stack.isEmpty()) {
					inventory.setStack(slot, ItemStack.EMPTY);
				}
				return consumed;
			}
		}
		return ItemStack.EMPTY;
	}

	private void returnStack(ServerPlayerEntity player, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		ItemStack copy = stack.copyWithCount(1);
		if (!player.getInventory().insertStack(copy)) {
			player.dropItem(copy, false);
		}
	}

	private static void message(ServerPlayerEntity player, String key,
			Object... args) {
		player.sendMessage(Text.translatable(key, args), true);
	}

	@SuppressWarnings("unchecked")
	private static ScreenHandlerType<EquipmentModificationScreenHandler>
			createVanillaType() {
		try {
			Class<?> factoryType = Arrays.stream(
							ScreenHandlerType.class.getDeclaredClasses())
					.filter(Class::isInterface)
					.filter(type -> Arrays.stream(type.getDeclaredMethods())
							.anyMatch(method -> method.getParameterCount() == 2
									&& method.getParameterTypes()[0] == int.class
									&& method.getParameterTypes()[1]
											== PlayerInventory.class))
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"ScreenHandlerType.Factory not found"));
			Object factory = Proxy.newProxyInstance(
					EquipmentModificationScreenHandler.class.getClassLoader(),
					new Class<?>[]{factoryType},
					(proxy, method, args) -> {
						if (method.getDeclaringClass() == Object.class) {
							return switch (method.getName()) {
								case "toString" ->
										"mechaniciancombat:equipment_tree_factory";
								case "hashCode" -> System.identityHashCode(proxy);
								case "equals" -> proxy == args[0];
								default -> null;
							};
						}
						return new EquipmentModificationScreenHandler(
								(int) args[0], (PlayerInventory) args[1]);
					});
			Constructor<ScreenHandlerType> constructor =
					(Constructor<ScreenHandlerType>) ScreenHandlerType.class
							.getDeclaredConstructor(factoryType, FeatureSet.class);
			constructor.setAccessible(true);
			return (ScreenHandlerType<EquipmentModificationScreenHandler>)
					constructor.newInstance(factory, FeatureSet.empty());
		} catch (Throwable throwable) {
			throw new ExceptionInInitializerError(throwable);
		}
	}
}
