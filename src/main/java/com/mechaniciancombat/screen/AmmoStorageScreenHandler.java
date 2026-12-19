package com.mechaniciancombat.screen;

import com.mechaniciancombat.item.AmmoItems;
import com.mechaniciancombat.item.GunAmmoData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Constructor;
import java.lang.reflect.Proxy;
import java.util.Arrays;

/**
 * 机械师弹药环。
 *
 * <p>8 个环形槽位直接映射玩家背包中存档使用的
 * {@code 3,4,12,13,20,23,29,32}，其余背包槽仍然可见、可正常整理。
 * 环形槽只允许放入本模组弹药。
 */
public final class AmmoStorageScreenHandler extends AbstractContainerMenu {
	public static final int SIZE = GunAmmoData.SIZE;
	private static final int CENTER_X = 88;
	private static final int CENTER_Y = 56;
	private static final int RADIUS = 37;

	public static final MenuType<AmmoStorageScreenHandler> TYPE =
			createVanillaType();
	private final ContainerData selectedSlot;

	public AmmoStorageScreenHandler(int containerId, Inventory playerInventory) {
		super(TYPE, containerId);
		GunAmmoData.AmmoInventory serverInventory =
				playerInventory.player instanceof ServerPlayer serverPlayer
						? GunAmmoData.inventory(serverPlayer) : null;
		var inventory = serverInventory != null
				? serverInventory
				: new net.minecraft.world.SimpleContainer(SIZE);
		for (int index = 0; index < SIZE; index++) {
			addSlot(new Slot(inventory, index, slotX(index), slotY(index)) {
				@Override
				public boolean mayPlace(ItemStack stack) {
					return AmmoItems.isAmmo(stack);
				}
			});
		}
		for (int index = 0; index < 36; index++) {
			addSlot(new Slot(playerInventory, index, inventoryX(index), inventoryY(index)));
		}
		SimpleContainerData selected = new SimpleContainerData(1);
		selected.set(0, serverInventory == null ? 0 : serverInventory.selected());
		addDataSlots(selected);
		this.selectedSlot = selected;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		Slot slot = slots.get(slotIndex);
		if (slotIndex < SIZE && !slot.hasItem()) {
			return depositAmmo(player, slot);
		}
		ItemStack original = slot.getItem();
		ItemStack copy = original.copy();
		if (slotIndex < SIZE) {
			player.getInventory().add(original);
		} else if (AmmoItems.isAmmo(original)
				&& moveItemStackTo(original, 0, SIZE, true)) {
			// 弹药优先进入环形仓库。
		} else {
			int inventoryIndex = slotIndex - SIZE;
			if (inventoryIndex < 9) {
				if (!moveItemStackTo(original, SIZE + 9, SIZE + 36, true)) {
					return ItemStack.EMPTY;
				}
			} else if (!moveItemStackTo(original, SIZE, SIZE + 9, true)) {
				return ItemStack.EMPTY;
			}
		}
		if (original.isEmpty()) {
			slot.set(ItemStack.EMPTY);
		} else {
			slot.setChanged();
		}
		return copy;
	}

	@Override
	public void clicked(int slotIndex, int button, ClickType type, Player player) {
		if (type == ClickType.QUICK_MOVE && slotIndex >= 0 && slotIndex < SIZE
				&& !slots.get(slotIndex).hasItem()) {
			depositAmmo(player, slots.get(slotIndex));
			return;
		}
		super.clicked(slotIndex, button, type, player);
	}

	@Override
	public boolean stillValid(Player player) {
		return true;
	}

	public int getSelectedSlot() {
		return Math.floorMod(selectedSlot.get(0), SIZE);
	}

	public void setSelectedSlot(int slot) {
		selectedSlot.set(0, Math.floorMod(slot, SIZE));
	}

	private static ItemStack depositAmmo(Player player, Slot target) {
		Inventory inventory = player.getInventory();
		for (int i = 0; i < 36; i++) {
			ItemStack candidate = inventory.getItem(i);
			if (!AmmoItems.isAmmo(candidate)) {
				continue;
			}
			ItemStack moved = candidate.copy();
			target.set(moved);
			inventory.setItem(i, ItemStack.EMPTY);
			return moved.copy();
		}
		return ItemStack.EMPTY;
	}

	private static int inventoryX(int index) {
		// The texture paints each 18x18 box at the slot coordinate, while Slot.x/y
		// denotes the inset 16x16 item/highlight area.
		return 9 + (index < 9 ? index : (index - 9) % 9) * 18;
	}

	private static int inventoryY(int index) {
		return index < 9 ? 185 : 123 + ((index - 9) / 9) * 18;
	}

	public static int slotX(int index) {
		double angle = -Math.PI / 2.0D + index * Math.PI * 2.0D / SIZE;
		return Math.round(CENTER_X + (float) Math.cos(angle) * RADIUS) - 8;
	}

	public static int slotY(int index) {
		double angle = -Math.PI / 2.0D + index * Math.PI * 2.0D / SIZE;
		return Math.round(CENTER_Y + (float) Math.sin(angle) * RADIUS) - 8;
	}

	/** Opens through vanilla's menu packet, including the NeoForge bridge. */
	public static net.minecraft.world.MenuProvider createFactory() {
		return new SimpleMenuProvider(
				(containerId, playerInventory, player) ->
						new AmmoStorageScreenHandler(containerId, playerInventory),
				Component.translatable("ui.mechaniciancombat.ammo_storage"));
	}

	@SuppressWarnings("unchecked")
	private static MenuType<AmmoStorageScreenHandler> createVanillaType() {
		try {
			Class<?> factoryType = Arrays.stream(
							MenuType.class.getDeclaredClasses())
					.filter(Class::isInterface)
					.filter(type -> Arrays.stream(type.getDeclaredMethods())
							.anyMatch(method -> method.getParameterCount() == 2
									&& method.getParameterTypes()[0] == int.class
									&& method.getParameterTypes()[1]
											== Inventory.class))
					.findFirst()
					.orElseThrow(() -> new IllegalStateException(
							"ScreenHandlerType.Factory not found"));
			Object factory = Proxy.newProxyInstance(
					AmmoStorageScreenHandler.class.getClassLoader(),
					new Class<?>[]{factoryType},
					(proxy, method, args) -> {
						if (method.getDeclaringClass() == Object.class) {
							return switch (method.getName()) {
								case "toString" ->
										"tkgun:ammo_storage_factory";
								case "hashCode" -> System.identityHashCode(proxy);
								case "equals" -> proxy == args[0];
								default -> null;
							};
						}
						return new AmmoStorageScreenHandler(
								(int) args[0], (Inventory) args[1]);
					});
			Constructor<MenuType> constructor =
					(Constructor<MenuType>) MenuType.class
							.getDeclaredConstructor(factoryType, FeatureFlagSet.class);
			constructor.setAccessible(true);
			return (MenuType<AmmoStorageScreenHandler>)
					constructor.newInstance(factory, FeatureFlagSet.of());
		} catch (Throwable throwable) {
			throw new ExceptionInInitializerError(throwable);
		}
	}
}
