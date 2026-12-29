package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.classify.ObjectScene;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.ArrayList;
import java.util.List;

/** Finds the paths of a scene: blocks laid in or flat on the ground under the open sky, in long narrow stretches. */
final class PathFinder {

    private static final int MIN_LENGTH = 10;
    /** Cells further than this from the edge are a square's or a floor's, not a path's. */
    private static final int HALF_WIDTH = 4;
    private static final int MIN_CELLS = 10;

    private final ObjectScene scene;
    private final BlockRoles roles;
    private final GroundFinder land;
    private final boolean[] ground, built;

    PathFinder(ObjectScene scene, BlockRoles roles, GroundFinder land, boolean[] ground, boolean[] built) {
        this.scene = scene;
        this.roles = roles;
        this.land = land;
        this.ground = ground;
        this.built = built;
    }

    /** The paths; their cells are no longer in {@code ground} or {@code built}. */
    List<ClassifiedObject> take() {
        boolean[] laid = new boolean[ground.length], sure = new boolean[ground.length];
        for (int cell = 0; cell < laid.length; cell++) {
            int state = scene.state(cell);
            if (state == 0 || !isOpen(cell)) continue;
            if (ground[cell]) {
                sure[cell] = roles.is(state, BlockRoles.TRODDEN);
                laid[cell] = sure[cell] || roles.is(state, BlockRoles.LOOSE);
            } else if (built[cell]) {
                int below = scene.neighbour(cell, 0, -1, 0);
                sure[cell] = laid[cell] = below >= 0 && ground[below] && roles.role(state) == BlockRoles.OTHER
                    && (roles.is(state, BlockRoles.FLAT) || isLevelWithGround(cell)) && !land.isIndoors(cell, built);
            }
        }
        joinAcross(laid);
        List<ClassifiedObject> paths = new ArrayList<>();
        boolean[] seen = new boolean[laid.length];
        for (int cell = 0; cell < laid.length; cell++) {
            if (!laid[cell] || seen[cell]) continue;
            IntArrayList stretch = spread(cell, laid, seen);
            ClassifiedObject path = stretch.size() < MIN_CELLS ? null : judge(stretch, laid, sure);
            if (path == null) continue;
            paths.add(path);
            for (int c : path.cells()) ground[c] = built[c] = false;
        }
        return paths;
    }

    /** Stones among the cobbles: masonry in the ground with path on two sides is part of it. */
    private void joinAcross(boolean[] laid) {
        IntArrayList more = new IntArrayList();
        for (int cell = 0; cell < laid.length; cell++) {
            if (laid[cell] || !ground[cell] || !roles.is(scene.state(cell), BlockRoles.MASONRY) || !isOpen(cell)) continue;
            int beside = 0;
            for (int d = 0; d < 4; d++) if (beside(cell, d, laid) >= 0) beside++;
            if (beside >= 2) more.add(cell);
        }
        for (int i = 0; i < more.size(); i++) laid[more.getInt(i)] = true;
    }

    private ClassifiedObject judge(IntArrayList stretch, boolean[] laid, boolean[] sure) {
        int placed = 0, atWall = 0, inner = 0;
        for (int i = 0; i < stretch.size(); i++) {
            int cell = stretch.getInt(i);
            if (sure[cell]) placed++;
            if (touchesWall(cell, laid)) atWall++;
            if (isInner(cell, laid)) inner++;
        }
        int n = stretch.size();
        if (atWall > 0.5 * n || inner > 0.1 * n) return null;   // the footing of a house; a square
        // from anywhere to the far end, and from there to the other: its length
        int length = far(far(stretch.getInt(0), laid, false), laid, true);
        double width = (double) n / length;
        boolean byHand = placed >= 0.2 * n;
        if (length < (byHand ? MIN_LENGTH : 2 * MIN_LENGTH) || length < 2.5 * Math.min(width, 2 * HALF_WIDTH)) return null;
        if (!byHand && width > 4) return null;   // a gravel bank
        int[] cells = stretch.toIntArray();
        return new ClassifiedObject(VoxelObjectType.ROAD_PATH, byHand ? ObjectOrigin.BUILT : ObjectOrigin.UNKNOWN,
            BuiltSplitter.mainMaterial(scene, roles, cells), byHand ? 0.85 : 0.4, cells, null);
    }

    /** With {@code steps} how many steps it is to the far end, else the far end itself. */
    private int far(int from, boolean[] laid, boolean steps) {
        Int2IntOpenHashMap at = new Int2IntOpenHashMap();
        IntArrayList queue = new IntArrayList();
        queue.add(from);
        at.put(from, 1);
        int last = from;
        for (int i = 0; i < queue.size(); i++) {
            last = queue.getInt(i);
            for (int d = 0; d < 8; d++) {
                int n = beside(last, d, laid);
                if (n < 0 || at.containsKey(n)) continue;
                at.put(n, at.get(last) + 1);
                queue.add(n);
            }
        }
        return steps ? at.get(last) : last;
    }

    private IntArrayList spread(int from, boolean[] laid, boolean[] seen) {
        IntArrayList all = new IntArrayList();
        all.add(from);
        seen[from] = true;
        for (int i = 0; i < all.size(); i++) {
            for (int d = 0; d < 8; d++) {
                int n = beside(all.getInt(i), d, laid);
                if (n < 0 || seen[n]) continue;
                seen[n] = true;
                all.add(n);
            }
        }
        return all;
    }

    private static final int[][] ROUND = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    /** The marked cell beside this one, level with it or a step up or down; -1 for none. */
    private int beside(int cell, int direction, boolean[] marked) {
        int[] d = ROUND[direction];
        for (int dy = 0; dy <= 2; dy++) {
            int n = scene.neighbour(cell, d[0], dy == 2 ? -1 : dy, d[1]);
            if (n >= 0 && marked[n]) return n;
        }
        return -1;
    }

    private boolean isInner(int cell, boolean[] laid) {
        for (int d = 0; d < 4; d++) {
            int n = cell;
            for (int i = 0; i < HALF_WIDTH; i++) {
                n = beside(n, d, laid);
                if (n < 0) return false;
            }
        }
        return true;
    }

    private boolean touchesWall(int cell, boolean[] laid) {
        for (int d = 0; d < 4; d++) {
            int n = scene.neighbour(cell, ROUND[d][0], 1, ROUND[d][1]);
            if (n >= 0 && built[n] && !laid[n]) return true;
        }
        return false;
    }

    private boolean isOpen(int cell) {
        int above = scene.neighbour(cell, 0, 1, 0);
        if (above < 0) return false;
        byte role = roles.role(scene.state(above));
        return role == BlockRoles.AIR || role == BlockRoles.COVER || role == BlockRoles.CROWN || role == BlockRoles.PLACED_CROWN
            || roles.is(scene.state(above), BlockRoles.FLAT);
    }

    /** Whether ground lies beside it at its own height, with nothing on that: it is laid in the ground, not on it. */
    private boolean isLevelWithGround(int cell) {
        for (int reach = 1; reach <= HALF_WIDTH; reach++) for (int d = 0; d < 4; d++) {
            int n = scene.neighbour(cell, ROUND[d][0] * reach, 0, ROUND[d][1] * reach);
            if (n >= 0 && ground[n] && isOpen(n)) return true;
        }
        return false;
    }
}
