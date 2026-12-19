package net.fabricmc.fabric.api.event.player;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class PlayerBlockBreakEvents {
	@FunctionalInterface
	public interface Before {
		boolean beforeBlockBreak(Level world, Player player, BlockPos pos,
				BlockState state, BlockEntity blockEntity);
	}

	public static final Event BEFORE = new Event();

	private PlayerBlockBreakEvents() {
	}

	public static final class Event {
		private final List<Before> listeners = new CopyOnWriteArrayList<>();

		public void register(Before listener) {
			listeners.add(listener);
		}

		public List<Before> listeners() {
			return listeners;
		}
	}
}
