package net.fabricmc.fabric.api.client.rendering.v1;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.LinkedHashMap;
import java.util.Map;

public final class EntityRendererRegistry {
	public static final Map<EntityType<?>, EntityRendererProvider<?>> RENDERERS =
			new LinkedHashMap<>();

	private EntityRendererRegistry() {
	}

	public static <T extends Entity> void register(EntityType<? extends T> type,
			EntityRendererProvider<T> factory) {
		RENDERERS.put(type, factory);
	}
}
