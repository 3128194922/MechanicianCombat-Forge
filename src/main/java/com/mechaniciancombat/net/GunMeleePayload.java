package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;

/** Press/release of the close-combat attack key, including the kinetic special branch. */
public record GunMeleePayload(boolean pressed, boolean movingForward, boolean special,
                              double effectX, double effectY, double effectZ) implements ModPacket {
    public GunMeleePayload(boolean pressed, boolean movingForward) {
        this(pressed, movingForward, false, 0.0D, 0.0D, 0.0D);
    }

    public static final PacketType<GunMeleePayload> ID = new PacketType<>(GunMeleePayload.class, TkGun.id("gun_melee"));
    public static final PacketCodec<GunMeleePayload> CODEC = PacketCodec.of(
            (value, buf) -> {
                buf.writeBoolean(value.pressed());
                buf.writeBoolean(value.movingForward());
                buf.writeBoolean(value.special());
                buf.writeDouble(value.effectX());
                buf.writeDouble(value.effectY());
                buf.writeDouble(value.effectZ());
            },
            buf -> new GunMeleePayload(buf.readBoolean(), buf.readBoolean(),
                    buf.readableBytes() > 0 && buf.readBoolean(),
                    buf.readableBytes() >= Double.BYTES ? buf.readDouble() : 0.0D,
                    buf.readableBytes() >= Double.BYTES ? buf.readDouble() : 0.0D,
                    buf.readableBytes() >= Double.BYTES ? buf.readDouble() : 0.0D));
    @Override public PacketType<? extends ModPacket> getId() { return ID; }
}
