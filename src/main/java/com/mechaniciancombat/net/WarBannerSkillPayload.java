package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Authoritative War Banner player-animation start. */
public record WarBannerSkillPayload(
		int playerEntityId,
		long startedAt,
		int durationTicks,
		boolean gunHeld) implements ModPacket {
	public static final PacketType<WarBannerSkillPayload> ID =
			new PacketType<>(WarBannerSkillPayload.class, TkGun.id("war_banner_skill"));

	public static final PacketCodec<WarBannerSkillPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeVarInt(value.playerEntityId());
						buffer.writeLong(value.startedAt());
						buffer.writeVarInt(value.durationTicks());
						buffer.writeBoolean(value.gunHeld());
					},
					buffer -> new WarBannerSkillPayload(
							buffer.readVarInt(), buffer.readLong(),
							buffer.readVarInt(), buffer.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
