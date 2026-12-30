package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Groups what people built into things and says what each is: building, circuit, decoration, or a tree made by hand.
 *
 * <p>Parts:
 * <ul>
 *   <li>groups: blocks that touch, corners too, with what stands inside a house counted to the house;</li>
 *   <li>placed leaves: with their trunk a hand-built tree, on a house part of it, else a hedge or bush;</li>
 *   <li>types, by the blocks a thing has and the room it encloses.</li>
 * </ul>
 */
final class BuiltSplitter {

    private static final int MIN_CELLS = 3;
    /** A boulder or a curtain of vines may hold a stray block; a wall with moss in it holds more. */
    private static final double WILD_SHARE = 0.9;
    /** Placed leaves and what holds them are a tree from this size on. */
    private static final int MIN_CROWN = 20;
    private static final int BUILDING = 150, SMALL_BUILDING = 40, LONG = 12, TENT = 28, MIN_ROOM = 6;

    /** One group and what its blocks say. */
    private final class Thing {
        IntArrayList cells;
        boolean gone;
        int circuit, machine, home, fence, land, wild, room;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        Thing(int[] of) {
            cells = new IntArrayList(of);
            for (int c : of) {
                int s = scene.state(c);
                if (roles.is(s, BlockRoles.CIRCUIT)) circuit++;
                if (roles.is(s, BlockRoles.MACHINE)) machine++;
                if (roles.is(s, BlockRoles.HOME)) home++;
                if (roles.is(s, BlockRoles.FENCE)) fence++;
                if (roles.is(s, BlockRoles.WILD)) wild++;
                if (GroundFinder.isLand(roles.role(s))) land++;
                minX = Math.min(minX, scene.x(c));
                maxX = Math.max(maxX, scene.x(c));
                minZ = Math.min(minZ, scene.z(c));
                maxZ = Math.max(maxZ, scene.z(c));
                int a = scene.neighbour(c, 0, -1, 0), b = a < 0 ? -1 : scene.neighbour(a, 0, -1, 0);
                if (b >= 0 && isFree(a) && isFree(b)) room++;   // a roof with space to stand below
            }
        }

        int size() { return cells.size(); }
        int length() { return Math.max(maxX - minX, maxZ - minZ) + 1; }
    }

    private final ObjectScene scene;
    private final BlockRoles roles;

    BuiltSplitter(ObjectScene scene, BlockRoles roles) {
        this.scene = scene;
        this.roles = roles;
    }

    private boolean isFree(int cell) {
        byte role = roles.role(scene.state(cell));
        return role == BlockRoles.AIR || role == BlockRoles.COVER;
    }

    /** The things among the marked cells; {@code trees} may grow by what is part of a hand-built one. */
    List<ClassifiedObject> split(boolean[] built, boolean[] leaves, List<ClassifiedObject> trees) {
        int[] at = new int[built.length];   // 1 + index of the group a cell is in
        List<Thing> things = new ArrayList<>();
        for (int[] cells : VoxelInstanceSegmenter.clusters(scene, built, 1, true)) things.add(new Thing(cells));
        for (int i = 0; i < things.size(); i++) mark(at, things.get(i), i);

        for (int i = 0; i < trees.size(); i++) {
            if (trees.get(i).origin() == ObjectOrigin.BUILT) trees.set(i, withRest(trees.get(i), things, at));
        }
        List<ClassifiedObject> found = new ArrayList<>();
        for (int[] crown : VoxelInstanceSegmenter.clusters(scene, leaves, MIN_CELLS, true)) placeCrown(crown, things, at, found);
        moveIndoors(things, at);
        boolean[] lying = new boolean[built.length];
        for (Thing t : things) {
            if (t.gone || t.size() < MIN_CELLS) continue;
            ClassifiedObject what = describe(t);
            if (what.type() == VoxelObjectType.TERRAIN_FEATURE) { found.add(what); continue; }
            IntArrayList cells = new IntArrayList(what.cells());
            for (int c : what.cells()) {   // the snow on its roof goes with it
                int above = scene.neighbour(c, 0, 1, 0);
                if (above < 0 || lying[above] || !roles.is(scene.state(above), BlockRoles.SNOW)) continue;
                lying[above] = true;
                cells.add(above);
            }
            found.add(cells.size() == what.cellCount() ? what : new ClassifiedObject(what.type(), what.origin(), what.kind(),
                what.confidence(), cells.toIntArray(), null));
        }
        return found;
    }

