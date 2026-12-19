package net.fabricmc.fabric.api.command.v2;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@FunctionalInterface
public interface CommandRegistrationCallback {
	Event EVENT = new Event();

	void register(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext registryAccess,
			Commands.CommandSelection environment);

	final class Event {
		private final List<CommandRegistrationCallback> listeners =
				new CopyOnWriteArrayList<>();

		public void register(CommandRegistrationCallback listener) {
			listeners.add(listener);
		}

		public List<CommandRegistrationCallback> listeners() {
			return listeners;
		}
	}
}
