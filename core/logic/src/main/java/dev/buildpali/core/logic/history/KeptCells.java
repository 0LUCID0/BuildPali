package dev.buildpali.core.logic.history;

import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * The cells an edit wrote with the block already there: nothing changed, but they are its player's too, so another player's undo must leave them.
 */
final class KeptCells {

    /** One block's cells in a section, a bit each; {@link #ALL} for the whole section. */
    static final class Layer {
        final Block block;
        long[] bits;
        final Layer next;

        Layer(Block block, long[] bits, Layer next) {
            this.block = block;
            this.bits = bits;
            this.next = next;
        }
    }

    static final long[] ALL = new long[64];
    static {
        Arrays.fill(ALL, -1L);
    }

    private final Map<Long, Layer> sections = new HashMap<>();
    private long lastSection;
    private Layer last;

    synchronized void add(long packed, Block block) {
        long section = packed & PackedPos.SECTION_MASK;
        Layer l = last;
        if (l == null || section != lastSection || l.block != block) l = layer(section, block);
        if (l.bits == ALL) return;
        int local = local(packed);
        l.bits[local >>> 6] |= 1L << local;
    }

    private Layer layer(long section, Block block) {
        Layer first = sections.get(section), found = first;
        while (found != null && found.block != block && !BlockChangeTable.sameBlock(found.block, block)) found = found.next;
        if (found == null) {
            found = new Layer(block, new long[64], first);
            sections.put(section, found);
        }
        lastSection = section;
        last = found;
        return found;
    }

    /** Every cell of a box, the corners included. */
    synchronized void addBox(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
        for (int sx = x0 >> 4; sx <= x1 >> 4; sx++) {
            for (int sy = y0 >> 4; sy <= y1 >> 4; sy++) {
                for (int sz = z0 >> 4; sz <= z1 >> 4; sz++) {
                    int bx = sx << 4, by = sy << 4, bz = sz << 4;
                    int ax = Math.max(x0, bx), ay = Math.max(y0, by), az = Math.max(z0, bz);
                    int cx = Math.min(x1, bx + 15), cy = Math.min(y1, by + 15), cz = Math.min(z1, bz + 15);
                    Layer l = layer(PackedPos.pack(bx, by, bz), block);
                    if ((cx - ax + 1) * (cy - ay + 1) * (cz - az + 1) == 4096) {
                        l.bits = ALL;
                        continue;
                    }
                    if (l.bits == ALL) continue;
                    long row = (-1L >>> (63 - (cx - ax))) << (ax & 15);
                    for (int y = ay; y <= cy; y++) {
                        for (int z = az; z <= cz; z++) {
                            int at = (y & 15) << 8 | (z & 15) << 4;
                            l.bits[at >>> 6] |= row << at;
                        }
                    }
                }
            }
        }
    }

    synchronized boolean isEmpty() {
        return sections.isEmpty();
    }

    /** The block kept at {@code p}; null when the cell is none of these. */
    synchronized Block at(BlockPos3i p) {
        long packed = PackedPos.pack(p.getX(), p.getY(), p.getZ());
        int local = local(packed);
        for (Layer l = sections.get(packed & PackedPos.SECTION_MASK); l != null; l = l.next) {
            if ((l.bits[local >>> 6] & 1L << local) != 0) return l.block;
        }
        return null;
    }

    synchronized void forEach(BiConsumer<BlockPos3i, Block> cell) {
        sections.forEach((section, first) -> {
            int bx = PackedPos.unpackX(section), by = PackedPos.unpackY(section), bz = PackedPos.unpackZ(section);
            for (Layer l = first; l != null; l = l.next) {
                for (int w = 0; w < 64; w++) {
                    for (long left = l.bits[w]; left != 0; left &= left - 1) {
                        int local = w << 6 | Long.numberOfTrailingZeros(left);
                        cell.accept(new BlockPos3i(bx + (local & 15), by + (local >> 8), bz + (local >> 4 & 15)), l.block);
                    }
                }
            }
        });
    }

    /** {@code box} (null: none yet) grown to hold these sections whole: a cell-exact box would cost a pass over the bits. */
    synchronized int[] grow(int[] box) {
        for (long section : sections.keySet()) {
            int x = PackedPos.unpackX(section), y = PackedPos.unpackY(section), z = PackedPos.unpackZ(section);
            if (box == null) box = new int[]{x, y, z, x + 15, y + 15, z + 15};
            box[0] = Math.min(box[0], x);
            box[1] = Math.min(box[1], y);
            box[2] = Math.min(box[2], z);
            box[3] = Math.max(box[3], x + 15);
            box[4] = Math.max(box[4], y + 15);
            box[5] = Math.max(box[5], z + 15);
        }
        return box;
    }

    /** About what it takes in memory. */
    synchronized long bytes() {
        long n = 0;
        for (Layer first : sections.values()) {
            for (Layer l = first; l != null; l = l.next) n += l.bits == ALL ? 80 : 608;
        }
        return n;
    }

    /** Each section's layers, for the file. */
    synchronized Map<Long, Layer> layers() {
        return new HashMap<>(sections);
    }

    /** A layer read from the file. */
    synchronized void put(long section, Block block, long[] bits) {
        sections.put(section, new Layer(block, bits, sections.get(section)));
    }

    private static int local(long packed) {
        return (int) ((packed & 15) << 8 | (packed >>> 12 & 15) << 4 | packed >>> 38 & 15);
    }
}
