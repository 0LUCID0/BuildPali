package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.HashMap;

public final class SelectionCustomPayloads {
    private SelectionCustomPayloads() {}

    public static final CustomPayload.Id<SelectionPacketPayload> SELECTION_ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "visualizer_selection"));

    public static final PacketCodec<PacketByteBuf, SelectionPacketPayload> SELECTION_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                buf.writeBlockPos(payload.pos1());
                buf.writeBlockPos(payload.pos2());
                buf.writeByte(payload.regionType().id);
            },
            buf -> new SelectionPacketPayload(buf.readBlockPos(), buf.readBlockPos(), SelectionPackets.RegionType.of(buf.readByte()))
        );

    public static final CustomPayload.Id<GhostPacketPayload> GHOST_ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "visualizer_ghost"));

    public static final PacketCodec<PacketByteBuf, GhostPacketPayload> GHOST_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                Map<BlockPos, Integer> map = payload.blocks();
                buf.writeInt(map.size());
                for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
                    buf.writeBlockPos(e.getKey());
                    buf.writeInt(e.getValue());
                }
            },
            buf -> {
                int size = buf.readInt();
                Map<BlockPos, Integer> map = new HashMap<>(Math.max(4, size));
                for (int i = 0; i < size; i++) {
                    BlockPos p = buf.readBlockPos();
                    int id = buf.readInt();
                    map.put(p, id);
                }
                return new GhostPacketPayload(map);
            }
        );

    public record SelectionPacketPayload(BlockPos pos1, BlockPos pos2, SelectionPackets.RegionType regionType) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return SELECTION_ID; }
    }

    public record GhostPacketPayload(Map<BlockPos, Integer> blocks) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return GHOST_ID; }
    }
}

