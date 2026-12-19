package net.fabricmc.fabric.api.client.rendering.v1;

import net.minecraft.client.gui.GuiGraphics;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class HudRenderCallback {
	@FunctionalInterface
	public interface HudRender {
		void onHudRender(GuiGraphics graphics, RenderTickCounter tickCounter);
	}

	public static final Event EVENT = new Event();

	private HudRenderCallback() {
	}

	public static final class RenderTickCounter {
		private final float partialTick;

		public RenderTickCounter(float partialTick) {
			this.partialTick = partialTick;
		}

		public float getGameTimeDeltaPartialTick(boolean ignored) {
			return partialTick;
		}
	}

	public static final class Event {
		private final List<HudRender> listeners = new CopyOnWriteArrayList<>();

		public void register(HudRender listener) {
			listeners.add(listener);
		}

		public List<HudRender> listeners() {
			return listeners;
		}
	}
}
