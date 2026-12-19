package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Client-rendered War Banner locator world position and camera yaw. */
public record WarBannerAnchorPayload(
		double x, double y, double z, float cameraYaw)
		implements ModPacket {
	public static final PacketType<WarBannerAnchorPayload> ID =
			new PacketType<>(WarBannerAnchorPayload.class, TkGun.id("war_banner_anchor"));

	public static final PacketCodec<WarBannerAnchorPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeDouble(value.x());
						buffer.writeDouble(value.y());
						buffer.writeDouble(value.z());
						buffer.writeFloat(value.cameraYaw());
					},
					buffer -> new WarBannerAnchorPayload(
							buffer.readDouble(), buffer.readDouble(),
							buffer.readDouble(), buffer.readFloat()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
