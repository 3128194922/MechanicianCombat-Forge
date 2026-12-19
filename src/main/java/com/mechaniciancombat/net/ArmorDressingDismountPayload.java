package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Requests a dismount from the active dressing station seat. */
public record ArmorDressingDismountPayload() implements ModPacket {
	public static final PacketType<ArmorDressingDismountPayload> ID =
			new PacketType<>(ArmorDressingDismountPayload.class, TkGun.id("armor_dressing_dismount"));
	public static final PacketCodec<ArmorDressingDismountPayload> CODEC =
			PacketCodec.of((value, buf) -> { }, buf -> new ArmorDressingDismountPayload());

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
