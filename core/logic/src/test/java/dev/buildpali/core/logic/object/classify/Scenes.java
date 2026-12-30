package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.VoxelObjectType;
import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.api.world.Block;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Builds the evaluation scenes: vanilla trees set close together as forests, with wooden buildings among them, and for
 * every block which thing it belongs to.
 *
 * <p>Parts:
 * <ul>
 *   <li>the saved trees and block tags ({@code object-scenes/}, written by the core mod's {@code TreeSceneExporter});</li>
 *   <li>{@link Builder}: ground, trees, hand-built trees and buildings put into one scene;</li>
 *   <li>{@link Design}: something built, to be put into a scene ({@link Designs} draws them);</li>
 *   <li>{@link Labelled}: the scene with its answers.</li>
 * </ul>
 */
public final class Scenes {

    /** A block state as text, {@code minecraft:oak_log[axis=y]}. */
    public static final class State implements Block {
        final String id;
        final Map<String, String> properties;

        State(String text) {
            int b = text.indexOf('[');
            id = b < 0 ? text : text.substring(0, b);
            Map<String, String> p = new LinkedHashMap<>();
            if (b >= 0) for (String kv : text.substring(b + 1, text.length() - 1).split(",")) {
                p.put(kv.substring(0, kv.indexOf('=')), kv.substring(kv.indexOf('=') + 1));
            }
            properties = Collections.unmodifiableMap(p);
        }

        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return properties; }

        @Override
        public Block withProperty(String name, String value) {
            Map<String, String> p = new LinkedHashMap<>(properties);
            p.put(name, value);
            StringBuilder s = new StringBuilder(id).append('[');
            p.forEach((k, v) -> s.append(s.charAt(s.length() - 1) == '[' ? "" : ",").append(k).append('=').append(v));
            return new State(s.append(']').toString());
        }
    }

    /** What the parts of a scene are. */
    public enum Kind {
        TREE(VoxelObjectType.TREE), BUILT_TREE(VoxelObjectType.TREE), BUILDING(VoxelObjectType.BUILDING),
        PATH(VoxelObjectType.ROAD_PATH), REDSTONE(VoxelObjectType.REDSTONE_CIRCUIT), DECORATION(VoxelObjectType.DECORATION);

        final VoxelObjectType type;

        Kind(VoxelObjectType type) { this.type = type; }
    }

    /** A scene, and per cell the thing that stands there (1 + its index in {@link #things}; 0 for ground and air). */
    public static final class Labelled {
        public final String name;
        public final ObjectScene scene;
        final int[] thing;
        final List<Kind> things;
        /** What each thing is called, for reading the misses. */
        final List<String> names;
        /** The cells several trees grew into, and which; either answer is right for those. */
        final Map<Integer, Set<Integer>> shared;

        Labelled(String name, ObjectScene scene, int[] thing, List<Kind> things, List<String> names,
                 Map<Integer, Set<Integer>> shared) {
            this.names = names;
            this.shared = shared;
            this.name = name;
            this.scene = scene;
            this.thing = thing;
            this.things = things;
        }
    }

    /** Something built: its blocks by {@code x, y, z} from its corner, y 0 level with the ground it stands in. */
    public static final class Design {
        public final String name;
        public final Kind kind;
        final Map<List<Integer>, String> cells = new LinkedHashMap<>();
        /** Those of its cells that are soil or plants it brings along. */
        final Set<List<Integer>> land = new HashSet<>();

        Design(String name, Kind kind) {
            this.name = name;
            this.kind = kind;
        }

        Design put(int x, int y, int z, String state) {
            cells.put(Arrays.asList(x, y, z), state.contains(":") ? state : "minecraft:" + state);
            return this;
        }

        Design fill(int x0, int y0, int z0, int x1, int y1, int z1, String state) {
            for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) put(x, y, z, state);
            return this;
        }

        int[] box() {
            int[] b = {0, 0, 0, 0, 0, 0};
            for (List<Integer> k : cells.keySet()) for (int i = 0; i < 3; i++) b[3 + i] = Math.max(b[3 + i], k.get(i));
            return b;
        }
    }

    /** Designs from text: {@code state <state>} lines, then {@code thing <kind> <name> x,y,z,state,own ...}. */
    public static List<Design> designs(List<String> lines) {
        List<String> states = new ArrayList<>();
        List<Design> all = new ArrayList<>();
        for (String line : lines) {
            String[] w = line.split(" ");
            if (w[0].equals("state")) { states.add(w[1]); continue; }
            Design d = new Design(w[2], Kind.valueOf(w[1]));
            for (int i = 3; i < w.length; i++) {
                int[] c = Arrays.stream(w[i].split(",")).mapToInt(Integer::parseInt).toArray();
                d.put(c[0], c[1], c[2], states.get(c[3]));
                if (c[4] == 0) d.land.add(Arrays.asList(c[0], c[1], c[2]));
            }
            all.add(d);
        }
        return all;
    }

    private static final Map<String, List<int[][]>> TREES = new HashMap<>();
    private static final List<String> TREE_STATES = new ArrayList<>();
    private static final Map<String, Set<String>> TAGS = new HashMap<>();

    static {
        for (String line : lines("block-tags.txt")) {
            String[] w = line.split(" ");
            for (int i = 1; i < w.length; i++) TAGS.computeIfAbsent(w[i], k -> new HashSet<>()).add(w[0]);
        }
        for (String line : lines("vanilla-trees.txt")) {
            String[] w = line.split(" ");
            if (w[0].equals("state")) {
                TREE_STATES.add(w[1]);
                continue;
            }
            int[][] cells = new int[w.length - 2][];
            for (int i = 2; i < w.length; i++) {
                cells[i - 2] = Arrays.stream(w[i].split(",")).mapToInt(Integer::parseInt).toArray();
            }
            TREES.computeIfAbsent(w[1], k -> new ArrayList<>()).add(cells);
        }
    }

    private Scenes() {}

    public static Set<String> tagsOf(String id) {
        return TAGS.getOrDefault(id, Collections.<String>emptySet());
    }

    public static Set<String> treeNames() {
        return TREES.keySet();
    }

    private static List<String> lines(String file) {
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                Scenes.class.getResourceAsStream("/object-scenes/" + file), StandardCharsets.UTF_8))) {
            List<String> all = new ArrayList<>();
            for (String l = r.readLine(); l != null; l = r.readLine()) all.add(l);
            return all;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Puts one scene together; the same seed gives the same scene. */
    public static final class Builder {
        private static final int DEEP = 6;
        private final String name;
        private final int size, height;
        private final Random random;
        private final int[] land;
        private final Map<Long, String> blocks = new HashMap<>();
        private final Map<Long, Integer> owner = new HashMap<>();
        private final List<Kind> things = new ArrayList<>();
        private final List<String> names = new ArrayList<>();
        /** Cells more than one tree grew into: which of them has it is the planting order, which nobody can see. */
        private final Map<Long, Set<Integer>> wanted = new HashMap<>();
        private final List<int[]> trunks = new ArrayList<>();

        /** A field {@code size} blocks a side whose ground rises and falls by up to {@code hills}. */
        public Builder(String name, int size, int hills, String top, long seed) {
            this.name = name;
            this.size = size;
            this.height = 60;
            this.random = new Random(seed);
            this.land = new int[size * size];
            double a = random.nextDouble() * 6, b = random.nextDouble() * 6;
            for (int z = 0; z < size; z++) for (int x = 0; x < size; x++) {
                int y = DEEP + (int) Math.round(hills * (0.5 + 0.25 * Math.sin(a + x / 7.0) + 0.25 * Math.sin(b + z / 9.0)));
                land[z * size + x] = y;
                for (int d = 0; d < y; d++) {
                    put(x, d, z, d == y - 1 ? top : d > y - 4 ? "minecraft:dirt" : "minecraft:stone", 0);
                }
                if (random.nextInt(6) == 0 && top.contains("grass_block")) put(x, y, z, "minecraft:short_grass", 0);
            }
        }

        private static long key(int x, int y, int z) { return ((long) y << 40) | ((long) z << 20) | x; }

        private void add(Kind kind, String called) {
            things.add(kind);
            names.add(called);
        }

        private void put(int x, int y, int z, String state, int thing) {
            if (x < 0 || y < 0 || z < 0 || x >= size || z >= size || y >= height) return;
            blocks.put(key(x, y, z), state);
            owner.put(key(x, y, z), thing);
        }

        private String at(int x, int y, int z) { return blocks.get(key(x, y, z)); }

        private int ground(int x, int z) { return land[Math.max(0, Math.min(size - 1, z)) * size + Math.max(0, Math.min(size - 1, x))]; }

        /** As many trees of these kinds as fit with {@code spacing} between their trunks. */
        public Builder forest(int spacing, String... kinds) {
            for (int tries = 0; tries < size * size; tries++) {
                int x = 8 + random.nextInt(size - 16), z = 8 + random.nextInt(size - 16);
                boolean near = false;
                for (int[] t : trunks) near |= (t[0] - x) * (t[0] - x) + (t[1] - z) * (t[1] - z) < spacing * spacing;
                if (!near) tree(kinds[random.nextInt(kinds.length)], x, z);
            }
            return this;
        }

        /** One saved tree, where its logs find room; its leaves take only the air, as when it grows. */
        private void tree(String kind, int x, int z) {
            List<int[][]> variants = TREES.get(kind);
            if (variants == null) throw new IllegalArgumentException("no saved tree " + kind);
            int[][] cells = variants.get(random.nextInt(variants.size()));
            int y = ground(x, z);
            for (int[] c : cells) {
                if (isLeafy(TREE_STATES.get(c[3]))) continue;
                String there = at(x + c[0], y + c[1], z + c[2]);
                if (there != null && !there.contains("grass") && !isLeafy(there) && !(c[1] < 2 && owner.get(key(x + c[0], y + c[1], z + c[2])) == 0)) return;
            }
            add(Kind.TREE, kind);
            for (int[] c : cells) {
                String s = TREE_STATES.get(c[3]), there = at(x + c[0], y + c[1], z + c[2]);
                if (isLeafy(s) && (there == null || isLeafy(there))) {
                    wanted.computeIfAbsent(key(x + c[0], y + c[1], z + c[2]), k -> new HashSet<>()).add(things.size());
                }
                if (there != null && !there.contains("short_grass") && (isLeafy(s) || !isLeafy(there))) continue;
                put(x + c[0], y + c[1], z + c[2], s, things.size());
            }
            trunks.add(new int[] {x, z});
        }

        private static boolean isLeafy(String state) {
            return state.contains("_leaves") || state.contains("vine") || state.contains("wart_block") || state.contains("mushroom_block")
                || state.contains("propagule") || state.contains("moss_carpet") || state.contains("shroomlight");
        }

        /** Everything within the walls of what is built next is cleared of trees first. */
        private void clear(int x0, int z0, int x1, int z1, int high) {
            Set<Integer> gone = new HashSet<>();
            int floor = ground((x0 + x1) / 2, (z0 + z1) / 2);
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                for (int y = floor; y < floor + high; y++) {
                    Integer t = owner.get(key(x, y, z));
                    if (t != null && t > 0) gone.add(t);
                }
            }
            owner.entrySet().removeIf(e -> {
                if (!gone.contains(e.getValue())) return false;
                blocks.remove(e.getKey());
                return true;
            });
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                for (int y = 0; y < floor + high; y++) {
                    if (y < floor) { if (at(x, y, z) == null) put(x, y, z, "minecraft:dirt", 0); }
                    else { blocks.remove(key(x, y, z)); owner.remove(key(x, y, z)); }
                }
            }
        }

        /** A cabin with log walls standing on the grass, a door, a window and a plank roof. */
        public Builder logCabin(int x0, int z0, String wood) {
            int w = 7, d = 6, y = ground(x0 + w / 2, z0 + d / 2), t;
            clear(x0, z0, x0 + w, z0 + d, 9);
            add(Kind.BUILDING, "log cabin");
            t = things.size();
            for (int h = 0; h < 4; h++) for (int z = 0; z <= d; z++) for (int x = 0; x <= w; x++) {
                boolean side = x == 0 || x == w, front = z == 0 || z == d;
                if (!side && !front) { if (h == 0) put(x0 + x, y - 1, z0 + z, "minecraft:" + wood + "_planks", t); continue; }
                String s = "minecraft:" + wood + "_log[axis=" + (side && front ? "y" : side ? "z" : "x") + "]";
                if (z == 0 && x == 3 && h < 2) s = "minecraft:" + wood + "_door[facing=south,half=" + (h == 0 ? "lower" : "upper") + "]";
                if (side && z == 3 && h == 1) s = "minecraft:glass_pane";
                put(x0 + x, y + h, z0 + z, s, t);
            }
            for (int h = 0; h <= d / 2; h++) for (int x = 0; x <= w; x++) for (int z = h; z <= d - h; z++) {
                put(x0 + x, y + 4 + h, z0 + z, "minecraft:" + wood + "_planks", t);
            }
            return this;
        }

        /** Four log posts on the grass under a slab roof. */
        public Builder pavilion(int x0, int z0, String wood) {
            int y = ground(x0 + 2, z0 + 2);
            clear(x0, z0, x0 + 5, z0 + 5, 9);
            add(Kind.BUILDING, "pavilion");
            for (int x = 0; x <= 5; x++) for (int z = 0; z <= 5; z++) {
                boolean post = x % 5 == 0 && z % 5 == 0;
                if (post) for (int h = 0; h < 4; h++) put(x0 + x, y + h, z0 + z, "minecraft:" + wood + "_log[axis=y]", things.size());
                put(x0 + x, y + 4, z0 + z, "minecraft:" + wood + "_slab[type=bottom]", things.size());
            }
            return this;
        }

        /**
         * Something built, its lowest layer level with the ground in the middle of its place; trees in the way are taken
         * out first, those beside it stay. {@code null} when it does not fit.
         */
        public Builder place(int x0, int z0, Design design) {
            int[] box = design.box();
            if (x0 < 1 || z0 < 1 || x0 + box[3] >= size - 1 || z0 + box[5] >= size - 1) throw new IllegalArgumentException(design.name + " does not fit");
            clear(x0, z0, x0 + box[3], z0 + box[5], box[4] + 1);
            int y = ground(x0 + box[3] / 2, z0 + box[5] / 2) - 1;
            add(design.kind, design.name);
            design.cells.forEach((k, state) -> {
                int thing = design.land.contains(k) ? 0 : things.size();
                if (state.equals("minecraft:air")) { blocks.remove(key(x0 + k.get(0), y + k.get(1), z0 + k.get(2))); return; }
                put(x0 + k.get(0), y + k.get(1), z0 + k.get(2), state, thing);
            });
            return this;
        }

        /** A path from one place to another, {@code width} wide, laid in the ground or ({@code raised}) on top of it. */
        public Builder path(int x0, int z0, int x1, int z1, int width, boolean raised, String... materials) {
            add(Kind.PATH, String.join("+", materials) + (raised ? " raised " : " ") + width);
            int n = Math.max(Math.abs(x1 - x0), Math.abs(z1 - z0)) * 2;
            double bend = random.nextDouble() * 4 - 2;
            for (int i = 0; i <= n; i++) {
                double t = (double) i / n, off = bend * Math.sin(Math.PI * t);
                int cx = (int) Math.round(x0 + (x1 - x0) * t + (z1 == z0 ? 0 : off)), cz = (int) Math.round(z0 + (z1 - z0) * t + (z1 == z0 ? off : 0));
                for (int a = 0; a < width; a++) for (int b = 0; b < width; b++) {
                    int x = cx + a - width / 2, z = cz + b - width / 2, y = ground(x, z) - (raised ? 0 : 1);
                    String there = at(x, y, z), above = at(x, y + 1, z);
                    if (raised ? there != null && !there.contains("short_grass") : there == null || owner.get(key(x, y, z)) != 0) continue;
                    if (!raised && above != null && !above.contains("short_grass") && !isLeafy(above)) continue;
                    if (!raised && above != null && above.contains("short_grass")) { blocks.remove(key(x, y + 1, z)); owner.remove(key(x, y + 1, z)); }
                    put(x, y, z, materials[random.nextInt(materials.length)], things.size());
                }
            }
            return this;
        }

        /** A hedge two high, of leaves placed by hand. */
        public Builder hedge(int x0, int z0, int length) {
            add(Kind.DECORATION, "hedge");
            for (int x = x0; x < x0 + length; x++) for (int h = 0; h < 2; h++) {
                int y = ground(x, z0) + h;
                String there = at(x, y, z0);
                if (there == null || there.contains("short_grass") || isLeafy(there)) {
                    put(x, y, z0, "minecraft:oak_leaves[distance=7,persistent=true,waterlogged=false]", things.size());
                }
            }
            return this;
        }

        /** A tree built by hand: a trunk of bark blocks with a branch, and a ball of placed leaves. */
        public Builder builtTree(int x, int z) {
            clear(x - 3, z - 3, x + 3, z + 3, 9);
            int y = ground(x, z);
            add(Kind.BUILT_TREE, "ball");
            for (int h = 0; h < 6; h++) put(x, y + h, z, "minecraft:spruce_wood[axis=y]", things.size());
            put(x + 1, y + 4, z, "minecraft:spruce_wood[axis=x]", things.size());
            for (int dx = -3; dx <= 3; dx++) for (int dy = -2; dy <= 3; dy++) for (int dz = -3; dz <= 3; dz++) {
                if (dx * dx + dy * dy + dz * dz > 10 || at(x + dx, y + 6 + dy, z + dz) != null) continue;
                put(x + dx, y + 6 + dy, z + dz, "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]", things.size());
            }
            return this;
        }

        public Labelled build() {
            settleLeaves();
            ObjectScene scene = new ObjectScene(100, -20, -300, size, height, size);
            int[] thing = new int[scene.cellCount()];
            Map<String, Integer> numbers = new HashMap<>();
            blocks.forEach((k, text) -> {
                int x = (int) (k & 0xFFFFF), z = (int) (k >> 20 & 0xFFFFF), y = (int) (k >> 40);
                int cell = scene.cellAt(100 + x, -20 + y, -300 + z);
                scene.set(cell, numbers.computeIfAbsent(text, t -> {
                    State s = new State(t);
                    return scene.addState(s, tagsOf(s.id));
                }));
                thing[cell] = owner.get(k);
            });
            Map<Integer, Set<Integer>> shared = new HashMap<>();
            wanted.forEach((k, by) -> {
                int x = (int) (k & 0xFFFFF), z = (int) (k >> 20 & 0xFFFFF), y = (int) (k >> 40);
                if (by.size() < 2 || x >= size || z >= size || y >= height) return;
                int cell = scene.cellAt(100 + x, -20 + y, -300 + z);
                if (by.contains(thing[cell])) shared.put(cell, by);
            });
            return new Labelled(name, scene, thing, things, names, shared);
        }

        /** The leaves' distance to the nearest log, as the game keeps it once neighbours have grown in. */
        private void settleLeaves() {
            Map<Long, Integer> distance = new HashMap<>();
            ArrayDeque<Long> queue = new ArrayDeque<>();
            blocks.forEach((k, s) -> {
                if (s.contains("_log") || s.contains("_wood")) { distance.put(k, 0); queue.add(k); }
            });
            while (!queue.isEmpty()) {
                long k = queue.poll();
                int d = distance.get(k) + 1;
                if (d > 6) continue;
                for (long n : new long[] {k + 1, k - 1, k + (1L << 20), k - (1L << 20), k + (1L << 40), k - (1L << 40)}) {
                    String s = blocks.get(n);
                    if (s != null && s.contains("_leaves") && !distance.containsKey(n)) { distance.put(n, d); queue.add(n); }
                }
            }
            blocks.replaceAll((k, s) -> s.contains("_leaves")
                ? s.replaceAll("distance=\\d", "distance=" + distance.getOrDefault(k, 7)) : s);
        }
    }
}
