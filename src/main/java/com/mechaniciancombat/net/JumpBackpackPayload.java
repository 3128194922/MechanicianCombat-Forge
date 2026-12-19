package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Client input for jump control, horizontal thrust, and sneak cancellation. */
public record JumpBackpackPayload(boolean pressed, float directionX,
		float directionZ, boolean cancel) implements ModPacket {
	public static final PacketType<JumpBackpackPayload> ID =
			new PacketType<>(JumpBackpackPayload.class, TkGun.id("jump_backpack"));

	public static final PacketCodec<JumpBackpackPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBoolean(value.pressed());
						buffer.writeFloat(value.directionX());
						buffer.writeFloat(value.directionZ());
						buffer.writeBoolean(value.cancel());
					},
					buffer -> new JumpBackpackPayload(buffer.readBoolean(),
							buffer.readFloat(), buffer.readFloat(),
							buffer.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
