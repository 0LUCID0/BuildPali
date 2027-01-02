package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.integration.CommandContextHelper;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;

/**
 * The maze tool's settings, as the panel edits them: one object, so the command line ({@link #options()}) and the
 * preview read the same values, and a test can keep them ({@link #copy()}) and put them back ({@link #set}).
 */
public final class MazeSettings {

    /** The outlines the maze command takes as {@code shape=}, in the order the panel shows them. */
    public static final String[] SHAPES = {"rect", "circle", "half", "quarter"};

    /** The walls' pattern when set (tests); null: the material every tool shares. */
    public String material = null;
    public int room = 3;
    public int wall = 1;
    /** The walls' height a level, up from the selection's floor (-h); the levels stack that many each. */
    public int height = 3;
    /** With no selection: the maze's size in rooms across (x) and along (z), round the block clicked. */
    public int cols = 8, rows = 8;
    public String algo = "dfs";
    public String shape = "rect";
    public String ways = "";
    public int levels = 1;
    public int up = 2;
    /** Share of dead ends opened into loops, percent. */
    public int braid = 0;
    /** A block for the room farthest from the way in; blank for none. */
    public String goal = "";
    /** A block laid along the way from the goal room out (the solution); blank for none. */
    public String path = "";
    /** Whether the path runs to the first way in (else the nearest way out). */
    public boolean pathFirst = false;
    /** scaffolding or ladder. */
    public String climb = "scaffolding";
    /** easy, normal, hard, or blank: fills in what is left as it was. */
    public String difficulty = "";
    public int door = 2;
    public String seed = "";
    /** Whether the preview is drawn while the maze tool is in hand. */
    public boolean on = true;
    /** The level a way in picked by clicking opens on (0 the ground). */
    public int pickLevel = 0;
    /** Each level's wall material, "a/b/c" (blank: the material for all). */
    public String levelMaterials = "";

    /** The walls' pattern: {@link #material} when set, else the material every tool shares. */
    public String material() {
        return material != null ? material : CurrentMaterial.get();
    }

    /** The command's options from these settings, in the order the command line puts them. */
    public Map<Character, String> options() {
        Map<Character, String> o = new LinkedHashMap<>();
        o.put('a', algo);
        if (!shape.equals("rect")) o.put('s', shape);
        String w = ways == null ? "" : ways.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9,./:-]", "");
        if (!w.isEmpty()) o.put('e', w);
        if (levels > 1) {
            o.put('l', String.valueOf(levels));
            o.put('v', CommandContextHelper.ratio(up));
        }
        if (door > 0) o.put('w', String.valueOf(door));
        if (height > 0) o.put('h', String.valueOf(height));
        boolean preset = difficulty != null && !difficulty.isEmpty();
        if (preset) {
            // the difficulty chooses these: leave them out
            o.remove('a');
            o.remove('v');
        } else if (braid > 0) {
            o.put('b', CommandContextHelper.ratio(braid));
        }
        String g = goal == null ? "" : goal.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_:]", "");
        if (!g.isEmpty()) o.put('g', g);
        String pa = path == null ? "" : path.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_:]", "");
        if (!pa.isEmpty()) o.put('p', pathFirst ? pa + ",first" : pa);
        if (levels > 1 && climb.equals("ladder")) o.put('c', "ladder");
        if (preset) o.put('d', difficulty);
        String lm = levelMaterials == null ? "" : levelMaterials.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_:,%/.]", "");
        if (levels > 1 && !lm.isEmpty()) o.put('m', lm);
        String r = seed == null ? "" : seed.trim();
        if (r.matches("-?\\d{1,18}")) o.put('r', r);
        return o;
    }

    /** A copy of these settings. */
    public MazeSettings copy() {
        MazeSettings c = new MazeSettings();
        c.set(this);
        return c;
    }

    /** Takes every value from {@code o}. */
    public void set(MazeSettings o) {
        material = o.material;
        room = o.room;
        wall = o.wall;
        height = o.height;
        cols = o.cols;
        rows = o.rows;
        algo = o.algo;
        shape = o.shape;
        ways = o.ways;
        levels = o.levels;
        up = o.up;
        braid = o.braid;
        goal = o.goal;
        path = o.path;
        pathFirst = o.pathFirst;
        climb = o.climb;
        difficulty = o.difficulty;
        door = o.door;
        seed = o.seed;
        on = o.on;
        pickLevel = o.pickLevel;
        levelMaterials = o.levelMaterials;
    }
}
