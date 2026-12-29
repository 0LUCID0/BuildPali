package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.classify.ClassifiedObject.Origin;
import dev.buildpali.api.object.classify.ObjectClassifier;
import dev.buildpali.api.object.classify.ObjectScan;
import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.core.logic.object.VoxelInstanceSegmenter;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.ArrayList;
import java.util.List;

/** The default classifier: sets the ground aside, takes the trees one by one, and groups the rest by contact. */
public final class RuleObjectClassifier implements ObjectClassifier {

    /** Fewer touching blocks than this are left out: a torch, a lone fence post. */
    private static final int MIN_CELLS = 8;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    @Override
    public ObjectScan classify(ObjectScene scene) {
        BlockRoles roles = new BlockRoles(scene);
        boolean[] ground = ground(scene, roles);
        TreeSplitter trees = new TreeSplitter(scene, roles);
        List<ClassifiedObject> found = new ArrayList<>(trees.split());

        int groundCells = 0;
        boolean[] leaves = new boolean[ground.length], rest = new boolean[ground.length];
        for (int cell = 0; cell < ground.length; cell++) {
            if (scene.isAir(cell) || trees.isTaken(cell)) continue;
            byte role = roles.role(scene.state(cell));
            if (ground[cell] || role == BlockRoles.COVER) groundCells++;
            else if (role == BlockRoles.CROWN || role == BlockRoles.PLACED_CROWN) leaves[cell] = true;
            else rest[cell] = true;
        }
        for (int[] cells : VoxelInstanceSegmenter.clusters(scene, leaves, MIN_CELLS)) {
            boolean placed = roles.role(scene.state(cells[0])) == BlockRoles.PLACED_CROWN;
            found.add(new ClassifiedObject(VoxelObjectType.UNKNOWN, placed ? Origin.BUILT : Origin.NATURAL, "leaves", 0.3, cells, null));
        }
        for (int[] cells : VoxelInstanceSegmenter.clusters(scene, rest, MIN_CELLS)) {
            boolean land = true;
            for (int c : cells) land &= isLand(roles.role(scene.state(c)));
            found.add(land
                ? new ClassifiedObject(VoxelObjectType.TERRAIN_FEATURE, Origin.UNKNOWN, "", 0.5, cells, null)
                : new ClassifiedObject(VoxelObjectType.UNKNOWN, Origin.UNKNOWN, "", 0, cells, null));
        }
        return new ObjectScan(found, groundCells);
    }

    /**
     * The natural ground: land blocks joined to the box's sides or bottom, where the land goes on. Land that is not
     * (a floating island, a stone cube in the air) is an object.
     */
    private static boolean[] ground(ObjectScene scene, BlockRoles roles) {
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

    private static boolean isLand(byte role) {
        return role == BlockRoles.GROUND || role == BlockRoles.SOIL;
    }
}
