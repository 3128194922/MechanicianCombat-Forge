package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/**
 * Server-to-attacker hit feedback packet: flashes the reticle hit marker and/or
 * plays a non-positional hit-confirmation sound directly in the attacker's ears
 * so distant targets always give clear audible confirmation.
 */
public record GunHitMarkerPayload(
		boolean showReticle,
		ResourceLocation soundId,
		float volume,
		float pitch) implements ModPacket {
	public static final PacketType<GunHitMarkerPayload> ID =
			new PacketType<>(GunHitMarkerPayload.class, TkGun.id("hit_marker"));

	public static final PacketCodec<GunHitMarkerPayload> CODEC =
			PacketCodec.of((value, buf) -> {
				buf.writeBoolean(value.showReticle);
				boolean hasSound = value.soundId != null;
				buf.writeBoolean(hasSound);
				if (hasSound) {
					buf.writeResourceLocation(value.soundId);
					buf.writeFloat(value.volume);
					buf.writeFloat(value.pitch);
				}
			}, buf -> {
				boolean showReticle = buf.readBoolean();
				if (buf.readBoolean()) {
					ResourceLocation soundId = buf.readResourceLocation();
					float volume = buf.readFloat();
					float pitch = buf.readFloat();
					return new GunHitMarkerPayload(showReticle, soundId, volume, pitch);
				}
				return new GunHitMarkerPayload(showReticle, null, 0.0F, 1.0F);
			});

	public static GunHitMarkerPayload reticleOnly() {
		return new GunHitMarkerPayload(true, null, 0.0F, 1.0F);
	}

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
