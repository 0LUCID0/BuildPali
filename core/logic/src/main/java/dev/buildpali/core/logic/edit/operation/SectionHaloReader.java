package dev.buildpali.core.logic.edit.operation;

import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;

/**
 * Read-only world view for chunk-column streaming edits, caching bounded east/south column borders before writes flush.
 */
public final class SectionHaloReader implements WorldAccess {

    /** Largest bounded Chebyshev radius streamed through column border copies (at most one adjacent chunk). */
    public static final int MAX_HALO_RADIUS = 16;

    /** Distinguishes an explicitly cached {@code null} block (unwritten air in tests) from a non-border coordinate. */
    private static final Block MISSING_SENTINEL = SimpleBlock.of("__buildpali_halo_null__");

    private final WorldAccess underlying;
    private final int horizontalRadius;
    private final int borderMinY;
    private final int borderMaxY;
    private final int borderHeight;
    private final Map<Long, ColumnBorder> savedBorders;

    public SectionHaloReader(WorldAccess world, int horizontalRadius, int borderMinY, int borderMaxY) {
        WorldAccess w = Objects.requireNonNull(world, "world");
        while (w instanceof PreEditWorldView) {
            w = ((PreEditWorldView) w).world();
        }
        if (horizontalRadius < 0 || horizontalRadius > MAX_HALO_RADIUS) {
            throw new IllegalArgumentException("horizontalRadius out of range: " + horizontalRadius);
        }
        this.underlying = w;
        this.horizontalRadius = horizontalRadius;
        this.borderMinY = Math.min(borderMinY, borderMaxY);
        this.borderMaxY = Math.max(borderMinY, borderMaxY);
        long height = (long) this.borderMaxY - this.borderMinY + 1L;
        if (height <= 0 || height > Integer.MAX_VALUE) {
            this.borderHeight = 0;
        } else {
            this.borderHeight = (int) height;
        }
        this.savedBorders = horizontalRadius > 0 ? new HashMap<Long, ColumnBorder>() : null;
    }

    /**
     * Copies the east ({@code lx >= 16 - hR}) and south ({@code lz >= 16 - hR}) strips of chunk column {@code (cx, cz)}
     * before its pending batches are submitted, so later columns reading west/north always see pre-edit blocks.
     */
    public void captureColumnBorder(int cx, int cz) {
        if (horizontalRadius <= 0 || borderHeight <= 0) {
            return;
        }
        int baseX = cx << 4;
        int baseZ = cz << 4;
        int start = 16 - horizontalRadius;
        Block[] east = new Block[horizontalRadius * 16 * borderHeight];
        int ei = 0;
        for (int lx = start; lx < 16; lx++) {
            int wx = baseX + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = baseZ + lz;
                for (int y = borderMinY; y <= borderMaxY; y++) {
                    Block b = underlying.getBlockSnapshot(wx, y, wz);
                    east[ei++] = b != null ? b : MISSING_SENTINEL;
                }
            }
        }
        Block[] south = start > 0 ? new Block[start * horizontalRadius * borderHeight] : null;
        if (south != null) {
            int si = 0;
            for (int lx = 0; lx < start; lx++) {
                int wx = baseX + lx;
                for (int lz = start; lz < 16; lz++) {
                    int wz = baseZ + lz;
                    for (int y = borderMinY; y <= borderMaxY; y++) {
                        Block b = underlying.getBlockSnapshot(wx, y, wz);
                        south[si++] = b != null ? b : MISSING_SENTINEL;
                    }
                }
            }
        }
        savedBorders.put(chunkKey(cx, cz), new ColumnBorder(cx, east, south));
    }

    /** Drops cached border strips for columns with {@code cx < minKeptCx}, bounding cache memory to two rows. */
    public void evictBeforeChunkX(int minKeptCx) {
        if (savedBorders == null || savedBorders.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<Long, ColumnBorder>> it = savedBorders.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue().cx < minKeptCx) {
                it.remove();
            }
        }
    }

    /** Number of chunk columns currently retaining border strips in memory. */
    public int savedColumnCount() {
        return savedBorders == null ? 0 : savedBorders.size();
    }

    /** Releases all retained column border strips. */
    public void clear() {
        if (savedBorders != null) {
            savedBorders.clear();
        }
    }

    @Override
    public Block uniformSectionSnapshot(int sectionX, int sectionY, int sectionZ) {
        if (savedBorders != null && savedBorders.containsKey(chunkKey(sectionX, sectionZ))) {
            return null;
        }
        return underlying.uniformSectionSnapshot(sectionX, sectionY, sectionZ);
    }

    @Override
    public Block getBlockSnapshot(int x, int y, int z) {
        if (savedBorders != null && !savedBorders.isEmpty() && y >= borderMinY && y <= borderMaxY) {
            ColumnBorder border = savedBorders.get(chunkKey(x >> 4, z >> 4));
            if (border != null) {
                Block hit = border.get(x & 15, y, z & 15, horizontalRadius, borderMinY, borderHeight);
                if (hit != null) {
                    return hit == MISSING_SENTINEL ? null : hit;
                }
            }
        }
        return underlying.getBlockSnapshot(x, y, z);
    }

    @Override
    public void readBox(int x0, int y0, int z0, int nx, int ny, int nz, Block[] out) {
        if (savedBorders == null || savedBorders.isEmpty()) {
            underlying.readBox(x0, y0, z0, nx, ny, nz, out);
            return;
        }
        WorldAccess.super.readBox(x0, y0, z0, nx, ny, nz, out);
    }

    @Override
    public Block getBlock(BlockPos3i pos) {
        return getBlockSnapshot(pos.getX(), pos.getY(), pos.getZ());
    }

    @Override
    public String getBiome(BlockPos3i pos) {
        return underlying.getBiome(pos);
    }

    @Override
    public int lowestY() {
        return underlying.lowestY();
    }

    @Override
    public int getBlockLight(BlockPos3i pos) {
        return underlying.getBlockLight(pos);
    }

    @Override
    public int getSkyLight(BlockPos3i pos) {
        return underlying.getSkyLight(pos);
    }

    @Override
    public String getWorldName() {
        return underlying.getWorldName();
    }

    @Override
    public void setBlock(BlockPos3i pos, Block block) {
        throw new UnsupportedOperationException("SectionHaloReader is read-only");
    }

    @Override
    public void flush() {
        // read-only snapshot view
    }

    private static long chunkKey(int cx, int cz) {
        return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private static final class ColumnBorder {
        final int cx;
        final Block[] east;
        final Block[] south;

        ColumnBorder(int cx, Block[] east, Block[] south) {
            this.cx = cx;
            this.east = east;
            this.south = south;
        }

        Block get(int lx, int y, int lz, int hR, int minY, int height) {
            int start = 16 - hR;
            int yi = y - minY;
            if (lx >= start) {
                return east[(((lx - start) << 4) | lz) * height + yi];
            }
            if (lz >= start && south != null) {
                return south[(lx * hR + (lz - start)) * height + yi];
            }
            return null;
        }
    }
}
