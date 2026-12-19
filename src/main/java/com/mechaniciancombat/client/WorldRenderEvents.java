package com.mechaniciancombat.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Small Forge 1.20.1 bridge for the upstream world-render registration style. */
public final class WorldRenderEvents {
	public static final Event AFTER_ENTITIES = new Event();

	public static void onRenderLevelStage(RenderLevelStageEvent event) {
		if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		WorldRenderContext context = new WorldRenderContext(client.level,
				event.getPoseStack(), client.renderBuffers().bufferSource(),
				event.getCamera(), event.getPartialTick());
		for (Consumer<WorldRenderContext> listener : AFTER_ENTITIES.listeners()) {
			listener.accept(context);
		}
	}

	private WorldRenderEvents() {
	}

	public static final class Event {
		private final List<Consumer<WorldRenderContext>> listeners =
				new CopyOnWriteArrayList<>();

		public void register(Consumer<WorldRenderContext> listener) {
			listeners.add(listener);
		}

		public List<Consumer<WorldRenderContext>> listeners() {
			return listeners;
		}
	}
}
