package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.ObjectOrigin;
import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ClassifiedObject;
import dev.buildpali.api.object.classify.ObjectScan;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** How well a scan agrees with a labelled scene: trees found, leaves on the wrong tree, trees merged, buildings mixed in. */
public final class SceneScore {

    /** A tree is found when an object and it share this much of the two together. */
    private static final double SAME = 0.8;

    int trees, found, fairFound, merged, leaves, strayLeaves, builtTrees, builtFound, buildingBlocks;
    public int buildingInTrees;

    /** Per kind: how many there are, how many one object matches, and how many of the objects holding them have the right type. */
    private final Map<Scenes.Kind, int[]> byKind = new EnumMap<>(Scenes.Kind.class);
    /** Things not matched, with what became of them; for looking at, not for checks. */
    public final List<String> missed = new ArrayList<>();

    public static SceneScore of(Scenes.Labelled scene, ObjectScan scan) {
        SceneScore s = new SceneScore();
        List<ClassifiedObject> objects = scan.objects();
        int n = scene.things.size();
        int[] size = new int[n + 1];
        for (int t : scene.thing) size[t]++;
        int[][] shared = new int[objects.size()][n + 1];
        for (int o = 0; o < shared.length; o++) for (int c : objects.get(o).cells()) shared[o][scene.thing[c]]++;

        int[] holder = new int[n + 1];   // the object with most of each thing
        for (int t = 1; t <= n; t++) {
            holder[t] = -1;
            for (int o = 0; o < shared.length; o++) {
                if (shared[o][t] > 0 && (holder[t] < 0 || shared[o][t] > shared[holder[t]][t])) holder[t] = o;
            }
        }
        // the same with the cells several trees grew into counted for whichever of them has them
        int[] fairSize = size.clone();
        int[][] fairShared = new int[shared.length][];
        for (int o = 0; o < shared.length; o++) fairShared[o] = shared[o].clone();
        int[] objectAt = new int[scene.thing.length];
        for (int o = 0; o < shared.length; o++) for (int c : objects.get(o).cells()) objectAt[c] = o + 1;
        scene.shared.forEach((c, by) -> {
            int o = objectAt[c] - 1, t = scene.thing[c];
            for (int other : by) {
                if (o < 0 || other == t || holder[other] != o || holder[t] == o) continue;
                fairSize[t]--;
                fairSize[other]++;
                fairShared[o][other]++;
                break;
            }
        });
        boolean[] hasTree = new boolean[shared.length];
        int[] treesIn = new int[shared.length];
        for (int t = 1; t <= n; t++) {
            Scenes.Kind kind = scene.things.get(t - 1);
            if (size[t] == 0) continue;
            int o = holder[t];
            boolean hit = o >= 0 && shared[o][t] >= SAME * (size[t] + objects.get(o).cellCount() - shared[o][t]);
            boolean mostly = o >= 0 && 2 * shared[o][t] > size[t] && 2 * shared[o][t] > objects.get(o).cellCount();
            boolean typed = mostly && objects.get(o).type() == kind.type;
            int[] k = s.byKind.computeIfAbsent(kind, x -> new int[3]);
            k[0]++;
            if (hit) k[1]++;
            if (typed) k[2]++;
            if (!hit || !typed) {
                s.missed.add(scene.name + ": " + kind + " " + scene.names.get(t - 1) + " of " + size[t] + (o < 0 ? " in no object"
                    : " in " + objects.get(o).type() + " " + objects.get(o).kind() + " of " + objects.get(o).cellCount() + ", " + shared[o][t] + " shared"));
            }
            if (kind.type != VoxelObjectType.TREE) continue;
            if (kind == Scenes.Kind.BUILT_TREE) {
                s.builtTrees++;
                if (hit && objects.get(o).origin() == ObjectOrigin.BUILT) s.builtFound++;
            } else {
                s.trees++;
                if (hit) s.found++;
                if (o >= 0 && fairShared[o][t] >= SAME * (fairSize[t] + objects.get(o).cellCount() - fairShared[o][t])) s.fairFound++;
            }
            if (o >= 0) {
                hasTree[o] = true;
                if (treesIn[o]++ > 0) s.merged++;
            }
        }
        for (int c = 0; c < scene.thing.length; c++) {
            int t = scene.thing[c];
            if (t == 0) continue;
            int o = objectAt[c] - 1;
            if (scene.things.get(t - 1).type != VoxelObjectType.TREE) {
                s.buildingBlocks++;
                if (o >= 0 && (hasTree[o] || objects.get(o).type() == VoxelObjectType.TREE)) s.buildingInTrees++;
            } else if (scene.scene.tags(scene.scene.state(c)).contains("minecraft:leaves")) {
                s.leaves++;
                // right when the object holding it is mostly this tree
                if (o < 0 || holder[t] != o || 2 * shared[o][t] < objects.get(o).cellCount()) s.strayLeaves++;
            }
        }
        return s;
    }

    public void add(SceneScore o) {
        trees += o.trees; found += o.found; fairFound += o.fairFound; merged += o.merged; leaves += o.leaves; strayLeaves += o.strayLeaves;
        builtTrees += o.builtTrees; builtFound += o.builtFound;
        o.byKind.forEach((k, n) -> { int[] to = byKind.computeIfAbsent(k, x -> new int[3]); for (int i = 0; i < 3; i++) to[i] += n[i]; });
        missed.addAll(o.missed);
        buildingBlocks += o.buildingBlocks; buildingInTrees += o.buildingInTrees;
    }

    public int count(Scenes.Kind kind) { return byKind.getOrDefault(kind, new int[3])[0]; }
    public double matchedShare(Scenes.Kind kind) { int[] n = byKind.get(kind); return n == null ? 1 : (double) n[1] / n[0]; }
    public double typedShare(Scenes.Kind kind) { int[] n = byKind.get(kind); return n == null ? 1 : (double) n[2] / n[0]; }

    /** One line a kind: matched and rightly typed. */
    public String kinds() {
        StringBuilder b = new StringBuilder();
        byKind.forEach((k, n) -> b.append(String.format(Locale.ROOT, "  %-10s matched %3d/%3d (%5.1f%%)  right type %3d (%5.1f%%)%n", k, n[1], n[0], 100.0 * n[1] / n[0], n[2], 100.0 * n[2] / n[0])));
        return b.toString();
    }

    double foundShare() { return trees == 0 ? 1 : (double) found / trees; }
    double fairShare() { return trees == 0 ? 1 : (double) fairFound / trees; }
    double strayShare() { return leaves == 0 ? 0 : (double) strayLeaves / leaves; }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "trees %3d/%3d (%5.1f%%, %5.1f%% with shared leaves either way)  merged %3d  stray leaves %5.1f%%  built trees %d/%d  building blocks in trees %4d/%4d",
            found, trees, 100 * foundShare(), 100 * fairShare(), merged, 100 * strayShare(), builtFound, builtTrees, buildingInTrees, buildingBlocks);
    }
}
