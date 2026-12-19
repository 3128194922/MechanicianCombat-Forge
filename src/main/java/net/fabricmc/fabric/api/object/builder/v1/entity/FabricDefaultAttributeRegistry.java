package net.fabricmc.fabric.api.object.builder.v1.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class FabricDefaultAttributeRegistry {
	private static final Map<EntityType<? extends LivingEntity>,
			Supplier<AttributeSupplier>> DEFAULTS = new LinkedHashMap<>();

	private FabricDefaultAttributeRegistry() {
	}

	public static <T extends LivingEntity> void register(EntityType<T> type,
			AttributeSupplier attributes) {
		DEFAULTS.put(type, () -> attributes);
	}

	public static <T extends LivingEntity> void register(EntityType<T> type,
			AttributeSupplier.Builder attributes) {
		DEFAULTS.put(type, attributes::build);
	}

	public static <T extends LivingEntity> void register(EntityType<T> type,
			Supplier<AttributeSupplier> attributes) {
		DEFAULTS.put(type, attributes);
	}

	public static Map<EntityType<? extends LivingEntity>,
			Supplier<AttributeSupplier>> defaults() {
		return DEFAULTS;
	}
}
