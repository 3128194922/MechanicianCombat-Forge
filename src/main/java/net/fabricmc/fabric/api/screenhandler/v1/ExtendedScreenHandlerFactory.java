package net.fabricmc.fabric.api.screenhandler.v1;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;

public interface ExtendedScreenHandlerFactory<D> extends MenuProvider {
	D getScreenOpeningData(ServerPlayer player);
}
