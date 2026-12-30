package dev.buildpali.core.platform.fabric.v1_21_1.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;

import java.util.Map;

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
    public static final class GhostBlockPacket {
        public final Map<BlockPos, Integer> blocks;
        public GhostBlockPacket(Map<BlockPos, Integer> blocks) { this.blocks = blocks; }
    }
}
