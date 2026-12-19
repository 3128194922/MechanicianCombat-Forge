package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

/** Requests a station-authorised removal of the complete Mechanician suit. */
public record ArmorDressingUnequipPayload(BlockPos stationPos)
		implements ModPacket {
	public static final PacketType<ArmorDressingUnequipPayload> ID =
			new PacketType<>(ArmorDressingUnequipPayload.class, TkGun.id("armor_dressing_unequip"));
	public static final PacketCodec<ArmorDressingUnequipPayload>
			CODEC = PacketCodec.of(
					(value, buffer) -> buffer.writeBlockPos(
							value.stationPos()),
					buffer -> new ArmorDressingUnequipPayload(
							buffer.readBlockPos()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
