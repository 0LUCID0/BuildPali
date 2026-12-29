package dev.buildpali.core.logic.object;

import dev.buildpali.api.object.classify.ObjectScene;
import it.unimi.dsi.fastutil.ints.IntArrayList;

import java.util.ArrayList;
import java.util.List;

/** Groups the cells of a scene that touch by a side: the plain way to tell one thing from the next. */
public final class VoxelInstanceSegmenter {

    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private VoxelInstanceSegmenter() {}

    /** The groups among the cells {@code taken} marks, each as cell indices; those under {@code minCells} are left out. */
    public static List<int[]> clusters(ObjectScene scene, boolean[] taken, int minCells) {
        boolean[] seen = new boolean[taken.length];
        List<int[]> groups = new ArrayList<>();
        for (int start = 0; start < taken.length; start++) {
            if (!taken[start] || seen[start]) continue;
            IntArrayList group = new IntArrayList();
            group.add(start);
            seen[start] = true;
            for (int i = 0; i < group.size(); i++) {
                for (int[] d : SIDES) {
                    int n = scene.neighbour(group.getInt(i), d[0], d[1], d[2]);
                    if (n < 0 || seen[n] || !taken[n]) continue;
                    seen[n] = true;
                    group.add(n);
                }
            }
            if (group.size() >= minCells) groups.add(group.toIntArray());
        }
        return groups;
    }
}