    private static void mark(int[] at, Thing t, int index) {
        for (int c = 0; c < t.size(); c++) at[t.cells.getInt(c)] = index + 1;
    }

    /** The groups that touch these cells, by how many contacts. */
    private Map<Integer, Integer> touching(int[] cells, int[] at) {
        Map<Integer, Integer> n = new HashMap<>();
        for (int c : cells) {
            for (int[] d : VoxelInstanceSegmenter.ROUND) {
                int b = scene.neighbour(c, d[0], d[1], d[2]);
                if (b >= 0 && at[b] != 0) n.merge(at[b] - 1, 1, Integer::sum);
            }
        }
        return n;
    }

    /** Whether a group can be the trunk or branches of a crown this big: thin, and nothing a house has. */
    private boolean isTrunk(Thing t, int crown) {
        return !t.gone && t.home == 0 && t.circuit == 0 && t.size() <= 0.5 * crown && t.size() <= 200;
    }

    private ClassifiedObject withRest(ClassifiedObject tree, List<Thing> things, int[] at) {
        IntArrayList cells = new IntArrayList(tree.cells());
        for (int i : touching(tree.cells(), at).keySet()) {
            Thing t = things.get(i);
            if (!isTrunk(t, tree.cellCount())) continue;
            cells.addAll(t.cells);
            t.gone = true;
        }
        return cells.size() == tree.cellCount() ? tree : new ClassifiedObject(tree.type(), tree.origin(), tree.kind(),
            tree.confidence(), cells.toIntArray(), null);
    }

    /** What leaves no trunk of logs has are: a tree with another trunk, part of a house, or a hedge or bush. */
    private void placeCrown(int[] crown, List<Thing> things, int[] at, List<ClassifiedObject> found) {
        int placed = 0;
        for (int c : crown) if (roles.role(scene.state(c)) == BlockRoles.PLACED_CROWN) placed++;
        if (placed < 0.5 * crown.length) {
            if (crown.length >= 8) found.add(new ClassifiedObject(VoxelObjectType.UNKNOWN, ObjectOrigin.NATURAL, "leaves", 0.3, crown, null));
            return;
        }
        Map<Integer, Integer> beside = touching(crown, at);
        IntArrayList whole = new IntArrayList(crown);
        boolean stands = false;
        Thing house = null;
        for (int i : beside.keySet()) {
            Thing t = things.get(i);
            if (t.gone) continue;
            if (crown.length >= MIN_CROWN && isTrunk(t, crown.length)) {
                whole.addAll(t.cells);
                stands |= standsBelow(t, crown);
            } else if (t.size() > crown.length && (house == null || t.size() > house.size())) house = t;
        }
        if (stands) {
            for (int i : beside.keySet()) if (isTrunk(things.get(i), crown.length)) things.get(i).gone = true;
            found.add(new ClassifiedObject(VoxelObjectType.TREE, ObjectOrigin.BUILT, crownKind(crown), 0.55, whole.toIntArray(), null));
        } else if (house != null) {
            house.cells.addAll(new IntArrayList(crown));
        } else {
            Thing t = new Thing(crown);
            found.add(new ClassifiedObject(VoxelObjectType.DECORATION, ObjectOrigin.BUILT, t.length() >= 6 ? "hedge" : "bush", 0.6, crown, null));
        }
    }

    /** Whether the group reaches the ground, with most of the crown above its foot. */
    private boolean standsBelow(Thing t, int[] crown) {
        int foot = -1;
        for (int c = 0; c < t.size() && foot < 0; c++) {
            int below = scene.neighbour(t.cells.getInt(c), 0, -1, 0);
            if (below < 0 || GroundFinder.isLand(roles.role(scene.state(below)))) foot = t.cells.getInt(c);
        }
        if (foot < 0) return false;
        int above = 0;
        for (int c : crown) if (scene.y(c) > scene.y(foot) + 1) above++;
        return above > 0.6 * crown.length;
    }

