package dev.buildpali.core.logic.object.classify;

import dev.buildpali.core.logic.object.classify.Scenes.Builder;
import dev.buildpali.core.logic.object.classify.Scenes.Design;
import dev.buildpali.core.logic.object.classify.Scenes.Labelled;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Lays designs out as villages in a wood: rows of them with trees between and a path along each row. */
public final class Settlements {

    private static final int SIZE = 96;
    private static final String[][] PATHS = {{"minecraft:dirt_path"}, {"minecraft:cobblestone", "minecraft:stone_bricks", "minecraft:mossy_cobblestone"},
        {"minecraft:dirt_path", "minecraft:gravel", "minecraft:coarse_dirt"}, {"minecraft:smooth_stone_slab"}, {"minecraft:gravel"}};

    private Settlements() {}

    /** As many scenes as it takes to place all of {@code designs}, in an order the seed picks. */
    public static List<Labelled> of(String name, List<Design> designs, long seed, String top, int spacing, String... trees) {
        List<Design> left = new ArrayList<>(designs);
        Collections.shuffle(left, new Random(seed));
        List<Labelled> all = new ArrayList<>();
        while (!left.isEmpty()) {
            long s = seed * 31 + all.size();
            Builder b = new Builder(name + " " + (all.size() + 1), SIZE, 1 + (int) (s & 1), top, s).forest(spacing, trees);
            int z = 5, row = 0;
            while (z < SIZE - 6) {
                int x = 5, deep = 0;
                for (int i = 0; i < left.size(); ) {
                    int[] box = left.get(i).box();
                    if (x + box[3] >= SIZE - 4 || z + box[5] >= SIZE - 6) { i++; continue; }
                    b.place(x, z, left.remove(i));
                    x += box[3] + 4;
                    deep = Math.max(deep, box[5] + 1);
                }
                if (deep == 0) break;
                String[] of = PATHS[(int) ((s + row) % PATHS.length)];
                b.path(4, z + deep + 2, SIZE - 8, z + deep + 2, 2 + row % 2, of[0].endsWith("_slab"), of);
                z += deep + 6;
                row++;
            }
            all.add(b.build());
        }
        return all;
    }

    /** The village of hand-drawn things, a few of each. */
    static List<Labelled> drawn(long seed) {
        Random r = new Random(seed);
        List<Design> all = new ArrayList<>();
        for (int i = 0; i < 6; i++) all.add(Designs.timberHouse(r));
        for (int i = 0; i < 6; i++) all.add(Designs.landHouse(r));
        for (int i = 0; i < 3; i++) all.add(Designs.tower(r));
        for (int i = 0; i < 2; i++) all.add(Designs.cityWall(r));
        for (int i = 0; i < 15; i++) all.add(Designs.prop(r, i % 5));
        for (int i = 0; i < 12; i++) all.add(Designs.redstone(r, i % 4));
        for (int i = 0; i < 9; i++) all.add(Designs.tree(r, i % 3));
        return of("drawn " + seed, all, seed + 7, "minecraft:grass_block", 7, "oak", "birch", "spruce");
    }
}
