package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Client request to pre-input Z during Silent Storm's jump and queue the
 * authored fall attack at the transition from ascent to descent.
 */
public record GunFallAttackPayload() implements ModPacket {
	public static final PacketType<GunFallAttackPayload> ID =
			new PacketType<>(GunFallAttackPayload.class, TkGun.id("fall_attack_input"));

	public static final PacketCodec<GunFallAttackPayload> CODEC =
			PacketCodec.of((value, buf) -> { }, buf -> new GunFallAttackPayload());

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
