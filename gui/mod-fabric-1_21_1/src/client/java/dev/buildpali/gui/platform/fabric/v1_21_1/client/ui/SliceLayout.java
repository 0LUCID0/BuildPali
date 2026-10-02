package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The world panel's picture as data, apart from its drawing ({@link WorldSlice}) so a unit test can check it without
 * the game: the ground, the cave carved out of it, what stands in the cave, the vines, and where each rule's thing is.
 * {@link #problems()} lists what is wrong with it: air the sky can't reach, a level a player doesn't fit in, a thing
 * outside the picture or on top of another.
 */
public final class SliceLayout {

    public static final int COLS = 8, ROWS = 20, CELL = 16;
    static final int PLATEAU = 4, LOW = 6, CLIFF = 4;

    private SliceLayout() {
    }

    /** A thing in the picture: where (px, relative to the picture), and the game rule it flips or "@drawer" it opens. */
    public record Spot(String id, int x, int y, int w, int h, String what) {
        public boolean drawer() {
            return what.startsWith("@");
        }
    }

    static Spot at(String id, int col, int row, int cols, int rows, String what) {
        return new Spot(id, col * CELL, row * CELL, cols * CELL, rows * CELL, what);
    }

    /** Hit in this order (later wins where they overlap). */
    public static final List<Spot> SPOTS = List.of(
        at("regen", 0, 1, 2, 1, "naturalRegeneration"),
        at("invuln", 2, 1, 1, 1, "buildpaliPlayerInvulnerability"),
        at("insomnia", 5, 1, 2, 1, "doInsomnia"),
        at("steve", 1, 2, 1, 2, "@steve"),
        at("fall", 3, 2, 1, 1, "fallDamage"),
        at("drown", 0, 3, 1, 2, "drowningDamage"),
        at("freeze", 2, 3, 1, 1, "freezeDamage"),
        at("fire_dmg", 3, 3, 1, 1, "fireDamage"),
        at("trample", 6, 4, 1, 1, "buildpaliDoTrampleFarmland"),
        at("ticks", 6, 5, 1, 2, "@ticks"),
        at("snow", 7, 5, 1, 1, "@snow"),
        at("vines", 4, 6, 1, 8, "doVinesSpread"),
        at("lava", 0, 9, 1, 1, "lavaSourceConversion"),
        at("fire_tick", 3, 7, 1, 2, "doFireTick"),
        at("bed", 6, 10, 2, 1, "@bed"),
        at("keep", 5, 10, 1, 1, "keepInventory"),
        at("pearl", 6, 9, 1, 1, "enderPearlsVanishOnDeath"),
        at("gravity", 1, 11, 1, 1, "buildpaliDoBlockGravity"),
        at("vines2", 0, 12, 1, 6, "doVinesSpread"),
        at("mobs", 7, 12, 1, 1, "@mobs"),
        at("arrow", 3, 13, 1, 1, "projectilesCanBreakBlocks"),
        at("creeper", 6, 13, 1, 2, "doMobSpawning"),
        at("drops", 1, 14, 2, 1, "doTileDrops"),
        at("cart", 4, 14, 1, 1, "doEntityDrops"),
        at("water", 5, 15, 1, 1, "waterSourceConversion"),
        at("grief", 6, 15, 1, 1, "mobGriefing"),
        at("loot", 7, 15, 1, 1, "doMobLoot"),
        at("server", 2, 18, 1, 1, "@server"),
        at("craft", 3, 18, 1, 1, "doLimitedCrafting"),
        at("respawn", 4, 18, 1, 1, "doImmediateRespawn"));


    /** The cave's cells (air, or what stands in it). */
    public static final Set<Long> CAVE = new HashSet<>();
    /** Ores and such in the rock (block texture names). */
    static final Map<Long, String> VARIANTS = new HashMap<>();
    /** Blocks under the cave's floor that aren't the rock (the dead bush's sand, the nook's planks). */
    static final Map<Long, String> FLOOR = new HashMap<>();
    /** The cells the vines (on the back wall) cover: the ladders. */
    static final List<int[]> VINES = new ArrayList<>();

    static long key(int c, int r) {
        return ((long) c << 32) | (r & 0xFFFFFFFFL);
    }

    static void carve(int c0, int c1, int r0, int r1) {
        for (int c = c0; c <= c1; c++) for (int r = r0; r <= r1; r++) CAVE.add(key(c, r));
    }

    static {
        carve(4, 4, 6, 7);                  // the mouth at the cliff's foot, two tall
        carve(0, 3, 6, 8);                  // the cave by the plateau (rows 6-8) ...
        carve(1, 1, 5, 5);                  //   its ceiling up at col 1
        carve(4, 4, 8, 8);                  // the join to the nook
        carve(4, 7, 8, 10);                 // the nook (rows 8-10) ...
        carve(6, 6, 7, 7);                  //   its ceiling up at col 6
        carve(4, 4, 11, 11);                // the shaft down (col 4)
        carve(0, 7, 12, 14);                // the mine (rows 12-14) ...
        carve(1, 1, 11, 11);                //   its ceiling up at col 1
        carve(7, 7, 15, 15);                //   its floor a block down at col 7
        carve(0, 0, 15, 15);                // the shaft down (col 0)
        carve(0, 4, 16, 18);                // the deep chamber (rows 16-18)
        VARIANTS.put(key(1, 10), "coal_ore");
        VARIANTS.put(key(6, 7), "gravel");
        VARIANTS.put(key(3, 15), "andesite");
        VARIANTS.put(key(6, 16), "deepslate_iron_ore");
        VARIANTS.put(key(6, 17), "deepslate_coal_ore");
        FLOOR.put(key(3, 9), "sand");
        for (int c = 5; c <= 7; c++) FLOOR.put(key(c, 11), "oak_planks");
        for (int r = 6; r <= 13; r++) VINES.add(new int[]{4, r});
        for (int r = 12; r <= 17; r++) VINES.add(new int[]{0, r});
    }

    static boolean cave(int c, int r) {
        return CAVE.contains(key(c, r));
    }

    static int top(int c) {
        return c < CLIFF ? PLATEAU : LOW;
    }

    /** The block (texture name) of the ground at (c, r), or null for the sky. */
    static String ground(int c, int r) {
        int t = top(c);
        if (r < t) return null;
        if (r == t) return "grass_block_side";
        String v = FLOOR.get(key(c, r));
        if (v != null) return v;
        v = VARIANTS.get(key(c, r));
        if (v != null) return v;
        if (r <= t + 1) return "dirt";
        return r < 16 ? "stone" : r < 19 ? "deepslate" : "bedrock";
    }

    static boolean solid(int c, int r) {
        return c >= 0 && c < COLS && r >= 0 && r < ROWS && !cave(c, r) && ground(c, r) != null;
    }

    /**
     * The cells that hold something (a block, a plant, a placed thing), so are not air: in the cave and on the surface.
     * Liquids are in pits in the ground, which is already not air.
     */
    static final Set<Long> FILLED = new HashSet<>(List.of(
        key(0, 6), key(0, 7),                   // the dripstone block, the pointed dripstone under it
        key(2, 8), key(3, 8),                   // the campfire, the dead bush
        key(5, 10), key(6, 10), key(7, 10),     // the chest, the bed
        key(1, 14), key(3, 14), key(4, 14),     // the breaking block, the stone with the arrow, the rail
        key(2, 18), key(3, 18), key(4, 18),     // the command block, the crafting table, the respawn anchor
        key(6, 5), key(2, 3), key(3, 3), key(7, 5)));   // on the surface: wheat, powder snow, fire, a snow layer

    /** Where a player may not have two air cells over each other: the gap between the dripstone and the lava. */
    static final Set<Long> CRAMPED_OK = Set.of(key(0, 8));

    /** Air: the sky and the cave's cells, less what holds something. */
    static boolean air(int c, int r) {
        if (c < 0 || c >= COLS || r < 0 || r >= ROWS || FILLED.contains(key(c, r))) return false;
        return ground(c, r) == null || cave(c, r);
    }

    /** What is wrong with the picture (empty: nothing). */
    public static List<String> problems() {
        List<String> out = new ArrayList<>();
        // every air cell reaches the sky (row 0), through air
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{0, 0});
        seen.add(key(0, 0));
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int c = p[0] + d[0], r = p[1] + d[1];
                if (air(c, r) && seen.add(key(c, r))) queue.add(new int[]{c, r});
            }
        }
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                if (air(c, r) && !seen.contains(key(c, r))) out.add("air at (" + c + ", " + r + ") is cut off from the sky");
                // a player fits: a cave air cell has another air cell over or under it
                if (air(c, r) && cave(c, r) && !air(c, r - 1) && !air(c, r + 1) && !CRAMPED_OK.contains(key(c, r))) {
                    out.add("air at (" + c + ", " + r + ") is one block tall: a player doesn't fit");
                }
            }
        }
        // the things: inside the picture, on whole cells, no two flipping the same cell (one id each)
        Map<Long, String> taken = new HashMap<>();
        Set<String> ids = new HashSet<>();
        for (Spot s : SPOTS) {
            if (!ids.add(s.id())) out.add("two things named " + s.id());
            if (s.x() < 0 || s.y() < 0 || s.x() + s.w() > COLS * CELL || s.y() + s.h() > ROWS * CELL) {
                out.add(s.id() + " is outside the picture");
            }
            if (s.x() % CELL != 0 || s.y() % CELL != 0 || s.w() % CELL != 0 || s.h() % CELL != 0) {
                out.add(s.id() + " is not on whole cells");
            }
            for (int c = s.x() / CELL; c < (s.x() + s.w()) / CELL; c++) {
                for (int r = s.y() / CELL; r < (s.y() + s.h()) / CELL; r++) {
                    String was = taken.put(key(c, r), s.id());
                    if (was != null) out.add(s.id() + " and " + was + " both cover (" + c + ", " + r + ")");
                }
            }
        }
        return out;
    }
}
