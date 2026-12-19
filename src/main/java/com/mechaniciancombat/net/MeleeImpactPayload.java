package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;

/** Server-authoritative hitstop and slash-feedback event for observing clients. */
public record MeleeImpactPayload(int attackerId, int[] targetIds, int[] effectIds, int ticks,
                                 boolean critical, boolean lockAttacker,
                                 boolean cameraShake) implements ModPacket {
    public static final PacketType<MeleeImpactPayload> ID = new PacketType<>(MeleeImpactPayload.class, TkGun.id("melee_impact"));
    public static final PacketCodec<MeleeImpactPayload> CODEC = PacketCodec.of(
            (v,b) -> { b.writeVarInt(v.attackerId()); b.writeVarInt(v.targetIds().length); for (int id : v.targetIds()) b.writeVarInt(id); b.writeVarInt(v.ticks()); b.writeBoolean(v.critical()); b.writeBoolean(v.lockAttacker()); b.writeBoolean(v.cameraShake()); for (int i=0; i<v.targetIds().length; i++) b.writeVarInt(i < v.effectIds().length ? v.effectIds()[i] : 0); },
            b -> { int attacker = b.readVarInt(); int count = b.readVarInt(); if (count < 0 || count > 1024) throw new IllegalArgumentException("invalid hit target count"); int[] ids = new int[count]; for (int i=0; i<count; i++) ids[i] = b.readVarInt(); int ticks = b.readVarInt(); boolean critical = b.readBoolean(); boolean lock = b.readBoolean(); boolean shake = b.readBoolean(); int[] effects = new int[count]; for (int i=0; i<count; i++) effects[i] = b.readableBytes() > 0 ? b.readVarInt() : 0; return new MeleeImpactPayload(attacker,ids,effects,ticks,critical,lock,shake); });
    @Override public PacketType<? extends ModPacket> getId() { return ID; }
}
