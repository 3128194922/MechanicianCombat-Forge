package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Client request to expand or fold the integrated Mechanician helmet. */
public record HelmetTogglePayload() implements ModPacket {
	public static final PacketType<HelmetTogglePayload> ID =
			new PacketType<>(HelmetTogglePayload.class, TkGun.id("helmet_toggle"));

	public static final PacketCodec<HelmetTogglePayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
					},
					buffer -> new HelmetTogglePayload());

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
