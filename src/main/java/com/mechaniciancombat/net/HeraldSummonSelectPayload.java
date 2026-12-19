package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/** Client-to-server selection of the active Herald summon slot from the radial wheel. */
public record HeraldSummonSelectPayload(String summonId)
		implements ModPacket {
	public static final PacketType<HeraldSummonSelectPayload> ID =
			new PacketType<>(HeraldSummonSelectPayload.class, TkGun.id("herald_summon_select"));

	public static final PacketCodec<HeraldSummonSelectPayload> CODEC =
			PacketCodec.of(
					(value, buf) -> buf.writeUtf(
							value.summonId() == null ? "" : value.summonId(), 64),
					buf -> new HeraldSummonSelectPayload(buf.readUtf(64)));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
