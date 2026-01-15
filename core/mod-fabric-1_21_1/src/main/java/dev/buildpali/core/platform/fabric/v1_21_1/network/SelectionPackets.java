package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.HashMap;

/**
 * Simple packet serializers for the Visualizer protocol.
 * Contains helpers to write/read selection and ghost-block packets using PacketByteBuf.
 */
public final class SelectionPackets {
    private SelectionPackets() {}

    public static final String CHANNEL = "buildpali:visualizer";

    // Region type enum (stored as byte)
    public enum RegionType {
        CUBOID(0), POLY(1);
        public final byte id;
        RegionType(int id) { this.id = (byte) id; }
        public static RegionType of(byte b) { return b == 1 ? POLY : CUBOID; }
    }

    // S2C: SelectionPacket - pos1, pos2, regionType
    public static void writeSelection(PacketByteBuf buf, BlockPos pos1, BlockPos pos2, RegionType type) {
        buf.writeBlockPos(pos1);
        buf.writeBlockPos(pos2);
        buf.writeByte(type.id);
    }

    public static SelectionPacket readSelection(PacketByteBuf buf) {
        BlockPos p1 = buf.readBlockPos();
        BlockPos p2 = buf.readBlockPos();
        byte t = buf.readByte();
        return new SelectionPacket(p1, p2, RegionType.of(t));
    }

    public static final class SelectionPacket {
        public final BlockPos pos1;
        public final BlockPos pos2;
        public final RegionType regionType;
        public SelectionPacket(BlockPos pos1, BlockPos pos2, RegionType regionType) {
            this.pos1 = pos1; this.pos2 = pos2; this.regionType = regionType;
        }
    }

    // S2C: GhostBlockPacket - number of entries (int) then repeated: BlockPos (x,y,z) + int blockStateId (raw integer)
    // We do not use strings to minimize bandwidth. blockStateId should be registry id integer mapping provided by platform.
    public static void writeGhostBlockMap(PacketByteBuf buf, Map<BlockPos, Integer> map) {
        buf.writeInt(map.size());
        for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
            buf.writeBlockPos(e.getKey());
            buf.writeInt(e.getValue());
        }
    }

    public static Map<BlockPos, Integer> readGhostBlockMap(PacketByteBuf buf) {
        int size = buf.readInt();
        Map<BlockPos, Integer> map = new HashMap<>(Math.max(4, size));
        for (int i = 0; i < size; i++) {
            BlockPos p = buf.readBlockPos();
            int id = buf.readInt();
            map.put(p, id);
        }
        return map;
    }

    public static final class GhostBlockPacket {
        public final Map<BlockPos, Integer> blocks;
        public GhostBlockPacket(Map<BlockPos, Integer> blocks) { this.blocks = blocks; }
    }
}
