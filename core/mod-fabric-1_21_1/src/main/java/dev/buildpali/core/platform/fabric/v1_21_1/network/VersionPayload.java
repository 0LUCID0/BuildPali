package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

/**
 * Tells a joining client which BuildPali the server runs, readable by every version there will ever be.
 *
 * <p>Its name and its first two fields never change; a later version may add fields after them, which this one skips.
 *
 * @param wire the server's {@link WireFormat#NUMBER}
 * @param mod  the server's mod version, as a release is named
 */
public record VersionPayload(int wire, String mod) implements CustomPayload {

    private static final int MAX_NAME = 64;

    public static final Id<VersionPayload> ID = new Id<>(Identifier.of("buildpali", "version"));

    public static final PacketCodec<PacketByteBuf, VersionPayload> CODEC = PacketCodec.of(
        (payload, buf) -> {
            buf.writeVarInt(payload.wire());
            buf.writeString(payload.mod(), MAX_NAME);
        },
        buf -> {
            VersionPayload read = new VersionPayload(buf.readVarInt(), buf.readString(MAX_NAME));
            buf.skipBytes(buf.readableBytes());
            return read;
        });

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    /** Tells {@code player}'s client, when it has the mod. */
    public static void sendTo(ServerPlayerEntity player) {
        if (ServerPlayNetworking.canSend(player, ID)) {
            ServerPlayNetworking.send(player, new VersionPayload(WireFormat.NUMBER, installed()));
        }
    }

    /** The version of the mod running here. */
    public static String installed() {
        String version = FabricLoader.getInstance().getModContainer("buildpali-core")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("?");
        return version.length() > MAX_NAME ? version.substring(0, MAX_NAME) : version;
    }

    @Override
    public Id<VersionPayload> getId() { return ID; }
}
