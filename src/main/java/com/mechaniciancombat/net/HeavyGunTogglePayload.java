package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;

/**
 * C2S request to activate the offhand heavy cannon (via F) or stow it when
 * switching back to a hotbar slot (via number keys 1-9).
 */
public record HeavyGunTogglePayload(boolean active, int hotbarSlot)
		implements ModPacket {
	public static final PacketType<HeavyGunTogglePayload> ID =
			new PacketType<>(HeavyGunTogglePayload.class, TkGun.id("heavy_gun_toggle"));

	public static final PacketCodec<HeavyGunTogglePayload> CODEC =
			PacketCodec.of(
					(value, buf) -> {
						buf.writeBoolean(value.active());
						buf.writeVarInt(value.hotbarSlot());
					},
					buf -> new HeavyGunTogglePayload(
							buf.readBoolean(),
							buf.readVarInt()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
