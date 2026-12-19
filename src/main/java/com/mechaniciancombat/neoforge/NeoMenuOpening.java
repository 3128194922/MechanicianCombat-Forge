package com.mechaniciancombat.neoforge;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraftforge.network.NetworkHooks;

public final class NeoMenuOpening {
	private NeoMenuOpening() {
	}

	public static void openByte(ServerPlayer player, MenuProvider provider,
			byte value) {
		NetworkHooks.openScreen(player, provider,
				buffer -> buffer.writeByte(value));
	}
}
