package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

/** One server-authoritative node activation request from the unified equipment tree. */
public record EquipmentTreeActionPayload(BlockPos stationPos, String nodeId)
		implements ModPacket {
	public static final PacketType<EquipmentTreeActionPayload> ID =
			new PacketType<>(EquipmentTreeActionPayload.class, TkGun.id("equipment_tree_action"));
	public static final PacketCodec<EquipmentTreeActionPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeUtf(value.nodeId(), 64);
					},
					buffer -> new EquipmentTreeActionPayload(
							buffer.readBlockPos(), buffer.readUtf(64)));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
