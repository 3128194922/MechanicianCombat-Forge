package com.mechaniciancombat.neoforge;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapts upstream's direct registry calls to Forge's RegisterEvent lifecycle.
 * Values stay usable immediately, while insertion happens when Forge opens
 * each registry.
 */
public final class RegistryBridge {
	private record Pending(ResourceLocation id, Object value) {
	}

	private static final Map<ResourceLocation, List<Pending>> PENDING =
			new HashMap<>();
	private static volatile Runnable initializer;

	private RegistryBridge() {
	}

	public static void install(IEventBus modBus, Runnable initializer) {
		RegistryBridge.initializer = initializer;
		modBus.addListener(RegistryBridge::onRegister);
	}

	public static <T> T register(Registry<? super T> registry,
			ResourceLocation id, T value) {
		ResourceKey<? extends Registry<?>> key = registry.key();
		PENDING.computeIfAbsent(key.location(), ignored -> new ArrayList<>())
				.add(new Pending(id, value));
		return value;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static void onRegister(RegisterEvent event) {
		Runnable initializer = RegistryBridge.initializer;
		if (initializer != null) {
			RegistryBridge.initializer = null;
			initializer.run();
		}
		List<Pending> entries = PENDING.remove(event.getRegistryKey().location());
		if (entries == null) {
			return;
		}
		for (Pending entry : entries) {
			event.register((ResourceKey) event.getRegistryKey(), entry.id(),
					() -> entry.value());
		}
	}
}
