package io.wispforest.accessories.api;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class AccessoriesAPI {
	private AccessoriesAPI() {
	}

	public static void registerAccessory(Item item, ItemStack ignored) {
		registerAccessory(item);
	}

	public static void registerAccessory(Item item, Item accessory) {
		registerAccessory(item);
	}

	public static void registerAccessory(Item item) {
		if (item instanceof ICurioItem curio) {
			CuriosApi.registerCurio(item, curio);
		}
	}
}
