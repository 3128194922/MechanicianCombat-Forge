package com.mechaniciancombat.net;

import com.mechaniciancombat.TkGun;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.BlockPos;

/** C2S request reserved for the dressing station's show/hide backpack button. */
public record BackpackPlatformTogglePayload(
		BlockPos stationPos, boolean visible) implements ModPacket {
	public static final PacketType<BackpackPlatformTogglePayload> ID =
			new PacketType<>(BackpackPlatformTogglePayload.class, TkGun.id("backpack_platform_toggle"));
	public static final PacketCodec<BackpackPlatformTogglePayload> CODEC = PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeBoolean(value.visible());
					},
					buffer -> new BackpackPlatformTogglePayload(
							buffer.readBlockPos(), buffer.readBoolean()));

	@Override
	public PacketType<? extends ModPacket> getId() {
		return ID;
	}
}
