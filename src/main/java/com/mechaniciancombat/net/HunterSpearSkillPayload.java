package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Authoritative start of the hunter spear deployment animation. */
public record HunterSpearSkillPayload(
		int playerEntityId, long startedAt, int durationTicks)
		implements ModPacket {
	public static final PacketType<HunterSpearSkillPayload> ID =
			new PacketType<>(HunterSpearSkillPayload.class, TkGun.id("hunter_spear_skill"));

	public static final PacketCodec<HunterSpearSkillPayload> CODEC =
			PacketCodec.of(
					(value, buffer) -> {
						buffer.writeVarInt(value.playerEntityId());
						buffer.writeLong(value.startedAt());
						buffer.writeVarInt(value.durationTicks());
					},
					buffer -> new HunterSpearSkillPayload(
							buffer.readVarInt(), buffer.readLong(),
							buffer.readVarInt()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
