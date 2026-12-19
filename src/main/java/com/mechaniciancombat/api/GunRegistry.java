package com.mechaniciancombat.api;

import com.mechaniciancombat.item.BowgunItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Public registration point for gun types.
 *
 * <p>Call {@link #register(GunDefinition, Item.Properties)} during mod initialization.
 * Replacing only render assets can be done with {@link #replace(GunDefinition)} while
 * keeping the same identifier; already-created ItemStacks then resolve the new data.
 */
public final class GunRegistry {
	private static final Map<ResourceLocation, GunDefinition> DEFINITIONS = new LinkedHashMap<>();
	private static final Map<ResourceLocation, Item> ITEMS = new LinkedHashMap<>();

	public static Item register(GunDefinition definition, Item.Properties settings) {
		Objects.requireNonNull(definition, "definition");
		Objects.requireNonNull(settings, "settings");
		if (DEFINITIONS.containsKey(definition.id())
				|| BuiltInRegistries.ITEM.containsKey(definition.id())) {
			throw new IllegalArgumentException("gun id already registered: " + definition.id());
		}
		Item item = new BowgunItem(definition.id(), settings);
		DEFINITIONS.put(definition.id(), definition);
		ITEMS.put(definition.id(), item);
		try {
			com.mechaniciancombat.neoforge.RegistryBridge.register(BuiltInRegistries.ITEM, definition.id(), item);
		} catch (RuntimeException failure) {
			DEFINITIONS.remove(definition.id());
			ITEMS.remove(definition.id());
			throw failure;
		}
		return item;
	}

	/** Replaces gameplay/render data without replacing the registered Item. */
	public static GunDefinition replace(GunDefinition definition) {
		Objects.requireNonNull(definition, "definition");
		if (!DEFINITIONS.containsKey(definition.id())) {
			throw new IllegalArgumentException("gun is not registered: " + definition.id());
		}
		return DEFINITIONS.put(definition.id(), definition);
	}

	public static GunDefinition get(ResourceLocation id) {
		GunDefinition definition = id == null ? null : DEFINITIONS.get(id);
		if (definition != null) {
			return definition;
		}
		if (FortressDestroyerGun.DEFINITION.id().equals(id)) {
			return FortressDestroyerGun.DEFINITION;
		}
		throw new IllegalArgumentException("gun is not registered: " + id);
	}

	public static GunDefinition get(ItemStack stack) {
		if (stack.getItem() instanceof BowgunItem gun) {
			return get(gun.gunId());
		}
		return null;
	}

	public static Item item(ResourceLocation id) {
		return ITEMS.get(id);
	}

	public static Collection<Item> items() {
		return Collections.unmodifiableCollection(ITEMS.values());
	}

	private GunRegistry() {
	}
}
