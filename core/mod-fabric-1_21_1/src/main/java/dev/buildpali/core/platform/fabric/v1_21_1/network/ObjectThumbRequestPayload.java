package dev.buildpali.core.platform.fabric.v1_21_1.network;

import dev.buildpali.core.logic.util.Lz4BlockCodec;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteReader;
import dev.buildpali.core.logic.util.Lz4BlockCodec.FastByteWriter;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * S2C: asks a connected BuildPali client to render a real block-textured {@code BPT1} thumbnail
 * for a freshly saved {@code .bpobj} archive and upload it back via {@link ObjectThumbUploadPayload}.
 */
public record ObjectThumbRequestPayload(String archiveName, int size, byte[] lz4Blocks) implements CustomPayload {

    public static final int MAX_PAYLOAD_BYTES = 1_048_576;
    public static final int MAX_REQUEST_BLOCKS = 131_072;

    public static final Id<ObjectThumbRequestPayload> ID =
        new Id<>(Identifier.of("buildpali", "obj_thumb_request"));

    public static final PacketCodec<PacketByteBuf, ObjectThumbRequestPayload> CODEC = PacketCodec.of(
        (p, buf) -> {
            buf.writeString(p.archiveName() == null ? "" : p.archiveName(), 128);
            buf.writeVarInt(p.size());
            buf.writeByteArray(p.lz4Blocks() == null ? new byte[0] : p.lz4Blocks());
        },
        buf -> new ObjectThumbRequestPayload(
            buf.readString(128),
            buf.readVarInt(),
            buf.readByteArray(MAX_PAYLOAD_BYTES)
        )
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    /** Encodes relative {@code (pos >= 0 -> rawStateId)} entries into an LZ4-framed payload. */
    public static byte[] packBlocks(Map<BlockPos, Integer> relativeBlocks) {
        if (relativeBlocks == null || relativeBlocks.isEmpty()) {
            return null;
        }
        FastByteWriter out = new FastByteWriter(Math.min(relativeBlocks.size(), MAX_REQUEST_BLOCKS) * 11 + 8);
        out.writeVarInt(relativeBlocks.size());
        for (Map.Entry<BlockPos, Integer> entry : relativeBlocks.entrySet()) {
            out.writeLongBE(entry.getKey().asLong());
            out.writeVarInt(entry.getValue());
        }
        return out.toFramedBytes();
    }

    /** Unpacks an LZ4-framed block map received on the client. */
    public static Map<BlockPos, Integer> unpackBlocks(byte[] lz4Blocks) throws IOException {
        if (lz4Blocks == null || lz4Blocks.length == 0) {
            return Map.of();
        }
        byte[] raw = Lz4BlockCodec.decompressFrame(lz4Blocks);
        FastByteReader in = new FastByteReader(raw);
        int count = in.readVarInt();
        if (count < 0 || count > MAX_REQUEST_BLOCKS) {
            throw new IOException("Invalid client thumbnail block count: " + count);
        }
        Map<BlockPos, Integer> map = new HashMap<>(count);
        for (int i = 0; i < count; i++) {
            BlockPos pos = BlockPos.fromLong(in.readLongBE());
            int stateId = in.readVarInt();
            map.put(pos, stateId);
        }
        return map;
    }
}
