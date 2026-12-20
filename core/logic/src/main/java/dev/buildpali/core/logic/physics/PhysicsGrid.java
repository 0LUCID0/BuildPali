package dev.buildpali.core.logic.physics;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A box of per-block physics facts in world coordinates, the one input of the build physics checks.
 *
 * <p>Cells outside the box count as air (open to water, nothing to stand on, falling blocks drop into them), except
 * the layer just below the box, which the platform may fill from the world so a build resting on the ground is
 * supported. Cells keep an index into a palette of {@link CellFacts}, so a large box costs one int per block.
 */
public final class PhysicsGrid {

    /** Horizontal directions in the order the side arrays use: +X (east), -X (west), +Z (south), -Z (north). */
    public static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    /**
     * What the checks need to know about one block state.
     *
     * <ul>
     *   <li>top: height of the collision top inside the block (0 = nothing to stand on, 1 = full block, up to 1.5
     *       for fences and walls);</li>
     *   <li>sideTop: collision top on the half of the block facing each of {@link #SIDES}, where you land when you
     *       step onto it from that side (a stair's low half is 0.5, its high half 1);</li>
     *   <li>waterOpen: flowing water can fill this cell (air, plants, torches); everything else stops it;</li>
     *   <li>fallThrough: a falling block above drops into this cell (air, fluids, fire, replaceable plants);</li>
     *   <li>gravity: this block falls when the cell below is fallThrough (sand, gravel, concrete powder).</li>
     * </ul>
     */
    public static final class CellFacts {
        private final double top;
        private final double[] sideTop;
        private final boolean waterOpen, fallThrough, gravity;

        public CellFacts(double top, double[] sideTop, boolean waterOpen, boolean fallThrough, boolean gravity) {
            this.top = top;
            this.sideTop = sideTop.clone();
            this.waterOpen = waterOpen;
            this.fallThrough = fallThrough;
            this.gravity = gravity;
        }

        public static final CellFacts AIR = new CellFacts(0, new double[4], true, true, false);
        public static final CellFacts FULL = full(false);

        /** A full cube; {@code gravity} for sand-like blocks. */
        public static CellFacts full(boolean gravity) {
            return new CellFacts(1, new double[]{1, 1, 1, 1}, false, false, gravity);
        }

        /** A block that is flat on top at {@code height} (a bottom slab is 0.5). */
        public static CellFacts flat(double height) {
            return new CellFacts(height, new double[]{height, height, height, height}, false, false, false);
        }

        public double top() { return top; }
        /** The collision top on the half facing side {@code side} of {@link #SIDES}. */
        public double sideTop(int side) { return sideTop[side]; }
        public boolean waterOpen() { return waterOpen; }
        public boolean fallThrough() { return fallThrough; }
        public boolean gravity() { return gravity; }

        public boolean standable() {
            return top > 0;
        }
    }

    private final int minX, minY, minZ, sizeX, sizeY, sizeZ;
    private final int[] cells;
    private final int[] below;
    private final List<CellFacts> palette = new ArrayList<>();
    private final Map<CellFacts, Integer> paletteIndex = new HashMap<>();

    /** An all-air grid covering {@code min..max} inclusive. */
    public PhysicsGrid(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        this.minX = minX;
        this.minY = minY;
        this.minZ = minZ;
        this.sizeX = maxX - minX + 1;
        this.sizeY = maxY - minY + 1;
        this.sizeZ = maxZ - minZ + 1;
        if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) throw new IllegalArgumentException("empty box");
        this.cells = new int[Math.multiplyExact(Math.multiplyExact(sizeX, sizeY), sizeZ)];
        this.below = new int[sizeX * sizeZ];
        id(CellFacts.AIR);
    }

    private int id(CellFacts f) {
        return paletteIndex.computeIfAbsent(f, k -> {
            palette.add(k);
            return palette.size() - 1;
        });
    }

    public void set(int x, int y, int z, CellFacts facts) {
        cells[index(x - minX, y - minY, z - minZ)] = id(facts);
    }

    /** Sets the block just below the box at column {@code (x, z)}, read by the gravity check. */
    public void setBelow(int x, int z, CellFacts facts) {
        below[(x - minX) * sizeZ + (z - minZ)] = id(facts);
    }

    /** Facts at world {@code (x, y, z)}; air outside the box, the below layer one block under it. */
    public CellFacts get(int x, int y, int z) {
        int lx = x - minX, ly = y - minY, lz = z - minZ;
        if (lx < 0 || lz < 0 || lx >= sizeX || lz >= sizeZ || ly >= sizeY || ly < -1) return CellFacts.AIR;
        if (ly == -1) return palette.get(below[lx * sizeZ + lz]);
        return palette.get(cells[index(lx, ly, lz)]);
    }

    public boolean inside(int x, int y, int z) {
        return x >= minX && y >= minY && z >= minZ && x < minX + sizeX && y < minY + sizeY && z < minZ + sizeZ;
    }

    private int index(int lx, int ly, int lz) {
        return (lx * sizeY + ly) * sizeZ + lz;
    }

    public int minX() { return minX; }
    public int minY() { return minY; }
    public int minZ() { return minZ; }
    public int maxX() { return minX + sizeX - 1; }
    public int maxY() { return minY + sizeY - 1; }
    public int maxZ() { return minZ + sizeZ - 1; }
    public int volume() { return cells.length; }
}
