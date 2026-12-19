package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/** Requests the player to step off an active dressing station. */
public record ArmorDressingDismountPayload(BlockPos stationPos)
		implements ModPacket {
	public static final PacketType<ArmorDressingDismountPayload> ID =
			new PacketType<>(ArmorDressingDismountPayload.class,
					TkGun.id("armor_dressing_dismount"));
	public static final PacketCodec<ArmorDressingDismountPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> buffer.writeBlockPos(value.stationPos()),
					buffer -> new ArmorDressingDismountPayload(
							buffer.readBlockPos()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
