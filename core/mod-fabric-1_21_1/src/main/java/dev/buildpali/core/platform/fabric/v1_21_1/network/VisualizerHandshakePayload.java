package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record VisualizerHandshakePayload() implements CustomPayload {
    public static final CustomPayload.Id<VisualizerHandshakePayload> ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "visualizer_handshake"));

    public static final PacketCodec<PacketByteBuf, VisualizerHandshakePayload> CODEC =
        PacketCodec.of((payload, buf) -> {}, buf -> new VisualizerHandshakePayload());

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}

