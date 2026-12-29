package dev.buildpali.core.logic.edit.mask;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code near(mask,distance)}: cells with a match no farther than {@code distance} blocks away (straight, centre to centre);
 * a matching cell is at distance 0 and passes too.
 */
public final class NearMask implements WorldAwareMask {

    /** The farthest distance taken: a cell with no match reads the whole ball, about 4,200 cells at 10. */
    public static final int MAX_DISTANCE = 10;

    private final Mask inner;
    private final double distance;
    private final int[][] cells;
    private WorldAccessor world;

    public NearMask(Mask inner, double distance) {
        this.inner = inner;
        this.distance = distance;
        int r = (int) distance;
        List<int[]> ball = new ArrayList<>();
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    int d = x * x + y * y + z * z;
                    if (d > 0 && d <= distance * distance) ball.add(new int[]{x, y, z, d});
                }
            }
        }
        ball.sort((a, b) -> Integer.compare(a[3], b[3]));   // nearest first: most cells end early
        this.cells = ball.toArray(new int[0][]);
    }

    @Override
    public void bindWorld(WorldAccessor accessor) {
        this.world = accessor;
        WorldAwareMask.bindIfAware(inner, accessor);
    }

    @Override
    public boolean isWorldBound() {
        return world != null;
    }

    @Override
    public int readDistance() {
        return ReadDistance.plus((int) distance, inner.readDistance());
    }

    @Override
    public boolean test(BlockPos3i pos, String currentBlockId) {
        if (world == null) return true;   // unbound: pass, like the other neighbour masks
        if (inner.test(pos, currentBlockId)) return true;
        for (int[] c : cells) {
            BlockPos3i n = BlockPos3i.of(pos.getX() + c[0], pos.getY() + c[1], pos.getZ() + c[2]);
            String id = world.getBlockAt(n);
            if (inner.test(n, id != null ? id : "minecraft:air")) return true;
        }
        return false;
    }

    @Override
    public String toString() {
        return "near(" + inner + "," + MaskFunctions.formatNum(distance) + ")";
    }
}
