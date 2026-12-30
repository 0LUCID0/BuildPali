package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.classify.ObjectScene;
import it.unimi.dsi.fastutil.ints.IntArrayList;

/**
 * Tells the natural ground from what is built of the same blocks: a house of terracotta or stone is no hill.
 *
 * <p>Land joined to the box's sides or bottom is ground. Of that, walls and roofs (masonry with air on both sides, at
 * most two thick) and floors (masonry on soil) are taken back when enough of what they touch is of blocks only people place.
 */
final class GroundFinder {

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final int[][] AXES = {{1, 0, 0}, {0, 0, 1}, {0, 1, 0}};
    /** A wall or roof is at most this thick; a natural cliff or cave roof seldom is so thin. */
    private static final int THIN = 2;
    /** Of a thing with masonry walls, at least this share is of blocks that are not ground; less with a door or window. */
    private static final double BUILT_SHARE = 0.08, HOUSE_SHARE = 0.03;

    private final ObjectScene scene;
    private final BlockRoles roles;

    GroundFinder(ObjectScene scene, BlockRoles roles) {
        this.scene = scene;
        this.roles = roles;
    }

    static boolean isLand(byte role) {
        return role == BlockRoles.GROUND || role == BlockRoles.SOIL;
    }

    /** The cells of the natural ground, walls included for now (see {@link #releaseWalls}). */
    boolean[] find() {
        boolean[] ground = new boolean[scene.cellCount()];
        IntArrayList queue = new IntArrayList();
        for (int cell = 0; cell < ground.length; cell++) {
            if (scene.onEdge(cell) && isLand(roles.role(scene.state(cell)))) {
                ground[cell] = true;
                queue.add(cell);
            }
        }
        while (!queue.isEmpty()) {
            int cell = queue.popInt();
            for (int[] d : SIDES) {
                int n = scene.neighbour(cell, d[0], d[1], d[2]);
                if (n < 0 || ground[n] || !isLand(roles.role(scene.state(n)))) continue;
                ground[n] = true;
                queue.add(n);
            }
        }
        return ground;
    }

    /** Moves the masonry of buildings from {@code ground} to {@code built}, which marks the blocks people placed. */
    void releaseWalls(boolean[] ground, boolean[] built) {
        boolean[] wall = new boolean[ground.length];
        IntArrayList walls = new IntArrayList();
        for (int cell = 0; cell < ground.length; cell++) {
            if (ground[cell] && isMasonry(cell) && (isThin(cell, ground) || isOnSoil(cell))) {
                wall[cell] = true;
                walls.add(cell);
            }
        }
        for (int i = 0; i < walls.size(); i++) {   // corners and edges, where two walls meet and neither way is thin
            for (int[] d : SIDES) {
                int n = scene.neighbour(walls.getInt(i), d[0], d[1], d[2]);
                if (n < 0 || wall[n] || !ground[n] || !isMasonry(n) || !isCorner(n, wall)) continue;
                wall[n] = true;
                walls.add(n);
            }
        }
        boolean[] seen = new boolean[ground.length];
        for (int i = 0; i < walls.size(); i++) {
            if (seen[walls.getInt(i)]) continue;
            IntArrayList thing = new IntArrayList();
            thing.add(walls.getInt(i));
            seen[walls.getInt(i)] = true;
            int placed = 0, home = 0;
            for (int k = 0; k < thing.size(); k++) {
                if (built[thing.getInt(k)]) {
                    placed++;
                    if (roles.is(scene.state(thing.getInt(k)), BlockRoles.HOME)) home++;
                }
                for (int[] d : SIDES) {
                    int n = scene.neighbour(thing.getInt(k), d[0], d[1], d[2]);
                    if (n < 0 || seen[n] || !wall[n] && !built[n]) continue;
                    seen[n] = true;
                    thing.add(n);
                }
            }
            if (placed < (home > 0 ? HOUSE_SHARE : BUILT_SHARE) * thing.size()) continue;
            for (int k = 0; k < thing.size(); k++) if (ground[thing.getInt(k)]) take(thing.getInt(k), ground, built);
        }
        takeFloors(ground, built);
    }

    private static void take(int cell, boolean[] ground, boolean[] built) {
        ground[cell] = false;
        built[cell] = true;
    }

    /** What the walls stand on and the floor between them, when it is masonry too: one layer, level with the ground. */
    private void takeFloors(boolean[] ground, boolean[] built) {
        IntArrayList floor = new IntArrayList();
        for (int cell = 0; cell < ground.length; cell++) {
            if (!ground[cell] || !isMasonry(cell)) continue;
            int above = scene.neighbour(cell, 0, 1, 0);
            if (above < 0) continue;
            if (built[above] && scene.state(above) == scene.state(cell)) floor.add(cell);
            else if (!ground[above] && !built[above] && isIndoors(above, built)) floor.add(cell);
        }
        for (int i = 0; i < floor.size(); i++) take(floor.getInt(i), ground, built);
    }

    /** Whether something built is overhead, and on at least three of the four sides, near by. */
    boolean isIndoors(int cell, boolean[] built) {
        if (!meets(cell, 0, 1, 0, 12, built)) return false;
        int sides = 0;
        for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) if (meets(cell, d[0], d[1], d[2], 24, built)) sides++;
        return sides >= 3;
    }

    private boolean meets(int from, int dx, int dy, int dz, int far, boolean[] built) {
        for (int i = 0, n = from; i < far; i++) {
            n = scene.neighbour(n, dx, dy, dz);
            if (n < 0) return false;
            if (built[n]) return true;
        }
        return false;
    }

    private boolean isMasonry(int cell) {
        return roles.is(scene.state(cell), BlockRoles.MASONRY);
    }

    /** Stone lying on dirt or grass: a floor somebody laid. */
    private boolean isOnSoil(int cell) {
        int below = scene.neighbour(cell, 0, -1, 0);
        return below >= 0 && roles.role(scene.state(below)) == BlockRoles.SOIL;
    }

    private boolean isThin(int cell, boolean[] ground) {
        for (int[] a : AXES) {
            int run = 1 + run(cell, a[0], a[1], a[2], ground) + run(cell, -a[0], -a[1], -a[2], ground);
            if (run <= THIN) return true;
        }
        return false;
    }

    /** How many cells of ground follow that way, up to one more than a wall is thick; the box's edge counts as more ground. */
    private int run(int cell, int dx, int dy, int dz, boolean[] ground) {
        int n = cell;
        for (int i = 0; i <= THIN; i++) {
            n = scene.neighbour(n, dx, dy, dz);
            if (n < 0) return THIN + 1;
            if (!ground[n]) return i;
        }
        return THIN + 1;
    }

    private boolean isCorner(int cell, boolean[] wall) {
        int walls = 0, open = 0;
        for (int[] d : SIDES) {
            int n = scene.neighbour(cell, d[0], d[1], d[2]);
            if (n >= 0 && wall[n]) walls++;
            else if (n >= 0 && !isLand(roles.role(scene.state(n)))) open++;
        }
        return walls >= 2 && open >= 1;
    }
}
