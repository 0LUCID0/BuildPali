package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Takes the trees of a scene apart: one trunk each, and every crown block with the trunk it is nearest to.
 *
 * <p>Parts:
 * <ul>
 *   <li>trunks: logs that touch (corners too), divided when they stand on the ground in several places;</li>
 *   <li>crowns: all trunks spread through the leaves at once, so a leaf goes to the first to reach it;</li>
 *   <li>what hangs on a tree, and what each one is and how sure that is.</li>
 * </ul>
 */
final class TreeSplitter {

    /** A trunk stands on at most this many blocks (2x2 for the big trees, more on a slope); a log wall on many. */
    private static final int MAX_FOOT = 6;
    private static final int[][] SIDES = {{0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};
    private static final int[][] ROUND = VoxelInstanceSegmenter.ROUND;
    private static final String[] FACES = {"up", "north", "south", "east", "west"};
    private static final int[][] FACE_SIDES = {{0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}};

    /** One tree while it is put together. */
    private static final class Tree {
        final String wood;
        final boolean standing;
        final boolean onSoil;
        final IntArrayList cells = new IntArrayList();
        final Map<String, Integer> crownKinds = new HashMap<>();
        /** The kind of leaves that are its own: a jungle bush has oak leaves, an azalea stands on oak. */
        String leaves;
        int grown, placed;

        Tree(String wood, boolean standing, boolean onSoil) {
            this.wood = wood;
            this.standing = standing;
            this.onSoil = onSoil;
        }

        int crown() { return grown + placed; }
    }

    private final ObjectScene scene;
    private final BlockRoles roles;
    /** Per cell, 1 + the index in {@link #trees} of the tree it belongs to; 0 for none. */
    private final int[] owner;
    private final List<Tree> trees = new ArrayList<>();
    /** Logs up in the air, touching no standing trunk: a dark oak has some inside its crown. */
    private final List<IntArrayList> loose = new ArrayList<>();
    private final List<String> looseWood = new ArrayList<>();
    private final boolean[] inAir;

    TreeSplitter(ObjectScene scene, BlockRoles roles) {
        this.scene = scene;
        this.roles = roles;
        this.owner = new int[scene.cellCount()];
        this.inAir = new boolean[scene.cellCount()];
    }

    /** The trees; {@link #isTaken} then says which cells they have. */
    List<ClassifiedObject> split() {
        findTrunks();
        spreadCrowns();
        for (int i = 0; i < loose.size(); i++) {   // no standing tree has these: a tree whose trunk is out of the box
            IntArrayList logs = loose.get(i);
            if (owner[logs.getInt(0)] != 0) continue;
            trees.add(new Tree(looseWood.get(i), false, false));
            for (int c = 0; c < logs.size(); c++) if (owner[logs.getInt(c)] == 0) take(logs.getInt(c), trees.size() - 1);
        }
        spreadCrowns();
        List<ClassifiedObject> found = new ArrayList<>();
        for (int i = 0; i < trees.size(); i++) if (trees.get(i).crown() == 0) release(i);
        attach(BlockRoles.ROOT, ROUND);
        takeHanging();
        for (Tree t : trees) if (t.crown() > 0) found.add(describe(t));
        return found;
    }

    boolean isTaken(int cell) { return owner[cell] != 0; }

    private byte role(int cell) { return roles.role(scene.state(cell)); }

    private String kind(int cell) { return roles.kind(scene.state(cell)); }

    // ---- trunks ----

    private void findTrunks() {
        boolean[] seen = new boolean[scene.cellCount()];
        for (int cell = 0; cell < seen.length; cell++) {
            if (seen[cell] || role(cell) != BlockRoles.TRUNK) continue;
            String wood = kind(cell);
            IntArrayList logs = new IntArrayList();
            logs.add(cell);
            seen[cell] = true;
            for (int i = 0; i < logs.size(); i++) {
                for (int[] d : ROUND) {
                    int n = scene.neighbour(logs.getInt(i), d[0], d[1], d[2]);
                    if (n < 0 || seen[n] || role(n) != BlockRoles.TRUNK || !kind(n).equals(wood)) continue;
                    seen[n] = true;
                    logs.add(n);
                }
            }
            addTrunks(wood, logs);
        }
    }

    private void addTrunks(String wood, IntArrayList logs) {
        if (carriesBuilding(logs) || isFrame(logs, 2)) return;
        List<IntArrayList> feet = feet(logs);
        if (feet == null) return;
        if (feet.isEmpty()) {
            if (isFrame(logs, 1)) return;   // a roof of logs lies on its walls
            loose.add(logs);
            looseWood.add(wood);
            for (int i = 0; i < logs.size(); i++) inAir[logs.getInt(i)] = true;
            return;
        }
        IntArrayList queue = new IntArrayList();
        for (IntArrayList foot : feet) {
            boolean soil = false;
            for (int i = 0; i < foot.size(); i++) {
                int below = scene.neighbour(foot.getInt(i), 0, -1, 0);
                soil |= below < 0 || role(below) == BlockRoles.SOIL || role(below) == BlockRoles.ROOT;
            }
            trees.add(new Tree(wood, true, soil));
            for (int i = 0; i < foot.size(); i++) {
                take(foot.getInt(i), trees.size() - 1);
                queue.add(foot.getInt(i));
            }
        }
        for (int i = 0; i < queue.size(); i++) {
            int cell = queue.getInt(i);
            for (int[] d : ROUND) {
                int n = scene.neighbour(cell, d[0], d[1], d[2]);
                if (n < 0 || owner[n] != 0 || role(n) != BlockRoles.TRUNK || !kind(n).equals(wood)) continue;
                take(n, owner[cell] - 1);
                queue.add(n);
            }
        }
    }

    /** Whether something built rests on the highest of these logs: a post or a wall, not a trunk. */
    private boolean carriesBuilding(IntArrayList logs) {
        int top = Integer.MIN_VALUE;
        for (int i = 0; i < logs.size(); i++) top = Math.max(top, scene.y(logs.getInt(i)));
        for (int i = 0; i < logs.size(); i++) {
            int above = scene.y(logs.getInt(i)) == top ? scene.neighbour(logs.getInt(i), 0, 1, 0) : -1;
            if (above >= 0 && !scene.isAir(above) && role(above) == BlockRoles.OTHER) return true;
        }
        return false;
    }

    /**
     * Whether walls or a roof join these logs on {@code sides} sides: the frame of a house. One wall may only
     * stand beside a tree, and a trunk with a path round its foot still has its crown. */
    private boolean isFrame(IntArrayList logs, int sides) {
        int joined = 0, leafy = 0;
        for (int i = 0; i < logs.size(); i++) {
            int walls = 0;
            boolean crown = false;
            for (int[] d : SIDES) {
                int n = scene.neighbour(logs.getInt(i), d[0], d[1], d[2]);
                if (n >= 0 && role(n) == BlockRoles.OTHER) walls++;
                if (n >= 0 && role(n) == BlockRoles.CROWN) crown = true;
            }
            if (walls >= sides) joined++;
            if (crown) leafy++;
        }
        return joined >= 0.2 * logs.size() && joined > leafy;
    }

    private void take(int cell, int tree) {
        owner[cell] = tree + 1;
        trees.get(tree).cells.add(cell);
    }

    /**
     * Where these logs stand on the ground, each place as one group; a branch that only touches it does not count.
     * Null when one place is too long for a trunk: a log wall.
     */
    private List<IntArrayList> feet(IntArrayList logs) {
        IntArrayList upright = new IntArrayList(), any = new IntArrayList();
        for (int i = 0; i < logs.size(); i++) {
            int cell = logs.getInt(i);
            int below = scene.neighbour(cell, 0, -1, 0);
            byte under = below < 0 ? BlockRoles.GROUND : role(below);
            if (under != BlockRoles.GROUND && under != BlockRoles.SOIL && under != BlockRoles.ROOT) continue;
            any.add(cell);
            String axis = scene.block(scene.state(cell)).getProperties().get("axis");
            int above = scene.neighbour(cell, 0, 1, 0);
            if ((axis == null || axis.equals("y")) && above >= 0 && role(above) == BlockRoles.TRUNK) upright.add(cell);
        }
        List<IntArrayList> places = groups(any);
        for (IntArrayList place : places) if (place.size() > MAX_FOOT) return null;
        return upright.isEmpty() ? places : groups(upright);
    }

    private List<IntArrayList> groups(IntArrayList from) {
        List<IntArrayList> groups = new ArrayList<>();
        boolean[] grouped = new boolean[from.size()];
        for (int i = 0; i < from.size(); i++) {
            if (grouped[i]) continue;
            grouped[i] = true;
            IntArrayList group = new IntArrayList();
            group.add(from.getInt(i));
            for (int g = 0; g < group.size(); g++) {
                for (int j = 0; j < from.size(); j++) {
                    if (grouped[j] || !beside(group.getInt(g), from.getInt(j))) continue;
                    grouped[j] = true;
                    group.add(from.getInt(j));
                }
            }
            groups.add(group);
        }
        return groups;
    }

    private boolean beside(int a, int b) {
        return Math.abs(scene.x(a) - scene.x(b)) + Math.abs(scene.z(a) - scene.z(b)) == 1 && Math.abs(scene.y(a) - scene.y(b)) <= 1;
    }

    // ---- crowns ----

    private void spreadCrowns() {
        spreadCrown(BlockRoles.CROWN);
        // a tree somebody built has placed leaves only; a grown tree does not take the hedge beside it
        spreadCrown(BlockRoles.PLACED_CROWN);
    }

    /**
     * Gives the crown blocks of {@code role} to the trees, nearest first: to a tree with such leaves when one reaches
     * them, by the sides or else by a corner (the cap of a mushroom), and what is left to any.
     */
    private void spreadCrown(byte role) {
        boolean[] from = new boolean[trees.size()];
        for (int i = 0; i < from.length; i++) {
            from[i] = trees.get(i).crown() == 0;
            if (from[i]) trees.get(i).leaves = leavesOf(trees.get(i), role);
        }
        int[] steps = new int[owner.length];
        spread(role, from, steps, SIDES, true);
        boolean[] crowned = from.clone();   // a post with a leaf at its corner is no tree
        for (int i = 0; i < from.length; i++) crowned[i] &= trees.get(i).crown() > 0;
        spread(role, crowned, steps, ROUND, true);
        spread(role, from, steps, SIDES, false);
        spread(role, from, steps, ROUND, false);
    }

    /**
     * The kind of leaves a tree has: its own species when such leaves touch its logs, else the kind that lies on top of
     * them. Leaves of another species at its side only are a neighbour's, and may well touch a house.
     */
    private String leavesOf(Tree tree, byte role) {
        Map<String, Integer> above = new HashMap<>();
        for (int c = 0; c < tree.cells.size(); c++) {
            for (int[] d : SIDES) {
                int n = scene.neighbour(tree.cells.getInt(c), d[0], d[1], d[2]);
                if (n < 0 || role(n) != role) continue;
                if (kind(n).equals(tree.wood)) return tree.wood;
                if (d[1] > 0) above.merge(kind(n), 1, Integer::sum);
            }
        }
        return above.isEmpty() ? tree.wood : Collections.max(above.entrySet(), Map.Entry.comparingByValue()).getKey();
    }

    private void spread(byte role, boolean[] from, int[] steps, int[][] around, boolean ownSpecies) {
        List<IntArrayList> waves = new ArrayList<>();
        for (int i = 0; i < from.length; i++) {
            if (!from[i]) continue;
            IntArrayList cells = trees.get(i).cells;
            for (int c = 0; c < cells.size(); c++) wave(waves, steps[cells.getInt(c)]).add(cells.getInt(c));
        }
        for (int s = 0; s < waves.size(); s++) {
            IntArrayList now = waves.get(s);
            for (int i = 0; i < now.size(); i++) {
                int cell = now.getInt(i);
                Tree tree = trees.get(owner[cell] - 1);
                for (int[] d : around) {
                    int n = scene.neighbour(cell, d[0], d[1], d[2]);
                    if (n < 0 || owner[n] != 0) continue;
                    boolean log = role(n) == BlockRoles.TRUNK && inAir[n];
                    if (!log && role(n) != role || log && !kind(n).equals(tree.wood)
                        || !log && ownSpecies && !kind(n).equals(tree.leaves)) continue;
                    take(n, owner[cell] - 1);
                    steps[n] = s + 1;
                    if (log) { wave(waves, s + 1).add(n); continue; }
                    if (role == BlockRoles.CROWN) tree.grown++; else tree.placed++;
                    if (!kind(n).isEmpty()) tree.crownKinds.merge(kind(n), 1, Integer::sum);
                    wave(waves, s + 1).add(n);
                }
            }
        }
    }

    private static IntArrayList wave(List<IntArrayList> waves, int step) {
        while (waves.size() <= step) waves.add(new IntArrayList());
        return waves.get(step);
    }

    // ---- the rest of a tree ----

    /** Logs without a crown are no tree: their cells are free again. */
    private void release(int tree) {
        IntArrayList cells = trees.get(tree).cells;
        for (int i = 0; i < cells.size(); i++) owner[cells.getInt(i)] = 0;
        cells.clear();
    }

    private void takeHanging() {
        // a vine belongs to what it clings to; the ones below it hang from it
        for (int cell = owner.length - 1; cell >= 0; cell--) {
            if (owner[cell] != 0 || role(cell) != BlockRoles.HANGING) continue;
            Map<String, String> faces = scene.block(scene.state(cell)).getProperties();
            for (int f = 0; f < FACES.length && owner[cell] == 0; f++) {
                if (!"true".equals(faces.get(FACES[f]))) continue;
                int on = scene.neighbour(cell, FACE_SIDES[f][0], FACE_SIDES[f][1], FACE_SIDES[f][2]);
                if (on >= 0 && owner[on] != 0 && role(on) != BlockRoles.HANGING) take(cell, owner[on] - 1);
            }
        }
        attach(BlockRoles.HANGING, SIDES);
        for (int i = 0; i < trees.size(); i++) {
            IntArrayList cells = trees.get(i).cells;
            for (int c = 0, n = cells.size(); c < n; c++) {   // snow or a moss carpet lying on it
                int above = scene.neighbour(cells.getInt(c), 0, 1, 0);
                if (above >= 0 && owner[above] == 0 && role(above) == BlockRoles.COVER) take(above, i);
            }
        }
    }

    /** Gives the blocks of {@code role} that touch a tree to it, all trees a step at a time. */
    private void attach(byte role, int[][] around) {
        IntArrayList queue = new IntArrayList();
        for (Tree t : trees) queue.addAll(t.cells);
        for (int i = 0; i < queue.size(); i++) {
            int cell = queue.getInt(i);
            for (int[] d : around) {
                int n = scene.neighbour(cell, d[0], d[1], d[2]);
                if (n < 0 || owner[n] != 0 || role(n) != role) continue;
                take(n, owner[cell] - 1);
                queue.add(n);
            }
        }
    }

    private ClassifiedObject describe(Tree t) {
        boolean built = t.placed > t.grown;
        String kind = t.wood;
        int most = 0;
        for (Map.Entry<String, Integer> e : t.crownKinds.entrySet()) {
            if (e.getValue() > most || e.getValue() == most && e.getKey().compareTo(kind) < 0) {
                kind = e.getKey();
                most = e.getValue();
            }
        }
        double sure = built ? 0.7 : 0.95;
        // fungus caps never say who placed them, unlike leaves
        if (t.wood.equals("crimson") || t.wood.equals("warped")) sure = Math.min(sure, 0.6);
        if (!t.standing) sure -= 0.35; else if (!t.onSoil) sure -= 0.25;
        if (t.crown() < 4) sure -= 0.2;
        return new ClassifiedObject(VoxelObjectType.TREE, built ? ObjectOrigin.BUILT : ObjectOrigin.NATURAL, kind, sure,
            t.cells.toIntArray(), null);
    }
}
