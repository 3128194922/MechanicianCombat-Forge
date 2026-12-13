package com.tk.gun.net;

import com.tk.gun.TkGun;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;

/** C2S request reserved for the dressing station's show/hide backpack button. */
public record BackpackPlatformTogglePayload(
		BlockPos stationPos, boolean visible) implements CustomPayload {
	public static final CustomPayload.Id<BackpackPlatformTogglePayload> ID =
			new CustomPayload.Id<>(TkGun.id("backpack_platform_toggle"));
	public static final PacketCodec<RegistryByteBuf,
			BackpackPlatformTogglePayload> CODEC = PacketCodec.of(
					(value, buffer) -> {
						buffer.writeBlockPos(value.stationPos());
						buffer.writeBoolean(value.visible());
					},
					buffer -> new BackpackPlatformTogglePayload(
							buffer.readBlockPos(), buffer.readBoolean()));

	@Override
	public CustomPayload.Id<? extends CustomPayload> getId() {
		return ID;
	}
}
