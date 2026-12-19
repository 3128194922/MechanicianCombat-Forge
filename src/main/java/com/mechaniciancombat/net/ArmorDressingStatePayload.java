package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Authoritative start/end notification for a workstation dressing session. */
public record ArmorDressingStatePayload(BlockPos stationPos, int playerId,
										boolean active) implements ModPacket {
	public static final PacketType<ArmorDressingStatePayload> ID =
			new PacketType<>(ArmorDressingStatePayload.class,
					TkGun.id("armor_dressing_state"));

	public static final PacketCodec<ArmorDressingStatePayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeVarInt(value.playerId());
						buffer.writeBoolean(value.active());
					},
					buffer -> new ArmorDressingStatePayload(
							buffer.readBlockPos(), buffer.readVarInt(),
							buffer.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
