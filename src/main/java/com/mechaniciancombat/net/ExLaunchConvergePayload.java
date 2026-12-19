package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Starts a looping converge marker that follows one GH-EX launched entity. */
public record ExLaunchConvergePayload(int entityId) implements ModPacket {
	public static final PacketType<ExLaunchConvergePayload> ID =
			new PacketType<>(ExLaunchConvergePayload.class, TkGun.id("ex_launch_converge"));

	public static final PacketCodec<ExLaunchConvergePayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> buffer.writeVarInt(value.entityId()),
					buffer -> new ExLaunchConvergePayload(buffer.readVarInt()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
