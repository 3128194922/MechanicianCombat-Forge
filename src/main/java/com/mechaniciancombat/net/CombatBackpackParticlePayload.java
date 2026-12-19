package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Starts a locator-driven backpack particle burst on every nearby client. */
public record CombatBackpackParticlePayload(int playerId, double x, double y, double z)
		implements ModPacket {
	public static final PacketType<CombatBackpackParticlePayload> ID =
			new PacketType<>(CombatBackpackParticlePayload.class, TkGun.id("backpack_particle"));

	public static final PacketCodec<CombatBackpackParticlePayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeVarInt(value.playerId());
						buffer.writeDouble(value.x());
						buffer.writeDouble(value.y());
						buffer.writeDouble(value.z());
					},
					buffer -> new CombatBackpackParticlePayload(
							buffer.readVarInt(), buffer.readDouble(),
							buffer.readDouble(), buffer.readDouble()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
