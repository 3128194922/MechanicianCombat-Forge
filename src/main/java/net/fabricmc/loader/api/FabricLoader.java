package net.fabricmc.loader.api;

import net.minecraftforge.fml.ModList;

public final class FabricLoader {
	private static final FabricLoader INSTANCE = new FabricLoader();

	private FabricLoader() {
	}

	public static FabricLoader getInstance() {
		return INSTANCE;
	}

	public boolean isModLoaded(String modId) {
		return ModList.get().isLoaded(modId);
	}
}
