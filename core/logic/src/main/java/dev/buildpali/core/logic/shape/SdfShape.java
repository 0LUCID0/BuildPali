package dev.buildpali.core.logic.shape;

import dev.buildpali.api.edit.operation.BatchOperation;
import dev.buildpali.api.shape.BlockSampling;
import dev.buildpali.api.shape.Sdf;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.palette.GlobalBlockPalette;
import dev.buildpali.core.logic.pos.PackedPos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Base of every round shape: a subclass gives a field, an offset box and a centre, and blocks come from BlockSampling.
 *
 * <p>Subclasses describe the shape with Y as its axis; {@link #onAxis} turns that into the X or Z axis, so no shape
 * repeats its loops per axis. Filled and hollow output, {@link #contains} and the bounds all read the same field.
 */
public abstract class SdfShape extends AbstractShape {

    protected final BlockPos3i center;
    protected final boolean hollow;
    private Sdf fill;
    private Sdf surface;
    private double ox, oy, oz;
    private int minX, minY, minZ, maxX, maxY, maxZ;

    protected SdfShape(BlockPos3i center, boolean hollow) {
        this.center = center == null ? BlockPos3i.ZERO : center;
        this.hollow = hollow;
    }

    /**
     * Sets the shape, in its own frame with Y as the axis. {@code surface} is the field whose outside makes a solid
     * block a shell block (usually {@code fill}); {@code off} and the cell ranges are per canonical axis.
     */
    protected final void define(Sdf fill, Sdf surface, double offX, double offY, double offZ,
                                int lowX, int lowY, int lowZ, int highX, int highY, int highZ, String axis) {
        String a = axis == null ? "y" : axis;
        this.fill = onAxis(fill, a);
        this.surface = onAxis(surface, a);
        double[] off = swap(new double[]{offX, offY, offZ}, a);
        int[] low = swap(new int[]{lowX, lowY, lowZ}, a);
        int[] high = swap(new int[]{highX, highY, highZ}, a);
        ox = off[0]; oy = off[1]; oz = off[2];
        minX = low[0]; minY = low[1]; minZ = low[2];
        maxX = high[0]; maxY = high[1]; maxZ = high[2];
    }

    /** Turns a field built with Y as its axis into one along {@code axis} ("x" swaps X and Y, "z" swaps Z and Y). */
    static Sdf onAxis(Sdf f, String axis) {
        switch (axis) {
            case "x": return (x, y, z) -> f.at(y, x, z);
            case "z": return (x, y, z) -> f.at(x, z, y);
            default: return f;
        }
    }

    private static double[] swap(double[] v, String axis) {
        if ("x".equals(axis)) return new double[]{v[1], v[0], v[2]};
        if ("z".equals(axis)) return new double[]{v[0], v[2], v[1]};
        return v;
    }

    private static int[] swap(int[] v, String axis) {
        if ("x".equals(axis)) return new int[]{v[1], v[0], v[2]};
        if ("z".equals(axis)) return new int[]{v[0], v[2], v[1]};
        return v;
    }

    @Override
    public Stream<BlockPos3i> generatePositions() {
        return emit(hollow ? surface : null);
    }

    @Override
    public Stream<BlockPos3i> generateSurface() {
        return emit(surface);
    }

    private Stream<BlockPos3i> emit(Sdf shell) {
        List<BlockPos3i> positions = positions();
        positions.clear();
        BlockSampling.sample(fill, shell, minX, minY, minZ, maxX, maxY, maxZ, ox, oy, oz,
            (dx, dy, dz) -> positions.add(center.add(dx, dy, dz)));
        return stream();
    }

    /**
     * Streams this shape straight into {@code session} as chunk-column {@code BoxFillBatchOperation} /
     * {@code PackedBatchOperation} batches without allocating per-cell {@link BlockPos3i} objects or sorting buffers.
     *
     * @return number of cells submitted, or {@code -1} if {@code session} cannot take pre-decided batches
     */
    public int submitDirect(AsyncEditSession session, Block block) {
        if (session == null || block == null || fill == null
                || !session.isChunkBatching() || session.hasWriteTransform() || session.hasWriteFilter()) {
            return -1;
        }
        int bx = center.getX(), by = center.getY(), bz = center.getZ();
        int x0 = bx + minX, x1 = bx + maxX;
        int y0 = by + minY, y1 = by + maxY;
        int z0 = bz + minZ, z1 = bz + maxZ;
        if (x0 > x1 || y0 > y1 || z0 > z1) return 0;

        int blockId = GlobalBlockPalette.getOrCreateId(block);
        Sdf shell = hollow ? surface : null;
        long[] colPos = new long[Math.max(4096, ((y1 >> 4) - (y0 >> 4) + 1) * 512)];
        int[] colIds = new int[colPos.length];
        List<BatchOperation> colBatches = new ArrayList<>();
        int placed = 0;

        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            int xa = Math.max(x0, cx << 4), xb = Math.min(x1, (cx << 4) + 15);
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                int za = Math.max(z0, cz << 4), zb = Math.min(z1, (cz << 4) + 15);
                boolean fullXZ = (xb - xa == 15) && (zb - za == 15);
                colBatches.clear();
                int colCount = 0;
                boolean hasPendingBox = false;
                int boxMinY = 0, boxMaxY = 0;

                for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                    int ya = Math.max(y0, cy << 4), yb = Math.min(y1, (cy << 4) + 15);
                    boolean fullSection = fullXZ && (yb - ya == 15);
                    int needed = colCount + 4096;
                    if (needed > colPos.length) {
                        int grown = Math.max(colPos.length * 2, needed);
                        colPos = Arrays.copyOf(colPos, grown);
                        colIds = Arrays.copyOf(colIds, grown);
                    }
                    int secCount = 0;
                    for (int y = ya; y <= yb; y++) {
                        int dy = y - by;
                        for (int z = za; z <= zb; z++) {
                            int dz = z - bz;
                            for (int x = xa; x <= xb; x++) {
                                int dx = x - bx;
                                boolean hit = shell == null
                                    ? BlockSampling.solid(fill, dx, dy, dz, ox, oy, oz)
                                    : BlockSampling.shell(fill, shell, dx, dy, dz, ox, oy, oz);
                                if (!hit) continue;
                                colPos[colCount + secCount] = PackedPos.pack(x, y, z);
                                colIds[colCount + secCount] = blockId;
                                secCount++;
                            }
                        }
                    }
                    placed += secCount;
                    if (secCount == 0) continue;
                    if (fullSection && secCount == 4096) {
                        if (hasPendingBox && boxMaxY + 1 == ya && (yb - boxMinY + 1) <= 32) {
                            boxMaxY = yb;
                        } else {
                            if (hasPendingBox) {
                                colBatches.add(session.createBoxBatch(xa, boxMinY, za, xb, boxMaxY, zb, block));
                            }
                            hasPendingBox = true;
                            boxMinY = ya;
                            boxMaxY = yb;
                        }
                    } else {
                        colCount += secCount;
                    }
                }
                if (hasPendingBox) {
                    colBatches.add(session.createBoxBatch(xa, boxMinY, za, xb, boxMaxY, zb, block));
                }
                if (colCount > 0) {
                    colBatches.add(session.createPackedBatch(
                        cx, cz, Arrays.copyOf(colPos, colCount), Arrays.copyOf(colIds, colCount)));
                }
                if (!colBatches.isEmpty()) {
                    session.submitPreDecidedBatches(colBatches);
                }
            }
        }
        return placed;
    }

    /** Whether {@code pos} is one of the blocks {@link #generatePositions} gives. */
    @Override
    public boolean contains(BlockPos3i pos) {
        int dx = pos.getX() - center.getX();
        int dy = pos.getY() - center.getY();
        int dz = pos.getZ() - center.getZ();
        if (dx < minX || dx > maxX || dy < minY || dy > maxY || dz < minZ || dz > maxZ) return false;
        return hollow
            ? BlockSampling.shell(fill, surface, dx, dy, dz, ox, oy, oz)
            : BlockSampling.solid(fill, dx, dy, dz, ox, oy, oz);
    }

    @Override
    public ShapeBounds getBounds() {
        return bounds(center.getX() + minX, center.getY() + minY, center.getZ() + minZ,
            center.getX() + maxX, center.getY() + maxY, center.getZ() + maxZ);
    }

    /** The shape's field relative to its centre point (for brushes, previews and tests). */
    public Sdf field() {
        return fill;
    }

    /**
     * The fill field at a real point measured from the field's origin ({@link #origin}), not from the centre block:
     * a turned or scaled copy samples here at its inverse-transformed block centres.
     */
    public double fillAt(double x, double y, double z) {
        return fill.at(x, y, z);
    }

    /** The surface field (whose outside makes a solid block a shell block) at a point from the field's origin. */
    public double surfaceAt(double x, double y, double z) {
        return surface.at(x, y, z);
    }

    /** Where the field's origin lies from the centre block: 0 or a half block per axis (x, y, z). */
    public double[] origin() {
        return new double[]{ox, oy, oz};
    }

    /** The block offsets from the centre block the shape can fill: min x, y, z, max x, y, z. */
    public int[] cellRange() {
        return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
    }

    /** Whether only the shell is generated. */
    public boolean isHollow() {
        return hollow;
    }
}
