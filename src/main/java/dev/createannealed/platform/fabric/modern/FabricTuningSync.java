package dev.createannealed.platform.fabric.modern;

import dev.createannealed.CreateAnnealed;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.HashMap;
import java.util.Map;

/** Sends the server's settings to everyone who joins, which the other loaders do by themselves. */
public final class FabricTuningSync {
    private FabricTuningSync() {}

    /** The values by the path of their option, so that both sides may know options that the other one doesn't. */
    public record Settings(Map<String, Float> values) implements CustomPacketPayload {
        public static final Type<Settings> TYPE = new Type<>(CreateAnnealed.id("settings"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Settings> CODEC = StreamCodec.composite(
                ByteBufCodecs.map(HashMap::new, ByteBufCodecs.STRING_UTF8, ByteBufCodecs.FLOAT), s -> new HashMap<>(s.values()),
                Settings::new);

        @Override
        public Type<Settings> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(Settings.TYPE, Settings.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            // Players with an older version of the mod don't know this packet
            if (ServerPlayNetworking.canSend(handler, Settings.TYPE))
                sender.sendPacket(new Settings(FabricTuningFile.own()));
        });
    }
}
