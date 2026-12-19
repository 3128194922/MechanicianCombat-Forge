package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Latest client camera pose, viewport tangents, and player-relative live turret muzzle offset. */
public record CombatBackpackViewPayload(
		double cameraX, double cameraY, double cameraZ,
		double cameraYaw, double cameraPitch,
		double halfHorizontalTan, double halfVerticalTan,
		boolean hasMuzzleOffset,
		double muzzleOffsetX, double muzzleOffsetY, double muzzleOffsetZ)
		implements ModPacket {
	public static final PacketType<CombatBackpackViewPayload> ID =
			new PacketType<>(CombatBackpackViewPayload.class, TkGun.id("backpack_view"));

	public static final PacketCodec<CombatBackpackViewPayload> CODEC =
			PacketCodec.of(
					(value, buf) -> {
						buf.writeDouble(value.cameraX());
						buf.writeDouble(value.cameraY());
						buf.writeDouble(value.cameraZ());
						buf.writeDouble(value.cameraYaw());
						buf.writeDouble(value.cameraPitch());
						buf.writeDouble(value.halfHorizontalTan());
						buf.writeDouble(value.halfVerticalTan());
						buf.writeBoolean(value.hasMuzzleOffset());
						buf.writeDouble(value.muzzleOffsetX());
						buf.writeDouble(value.muzzleOffsetY());
						buf.writeDouble(value.muzzleOffsetZ());
					},
					buf -> new CombatBackpackViewPayload(
							buf.readDouble(), buf.readDouble(), buf.readDouble(),
							buf.readDouble(), buf.readDouble(),
							buf.readDouble(), buf.readDouble(),
							buf.readBoolean(),
							buf.readDouble(), buf.readDouble(), buf.readDouble()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
