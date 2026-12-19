package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Authoritative integrated-backpack availability and model visibility. */
public record BackpackPlatformStatePayload(
		int playerId, boolean unlocked, boolean visible)
		implements ModPacket {
	public static final PacketType<BackpackPlatformStatePayload> ID =
			new PacketType<>(BackpackPlatformStatePayload.class, TkGun.id("backpack_platform_state"));
	public static final PacketCodec<BackpackPlatformStatePayload> CODEC = PacketCodec.of(
					(value, buffer) -> {
						buffer.writeVarInt(value.playerId());
						buffer.writeBoolean(value.unlocked());
						buffer.writeBoolean(value.visible());
					},
					buffer -> new BackpackPlatformStatePayload(
							buffer.readVarInt(), buffer.readBoolean(),
							buffer.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
