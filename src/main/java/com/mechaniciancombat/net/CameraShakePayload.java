package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Shooter-only camera feedback (plus optional heavy-impact animation hitstop). */
public record CameraShakePayload(int ticks, boolean critical,
								 float intensityScale, boolean verticalSlam,
								 int hitstopTicks)
		implements ModPacket {
	public CameraShakePayload(int ticks, boolean critical, float intensityScale) {
		this(ticks, critical, intensityScale, false, 0);
	}

	public static final PacketType<CameraShakePayload> ID =
			new PacketType<>(CameraShakePayload.class, TkGun.id("camera_shake"));

	public static final PacketCodec<CameraShakePayload> CODEC =
			PacketCodec.of(CameraShakePayload::write, CameraShakePayload::read);

	private static void write(CameraShakePayload payload, FriendlyByteBuf buffer) {
		buffer.writeVarInt(payload.ticks());
		buffer.writeBoolean(payload.critical());
		buffer.writeFloat(payload.intensityScale());
		buffer.writeBoolean(payload.verticalSlam());
		buffer.writeVarInt(payload.hitstopTicks());
	}

	private static CameraShakePayload read(FriendlyByteBuf buffer) {
		return new CameraShakePayload(buffer.readVarInt(), buffer.readBoolean(),
				buffer.readFloat(), buffer.readBoolean(), buffer.readVarInt());
	}

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
