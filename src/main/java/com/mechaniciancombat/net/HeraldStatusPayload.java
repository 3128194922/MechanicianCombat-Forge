package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Server-to-client synchronization of Herald's active summon and per-summon cooldowns. */
public record HeraldStatusPayload(
		String selectedSummonId,
		int golemCooldownTicks,
		int fortressCooldownTicks,
		int antennaBriefCooldownTicks)
		implements ModPacket {
	public static final PacketType<HeraldStatusPayload> ID =
			new PacketType<>(HeraldStatusPayload.class, TkGun.id("herald_status"));

	public static final PacketCodec<HeraldStatusPayload> CODEC =
			PacketCodec.of(
					(value, buf) -> {
						buf.writeUtf(
								value.selectedSummonId() == null
										? "" : value.selectedSummonId(), 64);
						buf.writeVarInt(Math.max(0, value.golemCooldownTicks()));
						buf.writeVarInt(Math.max(0, value.fortressCooldownTicks()));
						buf.writeVarInt(Math.max(0, value.antennaBriefCooldownTicks()));
					},
					buf -> new HeraldStatusPayload(
							buf.readUtf(64),
							buf.readVarInt(),
							buf.readVarInt(),
							buf.readVarInt()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
