package dev.buildpali.core.logic.edit.pattern;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.edit.pattern.PatternContext;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.MaskFunctions;
import dev.buildpali.core.logic.edit.mask.ReadDistance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * {@code spaced(distance,pattern)}: scattered cells that are never closer than {@code distance} to each other, where
 * {@code scatter} rolls every cell alone and leaves clumps and gaps.
 *
 * <p>Space is cut into blocks half a distance wide with one candidate cell each. A candidate stands when no candidate that
 * comes before it (by a hash of its place and the command's seed) stands too close, so whether a cell is chosen follows
 * from its position alone: any order and any number of threads give the same cells. {@code spaced2d} measures across x and
 * z only and chooses whole columns, for things on the ground.</p>
 */
public final class SpacedPattern implements Pattern {

    /** The widest spacing taken. */
    public static final int MAX_DISTANCE = 1000;

    private final double distance;
    private final boolean columns;
    private final Pattern inner;
    private final int side;
    private final int reach;
    private final long salt;
    private final ThreadLocal<Decided> decided = ThreadLocal.withInitial(Decided::new);

    public SpacedPattern(double distance, boolean columns, Pattern inner) {
        this.distance = distance;
        this.columns = columns;
        this.inner = inner;
        // below 2 neighbours may be diagonal, so every cell has to be a candidate; from 2 on one in eight is enough
        this.side = distance < 2 ? 1 : Math.max(2, (int) Math.ceil(distance / 2));
        this.reach = (int) Math.ceil((distance + side - 1) / side);
        this.salt = PositionRandom.salt(getId(), inner.toString());
    }

    /** What one thread has decided lately: neighbouring cells ask about the same candidates again and again. */
    private static final class Decided {
        private static final int SLOTS = 1 << 14;
        private long seed;
        private final long[] keys = new long[SLOTS];
        private final byte[] answers = new byte[SLOTS];   // 0 nothing yet, 1 no, 2 yes

        private static long key(Candidate c) {
            return (c.bx & 0x3FFFFFFL) << 38 | (c.bz & 0x3FFFFFFL) << 12 | c.by & 0xFFFL;
        }

        private static int slot(long key) {
            return (int) PositionRandom.mix(key) & SLOTS - 1;
        }

        byte get(long seed, long key) {
            if (seed != this.seed) {
                this.seed = seed;
                Arrays.fill(answers, (byte) 0);
            }
            int slot = slot(key);
            return keys[slot] == key ? answers[slot] : 0;
        }

        void put(long key, boolean stands) {
            int slot = slot(key);
            keys[slot] = key;
            answers[slot] = (byte) (stands ? 2 : 1);
        }
    }

    /** One block's candidate cell and its place in the order. */
    private final class Candidate {
        final int bx, by, bz, x, y, z;
        final long order;

        Candidate(int bx, int by, int bz, long order) {
            this.bx = bx;
            this.by = by;
            this.bz = bz;
            this.order = order;
            long place = PositionRandom.next(order, 0);
            this.x = bx * side + (int) ((place & 0xFFFF) * side >>> 16);
            this.y = columns ? 0 : by * side + (int) ((place >>> 16 & 0xFFFF) * side >>> 16);
            this.z = bz * side + (int) ((place >>> 32 & 0xFFFF) * side >>> 16);
        }
    }

    /** Whether {@code a} is decided before {@code b}: a fixed order of all blocks, their place breaking a tie. */
    private static boolean before(long a, int ax, int ay, int az, Candidate b) {
        if (a != b.order) return a > b.order;
        if (ax != b.bx) return ax > b.bx;
        return ay != b.by ? ay > b.by : az > b.bz;
    }

    private boolean stands(long seed, Candidate c) {
        Decided known = decided.get();
        long key = Decided.key(c);
        byte answer = known.get(seed, key);
        if (answer == 0) {
            boolean stands = decide(seed, c);
            known.put(key, stands);
            return stands;
        }
        return answer == 2;
    }

    private boolean decide(long seed, Candidate c) {
        List<Candidate> rivals = new ArrayList<>();
        int up = columns ? 0 : reach;
        for (int bx = c.bx - reach; bx <= c.bx + reach; bx++) {
            for (int by = c.by - up; by <= c.by + up; by++) {
                for (int bz = c.bz - reach; bz <= c.bz + reach; bz++) {
                    long order = PositionRandom.hash(seed, salt, bx, by, bz);
                    if (!before(order, bx, by, bz, c)) continue;   // the candidate itself too
                    Candidate o = new Candidate(bx, by, bz, order);
                    double x = o.x - c.x, y = o.y - c.y, z = o.z - c.z;
                    if (x * x + y * y + z * z < distance * distance) rivals.add(o);
                }
            }
        }
        // the first in the order is the likeliest to stand and the cheapest to decide
        rivals.sort((a, b) -> a == b ? 0 : before(a.order, a.bx, a.by, a.bz, b) ? -1 : 1);
        for (Candidate o : rivals) if (stands(seed, o)) return false;
        return true;
    }

    /** Whether the cell is one of the chosen ones. */
    boolean chosen(long seed, int x, int y, int z) {
        int bx = Math.floorDiv(x, side), by = columns ? 0 : Math.floorDiv(y, side), bz = Math.floorDiv(z, side);
        Candidate c = new Candidate(bx, by, bz, PositionRandom.hash(seed, salt, bx, by, bz));
        return c.x == x && (columns || c.y == y) && c.z == z && stands(seed, c);
    }

    @Override
    public String getId() {
        return columns ? "spaced2d" : "spaced";
    }

    @Override
    public boolean readsCurrentBlock() {
        return inner.readsCurrentBlock();
    }

    @Override
    public boolean needsAllCells() {
        return inner.needsAllCells();
    }

    @Override
    public int readDistance() {
        return ReadDistance.of(inner);
    }

    @Override
    public Block apply(PatternContext ctx, BlockPos3i pos, Block currentBlock) {
        return chosen(PositionRandom.seedOf(ctx), pos.getX(), pos.getY(), pos.getZ()) ? inner.apply(ctx, pos, currentBlock) : currentBlock;
    }

    @Override
    public String toString() {
        return getId() + "(" + MaskFunctions.formatNum(distance) + "," + inner + ")";
    }
}
