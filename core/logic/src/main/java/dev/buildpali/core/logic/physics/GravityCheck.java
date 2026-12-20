package dev.buildpali.core.logic.physics;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds gravity blocks (sand, gravel, concrete powder) that fall as soon as the game updates them.
 *
 * <p>A gravity block falls when the cell below lets it through (air, fluid, fire, a replaceable plant); the gravity
 * blocks resting on it follow. Minecraft has no angle of repose: fallen sand stacks in its column and a sand slope
 * never slides, so only what has nothing below counts. The layer under the box comes from the world, so a build
 * resting on the ground is supported.
 */
public final class GravityCheck {

    private static final int SAMPLES = 5;

    /**
     * Blocks that fall at once ({@code direct}), blocks that fall with them ({@code following}), and the first few
     * of the direct ones ({@code {x, y, z}}).
     */
    public static final class Result {
        private final int direct, following;
        private final List<int[]> samples;

        Result(int direct, int following, List<int[]> samples) {
            this.direct = direct;
            this.following = following;
            this.samples = samples;
        }

        public int direct() { return direct; }
        public int following() { return following; }
        public List<int[]> samples() { return samples; }

        public int total() {
            return direct + following;
        }
    }

    private GravityCheck() {}

    public static Result run(PhysicsGrid grid) {
        int direct = 0, following = 0;
        List<int[]> samples = new ArrayList<>();
        for (int x = grid.minX(); x <= grid.maxX(); x++) {
            for (int z = grid.minZ(); z <= grid.maxZ(); z++) {
                boolean belowFalls = false;   // the block below this one is a gravity block that falls
                for (int y = grid.minY(); y <= grid.maxY(); y++) {
                    PhysicsGrid.CellFacts here = grid.get(x, y, z);
                    if (!here.gravity()) {
                        belowFalls = false;
                        continue;
                    }
                    if (grid.get(x, y - 1, z).fallThrough()) {
                        direct++;
                        if (samples.size() < SAMPLES) samples.add(new int[]{x, y, z});
                        belowFalls = true;
                    } else if (belowFalls) {
                        following++;
                    }
                }
            }
        }
        return new Result(direct, following, samples);
    }
}
