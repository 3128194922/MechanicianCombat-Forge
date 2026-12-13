package com.tk.gun.net;

import com.tk.gun.TkGun;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

/** One server-authoritative node activation request from the unified equipment tree. */
public record EquipmentTreeActionPayload(BlockPos stationPos, String nodeId)
		implements CustomPayload {
	public static final CustomPayload.Id<EquipmentTreeActionPayload> ID =
			new CustomPayload.Id<>(TkGun.id("equipment_tree_action"));
	public static final PacketCodec<RegistryByteBuf, EquipmentTreeActionPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeString(value.nodeId(), 64);
					},
					buffer -> new EquipmentTreeActionPayload(
							buffer.readBlockPos(), buffer.readString(64)));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