    private String crownKind(int[] crown) {
        Map<String, Integer> kinds = new HashMap<>();
        for (int c : crown) kinds.merge(roles.kind(scene.state(c)), 1, Integer::sum);
        return most(kinds);
    }

    /** Furniture on a grass floor touches no wall: a small group under the roof of a big one is part of it. */
    private void moveIndoors(List<Thing> things, int[] at) {
        for (Thing small : things) {
            if (small.gone || small.size() > 60) continue;
            Map<Integer, Integer> over = new HashMap<>();
            for (int c = 0; c < small.size(); c++) {
                int n = small.cells.getInt(c);
                for (int i = 0; i < 12; i++) {
                    n = scene.neighbour(n, 0, 1, 0);
                    if (n < 0) break;
                    if (at[n] == 0 || things.get(at[n] - 1) == small) continue;
                    over.merge(at[n] - 1, 1, Integer::sum);
                    break;
                }
            }
            for (Map.Entry<Integer, Integer> e : over.entrySet()) {
                Thing big = things.get(e.getKey());
                if (big.gone || big.size() < 3 * small.size() || big.size() < SMALL_BUILDING || e.getValue() < 0.8 * small.size()) continue;
                big.cells.addAll(small.cells);
                small.gone = true;
                break;
            }
        }
    }

    // ---- what it is ----

    private ClassifiedObject describe(Thing t) {
        int[] cells = t.cells.toIntArray();
        int n = t.size();
        if (t.land == n) return new ClassifiedObject(VoxelObjectType.TERRAIN_FEATURE, ObjectOrigin.UNKNOWN, "", 0.5, cells, null);
        if (t.wild + t.land >= WILD_SHARE * n && t.home + t.circuit + t.machine + t.fence == 0) {
            return new ClassifiedObject(VoxelObjectType.TERRAIN_FEATURE, ObjectOrigin.NATURAL, mainMaterial(scene, roles, cells), 0.4, cells, null);
        }
        String kind = mainMaterial(scene, roles, cells);
        double wired = (t.circuit + 0.5 * t.machine) / n;
        if (t.circuit >= 3 && wired >= 0.12) {
            return new ClassifiedObject(VoxelObjectType.REDSTONE_CIRCUIT, ObjectOrigin.BUILT, "", 0.5 + wired, cells, null);
        }
        if (t.fence >= 0.8 * n && t.length() >= 5) {
            return new ClassifiedObject(VoxelObjectType.DECORATION, ObjectOrigin.BUILT, "fence", 0.7, cells, null);
        }
        boolean rooms = t.room >= MIN_ROOM && n >= TENT || t.room >= 3 && t.home > 0 && n >= SMALL_BUILDING;
        if (rooms || n >= BUILDING || n >= SMALL_BUILDING && t.length() >= LONG) {
            double sure = rooms && t.home > 0 ? 0.9 : rooms || n >= 2 * BUILDING ? 0.7 : 0.5;
            return new ClassifiedObject(VoxelObjectType.BUILDING, ObjectOrigin.BUILT, kind, sure, cells, null);
        }
        return new ClassifiedObject(VoxelObjectType.DECORATION, ObjectOrigin.BUILT, kind, n > 100 ? 0.4 : 0.6, cells, null);
    }

    /** What most of these cells are made of. */
    static String mainMaterial(ObjectScene scene, BlockRoles roles, int[] cells) {
        Map<String, Integer> n = new HashMap<>();
        for (int c : cells) {
            int s = scene.state(c);
            if (!roles.is(s, BlockRoles.HOME | BlockRoles.LIQUID)) n.merge(roles.material(s), 1, Integer::sum);
        }
        return most(n);
    }

    private static String most(Map<String, Integer> counts) {
        String best = "";
        int most = 0;
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            if (e.getValue() > most || e.getValue() == most && e.getKey().compareTo(best) < 0) {
                best = e.getKey();
                most = e.getValue();
            }
        }
        return best;
    }
}
