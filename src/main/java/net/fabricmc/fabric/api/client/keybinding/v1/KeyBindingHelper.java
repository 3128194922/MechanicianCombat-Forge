package net.fabricmc.fabric.api.client.keybinding.v1;

import net.minecraft.client.KeyMapping;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class KeyBindingHelper {
	public static final List<KeyMapping> KEY_BINDINGS = new CopyOnWriteArrayList<>();

	private KeyBindingHelper() {
	}

	public static KeyMapping registerKeyBinding(KeyMapping binding) {
		KEY_BINDINGS.add(binding);
		return binding;
	}
}
