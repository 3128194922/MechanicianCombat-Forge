package net.fabricmc.fabric.api.client.rendering.v1;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BlockEntityRendererRegistry {
	public static final Map<BlockEntityType<?>, BlockEntityRendererProvider<?>> RENDERERS =
			new LinkedHashMap<>();

	private BlockEntityRendererRegistry() {
	}

	public static <E extends BlockEntity> void register(BlockEntityType<E> type,
			BlockEntityRendererProvider<? super E> factory) {
		RENDERERS.put(type, factory);
	}
}
