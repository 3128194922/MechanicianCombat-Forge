package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Press/release state for weapon jump skills. */
public record GunJumpPayload(boolean held) implements ModPacket {
	public static final PacketType<GunJumpPayload> ID =
			new PacketType<>(GunJumpPayload.class, TkGun.id("skill_jump"));

	public static final PacketCodec<GunJumpPayload> CODEC =
			PacketCodec.of((value, buf) -> buf.writeBoolean(value.held()),
					buf -> new GunJumpPayload(
							buf.readableBytes() == 0 || buf.readBoolean()));

	public GunJumpPayload() {
		this(true);
	}

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
