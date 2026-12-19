package com.mechaniciancombat.net;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Forge channel; all mutation handlers are delivered on the game thread. */
public final class ModNetwork {
    private static final String VERSION = "forge-r994-2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("tkgun", "main"), () -> VERSION, VERSION::equals, VERSION::equals);
    private static final AtomicInteger NEXT_PACKET_ID = new AtomicInteger();
    private static final Map<PacketType<?>, PacketCodec<?>> PAYLOAD_CODECS = new LinkedHashMap<>();
    private static final Map<PacketType<?>, BiConsumer<?, ServerContext>> SERVER = new HashMap<>();
    private static final Map<PacketType<?>, Consumer<?>> CLIENT = new HashMap<>();

    public record ServerContext(ServerPlayer player) {
        public MinecraftServer server() { return player.getServer(); }
    }

    public static <T extends ModPacket> void registerGlobalReceiver(PacketType<T> type, BiConsumer<T, ServerContext> handler) {
        if (SERVER.put(type, handler) != null) throw new IllegalStateException("Duplicate server receiver " + type.location());
    }

    public static <T extends ModPacket> void registerClientReceiver(PacketType<T> type, Consumer<T> handler) {
        if (CLIENT.put(type, handler) != null) throw new IllegalStateException("Duplicate client receiver " + type.location());
    }

    public static void register() {
        // Payloads are registered from the upstream PayloadTypeRegistry calls.
    }

    @SuppressWarnings("unchecked")
    public static <T extends ModPacket> void registerPayload(PacketType<T> type,
            PacketCodec<? super T> codec, NetworkDirection direction) {
        if (PAYLOAD_CODECS.containsKey(type)) {
            return;
        }
        PacketCodec<T> typedCodec = (PacketCodec<T>) codec;
        PAYLOAD_CODECS.put(type, typedCodec);
        int id = NEXT_PACKET_ID.getAndIncrement();
        CHANNEL.registerMessage(id, type.packetClass(), typedCodec.encoder(),
                typedCodec.decoder(), (packet, supplier) -> {
            var context = supplier.get();
            context.enqueueWork(() -> {
                if (context.getDirection() == NetworkDirection.PLAY_TO_SERVER) {
                    var player = context.getSender();
                    var handler = (BiConsumer<T, ServerContext>) SERVER.get(type);
                    if (player != null && handler != null) handler.accept(packet, new ServerContext(player));
                } else {
                    var handler = (Consumer<T>) CLIENT.get(type);
                    if (handler != null) handler.accept(packet);
                }
            });
            context.setPacketHandled(true);
        }, Optional.ofNullable(direction));
    }

    public static void send(ServerPlayer player, ModPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    /** GameTest hook: dispatch the registered server receiver without a socket. */
    @SuppressWarnings("unchecked")
    public static <T extends ModPacket> boolean dispatchServerForTest(
            PacketType<T> type, T payload, ServerPlayer player) {
        BiConsumer<T, ServerContext> handler =
                (BiConsumer<T, ServerContext>) SERVER.get(type);
        if (handler == null || player == null) {
            return false;
        }
        handler.accept(payload, new ServerContext(player));
        return true;
    }

    public static void sendToServer(ModPacket packet) { CHANNEL.sendToServer(packet); }
    private ModNetwork() { }
}
