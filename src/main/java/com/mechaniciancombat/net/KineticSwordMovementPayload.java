package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Client-authored WASD intent used by the Kinetic Sword movement-bound boost. */
public record KineticSwordMovementPayload(boolean moving, boolean backward)
		implements ModPacket {
	public static final PacketType<KineticSwordMovementPayload> ID =
			new PacketType<>(KineticSwordMovementPayload.class, TkGun.id("kinetic_sword_movement"));
	public static final PacketCodec<KineticSwordMovementPayload> CODEC =
			PacketCodec.of(
					(value, buf) -> {
						buf.writeBoolean(value.moving());
						buf.writeBoolean(value.backward());
					},
					buf -> new KineticSwordMovementPayload(buf.readBoolean(),
							buf.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
