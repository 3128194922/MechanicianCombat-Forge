package net.fabricmc.fabric.api.networking.v1;

import com.mechaniciancombat.net.ModNetwork;
import com.mechaniciancombat.net.PacketCodec;
import com.mechaniciancombat.net.PacketType;
import net.minecraftforge.network.NetworkDirection;

public final class PayloadTypeRegistry {
	private PayloadTypeRegistry() {
	}

	public static Registry playC2S() {
		return new Registry(NetworkDirection.PLAY_TO_SERVER);
	}

	public static Registry playS2C() {
		return new Registry(NetworkDirection.PLAY_TO_CLIENT);
	}

	public static final class Registry {
		private final NetworkDirection direction;

		private Registry(NetworkDirection direction) {
			this.direction = direction;
		}

		public <P extends com.mechaniciancombat.net.ModPacket> void register(
				PacketType<P> id, PacketCodec<? super P> codec) {
			ModNetwork.registerPayload(id, codec, direction);
		}
	}
}
