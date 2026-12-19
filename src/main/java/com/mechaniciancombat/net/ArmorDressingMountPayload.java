package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

/** Client mirror for the player mounted at an active dressing station. */
public record ArmorDressingMountPayload(
		BlockPos stationPos,
		int playerId,
		boolean mounted) implements ModPacket {
	public static final PacketType<ArmorDressingMountPayload> ID =
			new PacketType<>(ArmorDressingMountPayload.class, TkGun.id("armor_dressing_mount"));
	public static final PacketCodec<ArmorDressingMountPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeVarInt(value.playerId());
						buffer.writeBoolean(value.mounted());
					},
					buffer -> new ArmorDressingMountPayload(
							buffer.readBlockPos(), buffer.readVarInt(),
							buffer.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
