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
                try {
                    BlockPos p1 = payload != null && payload.pos1() != null ? payload.pos1() : BlockPos.ORIGIN;
                    BlockPos p2 = payload != null && payload.pos2() != null ? payload.pos2() : BlockPos.ORIGIN;
                    buf.writeBlockPos(p1);
                    buf.writeBlockPos(p2);
                    buf.writeByte(payload != null && payload.regionType() != null ? payload.regionType().id : 0);
                } catch (Throwable t) {
                    buf.writeBlockPos(BlockPos.ORIGIN);
                    buf.writeBlockPos(BlockPos.ORIGIN);
                    buf.writeByte(0);
                }
            },
            buf -> {
                try {
                    BlockPos p1 = buf.readBlockPos();
                    BlockPos p2 = buf.readBlockPos();
                    byte rId = buf.readByte();
                    return new SelectionPacketPayload(p1, p2, SelectionPackets.RegionType.of(rId));
                } catch (Throwable t) {
                    return new SelectionPacketPayload(BlockPos.ORIGIN, BlockPos.ORIGIN, SelectionPackets.RegionType.CUBOID);
                }
            }
        );

    public static final CustomPayload.Id<GhostPacketPayload> GHOST_ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "visualizer_ghost"));

    public static final PacketCodec<PacketByteBuf, GhostPacketPayload> GHOST_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    Map<BlockPos, Integer> map = payload != null && payload.blocks() != null ? payload.blocks() : Map.of();
                    buf.writeInt(map.size());
                    for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
                        if (e.getKey() != null) {
                            buf.writeBlockPos(e.getKey());
                            buf.writeInt(e.getValue() != null ? e.getValue() : 0);
                        }
                    }
                } catch (Throwable t) {
                    buf.writeInt(0);
                }
            },
            buf -> {
                try {
                    int size = Math.max(0, Math.min(100000, buf.readInt()));
                    Map<BlockPos, Integer> map = new HashMap<>(Math.min(1024, size));
                    for (int i = 0; i < size; i++) {
                        BlockPos p = buf.readBlockPos();
                        int id = buf.readInt();
                        map.put(p, id);
                    }
                    return new GhostPacketPayload(map);
                } catch (Throwable t) {
                    return new GhostPacketPayload(Map.of());
                }
            }
        );

    public record SelectionPacketPayload(BlockPos pos1, BlockPos pos2, SelectionPackets.RegionType regionType) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return SELECTION_ID; }
    }

    public record GhostPacketPayload(Map<BlockPos, Integer> blocks) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return GHOST_ID; }
    }

    // ── Schematic Verification ──────────────────────────────────────────────

    public static final CustomPayload.Id<VerifyPayload> VERIFY_ID =
        new CustomPayload.Id<>(Identifier.of("buildpali", "schem_verify"));

    public static final PacketCodec<PacketByteBuf, VerifyPayload> VERIFY_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    boolean clear = payload != null && payload.clear();
                    buf.writeBoolean(clear);
                    if (!clear && payload != null) {
                        buf.writeBlockPos(payload.anchor() != null ? payload.anchor() : BlockPos.ORIGIN);
                        Map<BlockPos, Integer> map = payload.blocks() != null ? payload.blocks() : Map.of();
                        buf.writeInt(map.size());
                        for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
                            if (e.getKey() != null) {
                                buf.writeBlockPos(e.getKey());
                                buf.writeInt(e.getValue() != null ? e.getValue() : 0);
                            }
                        }
                    }
                } catch (Throwable t) {
                    buf.writeBoolean(true);
                }
            },
            buf -> {
                try {
                    boolean clear = buf.readBoolean();
                    if (clear) return new VerifyPayload(null, null, true);
                    BlockPos anchor = buf.readBlockPos();
                    int size = Math.max(0, Math.min(100000, buf.readInt()));
                    Map<BlockPos, Integer> map = new HashMap<>(Math.min(1024, size));
                    for (int i = 0; i < size; i++) {
                        map.put(buf.readBlockPos(), buf.readInt());
                    }
                    return new VerifyPayload(anchor, map, false);
                } catch (Throwable t) {
                    return new VerifyPayload(null, null, true);
                }
            }
        );

    public record VerifyPayload(BlockPos anchor, Map<BlockPos, Integer> blocks, boolean clear)
            implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return VERIFY_ID; }
    }
}
