package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Client-authored deployment marker from the spear animation. */
public record HunterSpearAnchorPayload(
		double x, double y, double z, float yaw) implements ModPacket {
	public static final PacketType<HunterSpearAnchorPayload> ID =
			new PacketType<>(HunterSpearAnchorPayload.class, TkGun.id("hunter_spear_anchor"));

	public static final PacketCodec<HunterSpearAnchorPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeDouble(value.x());
						buffer.writeDouble(value.y());
						buffer.writeDouble(value.z());
						buffer.writeFloat(value.yaw());
					},
					buffer -> new HunterSpearAnchorPayload(
							buffer.readDouble(), buffer.readDouble(),
							buffer.readDouble(), buffer.readFloat()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
