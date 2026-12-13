package com.tk.gun.net;

import com.tk.gun.TkGun;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/** Authoritative integrated-backpack availability and model visibility. */
public record BackpackPlatformStatePayload(
		int playerId, boolean unlocked, boolean visible)
		implements CustomPayload {
	public static final CustomPayload.Id<BackpackPlatformStatePayload> ID =
			new CustomPayload.Id<>(TkGun.id("backpack_platform_state"));
	public static final PacketCodec<RegistryByteBuf,
			BackpackPlatformStatePayload> CODEC = PacketCodec.of(
					(value, buffer) -> {
						buffer.writeVarInt(value.playerId());
						buffer.writeBoolean(value.unlocked());
						buffer.writeBoolean(value.visible());
					},
					buffer -> new BackpackPlatformStatePayload(
							buffer.readVarInt(), buffer.readBoolean(),
							buffer.readBoolean()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
