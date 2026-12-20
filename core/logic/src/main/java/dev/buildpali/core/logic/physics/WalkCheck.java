package dev.buildpali.core.logic.physics;

import java.util.ArrayList;
import java.util.List;

/**
 * Decides whether a player can walk over the top of a build: each step between neighbouring columns is a walk, a
 * jump or blocked.
 *
 * <p>Each column stands on its topmost block with a collision top. A step between two side-by-side columns is
 * judged by the rise going uphill (downhill is always possible, and a dome must be climbed and left): up to
 * {@link #STEP_HEIGHT} you walk (slabs, stairs), up to {@link #JUMP_HEIGHT} you jump (one full block), above that
 * the step is blocked. Climbing onto a stair counts its low half first, so a stair run is walkable.
 */
public final class WalkCheck {

    /** The player's step height: rises up to this are walked. */
    public static final double STEP_HEIGHT = 0.6;
    /** How high a jump reaches: one full block, but not a fence or a slab on a block (1.5). */
    public static final double JUMP_HEIGHT = 1.25;
    private static final double EPS = 1e-6;
    private static final int SAMPLES = 5;

    /** Kind of one step between two columns. */
    public enum Kind { WALK, JUMP, BLOCKED }

    /** One step, at the higher column's standing block, toward the lower column. */
    public static final class Step {
        private final Kind kind;
        private final int x, y, z, side;
        private final double rise;

        Step(Kind kind, int x, int y, int z, int side, double rise) {
            this.kind = kind;
            this.side = side;
            this.x = x;
            this.y = y;
            this.z = z;
            this.rise = rise;
        }

        public Kind kind() { return kind; }
        public int x() { return x; }
        public int y() { return y; }
        public int z() { return z; }
        /** Index into {@link PhysicsGrid#SIDES} of the direction from the higher column to the lower one. */
        public int side() { return side; }
        /** Height difference between the two columns. */
        public double rise() { return rise; }
    }

    /**
     * Counts of each step kind, the y range of the jump and blocked steps (by the higher block; {@code minY > maxY}
     * when there are none) and the first few positions of each.
     */
    public static final class Result {
        private final int walk, jump, blocked;
        private final int[] jumpRange, blockedRange;
        private final List<Step> jumpSamples, blockedSamples;

        Result(int walk, int jump, int blocked, int[] jumpRange, int[] blockedRange,
               List<Step> jumpSamples, List<Step> blockedSamples) {
            this.walk = walk;
            this.jump = jump;
            this.blocked = blocked;
            this.jumpRange = jumpRange;
            this.blockedRange = blockedRange;
            this.jumpSamples = jumpSamples;
            this.blockedSamples = blockedSamples;
        }

        public int walk() { return walk; }
        public int jump() { return jump; }
        public int blocked() { return blocked; }
        /** {@code {minY, maxY}} of the jump steps; min > max when there are none. */
        public int[] jumpRange() { return jumpRange.clone(); }
        public int[] blockedRange() { return blockedRange.clone(); }
        public List<Step> jumpSamples() { return jumpSamples; }
        public List<Step> blockedSamples() { return blockedSamples; }

        @Override
        public String toString() {
            return "walk=" + walk + " jump=" + jump + " blocked=" + blocked;
        }

        public int total() {
            return walk + jump + blocked;
        }

        public double fraction(Kind kind) {
            int n = kind == Kind.WALK ? walk : kind == Kind.JUMP ? jump : blocked;
            return total() == 0 ? 0 : (double) n / total();
        }
    }

    private WalkCheck() {}

    /** Classifies every step between side-by-side standing columns in {@code grid}. */
    public static Result run(PhysicsGrid grid) {
        return run(grid, null);
    }

    /** As {@link #run(PhysicsGrid)}, also handing every step to {@code each} (tests read the steps by place). */
    public static Result run(PhysicsGrid grid, java.util.function.Consumer<Step> each) {
        int sx = grid.maxX() - grid.minX() + 1, sz = grid.maxZ() - grid.minZ() + 1;
        int[] standY = new int[sx * sz];
        for (int lx = 0; lx < sx; lx++) {
            for (int lz = 0; lz < sz; lz++) {
                standY[lx * sz + lz] = topBlock(grid, grid.minX() + lx, grid.minZ() + lz);
            }
        }
        int[] counts = new int[3];
        int[] jumpRange = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        int[] blockedRange = {Integer.MAX_VALUE, Integer.MIN_VALUE};
        List<Step> jumps = new ArrayList<>();
        List<Step> blocks = new ArrayList<>();
        for (int lx = 0; lx < sx; lx++) {
            for (int lz = 0; lz < sz; lz++) {
                int ya = standY[lx * sz + lz];
                if (ya == Integer.MIN_VALUE) continue;
                // each pair once: the +X and +Z neighbours
                for (int s = 0; s < 4; s += 2) {
                    int nx = lx + PhysicsGrid.SIDES[s][0], nz = lz + PhysicsGrid.SIDES[s][1];
                    if (nx >= sx || nz >= sz) continue;
                    int yb = standY[nx * sz + nz];
                    if (yb == Integer.MIN_VALUE) continue;
                    Step step = step(grid, grid.minX() + lx, ya, grid.minZ() + lz, s,
                        grid.minX() + nx, yb, grid.minZ() + nz);
                    counts[step.kind().ordinal()]++;
                    if (step.kind() == Kind.JUMP) record(step, jumpRange, jumps);
                    if (step.kind() == Kind.BLOCKED) record(step, blockedRange, blocks);
                    if (each != null) each.accept(step);
                }
            }
        }
        return new Result(counts[0], counts[1], counts[2], jumpRange, blockedRange, jumps, blocks);
    }

    private static void record(Step step, int[] range, List<Step> samples) {
        range[0] = Math.min(range[0], step.y());
        range[1] = Math.max(range[1], step.y());
        if (samples.size() < SAMPLES) samples.add(step);
    }

    /** The y of the topmost block with something to stand on in column {@code (x, z)}, or MIN_VALUE when none. */
    static int topBlock(PhysicsGrid grid, int x, int z) {
        for (int y = grid.maxY(); y >= grid.minY(); y--) {
            if (grid.get(x, y, z).standable()) return y;
        }
        return Integer.MIN_VALUE;
    }

    /** The step between column a (moving toward side {@code sideAToB}) and column b. */
    private static Step step(PhysicsGrid grid, int ax, int ay, int az, int sideAToB, int bx, int by, int bz) {
        double ha = ay + grid.get(ax, ay, az).top();
        double hb = by + grid.get(bx, by, bz).top();
        boolean aHigher = ha >= hb;
        int hx = aHigher ? ax : bx, hy = aHigher ? ay : by, hz = aHigher ? az : bz;
        double high = Math.max(ha, hb), low = Math.min(ha, hb);
        // the higher block's half that faces the lower column: SIDES pairs (0,1) and (2,3) are opposite
        int facing = aHigher ? sideAToB : sideAToB ^ 1;
        double entry = Math.max(hy + grid.get(hx, hy, hz).sideTop(facing), low);
        entry = Math.min(entry, high);
        double rise = Math.max(entry - low, high - entry);
        Kind kind = rise <= STEP_HEIGHT + EPS ? Kind.WALK : rise <= JUMP_HEIGHT + EPS ? Kind.JUMP : Kind.BLOCKED;
        return new Step(kind, hx, hy, hz, facing, high - low);
    }
}
