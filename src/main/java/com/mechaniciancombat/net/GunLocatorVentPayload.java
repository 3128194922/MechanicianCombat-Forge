package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Starts the Silent Storm heat-vent effect at the rendered gun locator. */
public record GunLocatorVentPayload(int playerId, double x, double y, double z)
		implements ModPacket {
	public static final PacketType<GunLocatorVentPayload> ID =
			new PacketType<>(GunLocatorVentPayload.class, TkGun.id("gun_locator_vent"));

	public static final PacketCodec<GunLocatorVentPayload> CODEC =
			PacketCodec.of((value, buffer) -> {
				buffer.writeVarInt(value.playerId());
				buffer.writeDouble(value.x());
				buffer.writeDouble(value.y());
				buffer.writeDouble(value.z());
			}, buffer -> new GunLocatorVentPayload(
					buffer.readVarInt(), buffer.readDouble(),
					buffer.readDouble(), buffer.readDouble()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
