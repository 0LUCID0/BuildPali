package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * C2S: delivers a client-rendered textured {@code BPT1} thumbnail to overwrite the {@code THMB}
 * section of a requested {@code .bpobj} archive on the server.
 */
public record ObjectThumbUploadPayload(String archiveName, byte[] bpt1Bytes) implements CustomPayload {

    public static final int MAX_BPT1_BYTES = 262_144;

    public static final Id<ObjectThumbUploadPayload> ID =
        new Id<>(Identifier.of("buildpali", "obj_thumb_upload"));

    public static final PacketCodec<PacketByteBuf, ObjectThumbUploadPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeString(p.archiveName() == null ? "" : p.archiveName(), 128);
            buf.writeByteArray(p.bpt1Bytes() == null ? new byte[0] : p.bpt1Bytes());
        },
        buf -> new ObjectThumbUploadPayload(
            buf.readString(128),
            buf.readByteArray(MAX_BPT1_BYTES)
        )
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
