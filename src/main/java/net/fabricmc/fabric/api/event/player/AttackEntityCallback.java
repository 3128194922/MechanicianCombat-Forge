package net.fabricmc.fabric.api.event.player;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@FunctionalInterface
public interface AttackEntityCallback {
	Event EVENT = new Event();

	InteractionResult interact(Player player, Level world, InteractionHand hand,
			Entity entity, EntityHitResult hitResult);

	final class Event {
		private final List<AttackEntityCallback> listeners = new CopyOnWriteArrayList<>();

		public void register(AttackEntityCallback listener) {
			listeners.add(listener);
		}

		public List<AttackEntityCallback> listeners() {
			return listeners;
		}
	}
}
