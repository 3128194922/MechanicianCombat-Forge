package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

/** Extended display-side interaction for the oversized dressing station shape. */
public record ArmorDressingInteractPayload(BlockPos stationPos, int page)
		implements ModPacket {
	public static final PacketType<ArmorDressingInteractPayload> ID =
			new PacketType<>(ArmorDressingInteractPayload.class, TkGun.id("armor_dressing_interact"));
	public static final PacketCodec<ArmorDressingInteractPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeVarInt(Math.max(0, value.page()));
					},
					buffer -> new ArmorDressingInteractPayload(
							buffer.readBlockPos(), buffer.readVarInt()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
