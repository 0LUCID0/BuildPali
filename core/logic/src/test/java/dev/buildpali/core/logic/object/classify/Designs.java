package dev.buildpali.core.logic.object.classify;

import dev.buildpali.core.logic.object.classify.Scenes.Design;
import dev.buildpali.core.logic.object.classify.Scenes.Kind;

import java.util.Random;

/** Draws the things people build for the evaluation scenes: houses, towers, props, redstone and hand-built trees. */
final class Designs {

    private static final String[] WOODS = {"oak", "spruce", "birch", "dark_oak", "acacia", "cherry"};

    private Designs() {}

    private static String any(Random r, String... of) { return of[r.nextInt(of.length)]; }

    /** A frame of logs, walls, a floor with furniture, windows, a door, a chimney, and a gabled roof of stairs. */
    static Design timberHouse(Random r) {
        String wood = any(r, WOODS), wall = any(r, "white_terracotta", wood + "_planks", "bricks", "white_concrete", "calcite", "stripped_" + wood + "_log[axis=y]");
        String roof = any(r, "spruce_stairs", "deepslate_tile_stairs", "dark_oak_stairs", "stone_brick_stairs");
        int w = 7 + 2 * r.nextInt(3), d = 6 + 2 * r.nextInt(3), h = 4 + r.nextInt(2);
        Design b = new Design("timber house", Kind.BUILDING);
        b.fill(1, 0, 1, w - 1, 0, d - 1, any(r, "cobblestone", "stone_bricks", "stone"));
        b.fill(2, 0, 2, w - 2, 0, d - 2, wood + "_planks");
        for (int y = 1; y < h; y++) for (int x = 1; x < w; x++) for (int z = 1; z < d; z++) {
            boolean sx = x == 1 || x == w - 1, sz = z == 1 || z == d - 1;
            if (!sx && !sz) { b.put(x, y, z, "air"); continue; }
            b.put(x, y, z, sx && sz ? wood + "_log[axis=y]" : y == 2 && (x + z) % 3 == 0 ? "glass_pane" : wall);
        }
        for (int x = 1; x < w; x++) { b.put(x, h, 1, wood + "_log[axis=x]"); b.put(x, h, d - 1, wood + "_log[axis=x]"); }
        for (int z = 1; z < d; z++) { b.put(1, h, z, wood + "_log[axis=z]"); b.put(w - 1, h, z, wood + "_log[axis=z]"); }
        b.put(w / 2, 1, 1, wood + "_door[half=lower]").put(w / 2, 2, 1, wood + "_door[half=upper]");
        b.put(3, 1, 3, "crafting_table").put(w - 3, 1, d - 3, "chest").put(3, 1, d - 3, "red_bed[part=foot]");
        for (int i = 0; i * 2 <= d; i++) for (int x = 0; x <= w; x++) {   // each course a block up and a block in
            b.put(x, h + i, i, roof + "[facing=south]").put(x, h + i, d - i, roof + "[facing=north]");
            if (x == 1 || x == w - 1) for (int z = i + 1; z < d - i; z++) b.put(x, h + i, z, wall);
        }
        if (r.nextBoolean()) for (int y = 1; y < h + 4; y++) b.put(w - 2, y, d - 2, "bricks");
        return b;
    }

    /** Flat-roofed and of blocks the land is made of too: terracotta, sandstone, stone, packed ice. */
    static Design landHouse(Random r) {
        String wall = any(r, "terracotta", "orange_terracotta", "sandstone", "stone", "andesite", "packed_ice", "deepslate");
        int w = 6 + r.nextInt(5), d = 6 + r.nextInt(4), h = 4 + r.nextInt(3);
        Design b = new Design("house of " + wall, Kind.BUILDING);
        b.fill(0, 0, 0, w, 0, d, wall);
        for (int y = 1; y <= h; y++) for (int x = 0; x <= w; x++) for (int z = 0; z <= d; z++) {
            boolean side = x == 0 || x == w || z == 0 || z == d;
            b.put(x, y, z, y == h ? wall : !side ? "air" : y == 2 && (x + z) % 3 == 1 ? "glass" : wall);
        }
        b.put(w / 2, 1, 0, "iron_door[half=lower]").put(w / 2, 2, 0, "iron_door[half=upper]");
        b.put(1, 1, d - 1, "chest").put(w - 1, 1, d - 1, "furnace").put(1, h - 1, 1, "lantern[hanging=true]");
        for (int x = 0; x <= w; x += 2) b.put(x, h + 1, 0, "stone_slab").put(x, h + 1, d, "stone_slab");
        return b;
    }

    /** A round tower with floors and battlements. */
    static Design tower(Random r) {
        String wall = any(r, "stone_bricks", "cobblestone", "deepslate_bricks", "polished_andesite");
        int radius = 3 + r.nextInt(2), h = 10 + r.nextInt(6), c = radius;
        Design b = new Design("tower", Kind.BUILDING);
        for (int y = 0; y <= h; y++) for (int x = 0; x <= 2 * c; x++) for (int z = 0; z <= 2 * c; z++) {
            double at = Math.hypot(x - c, z - c);
            if (at > radius + 0.4) continue;
            boolean shell = at > radius - 0.7;
            if (y == h) { if (shell && (x + z) % 2 == 0) b.put(x, y, z, wall); }
            else b.put(x, y, z, shell ? y % 4 == 2 && (x == c || z == c) ? "iron_bars" : wall : y % 5 == 0 || y == h - 1 ? "spruce_planks" : "air");
        }
        return b.put(c, 1, 0, "spruce_door[half=lower]").put(c, 2, 0, "spruce_door[half=upper]");
    }

    /** A straight wall with a walk on it. */
    static Design cityWall(Random r) {
        String wall = any(r, "stone_bricks", "cobblestone", "bricks");
        Design b = new Design("wall", Kind.BUILDING).fill(0, 0, 0, 16 + r.nextInt(8), 5, 2, wall);
        int end = b.box()[3];
        for (int x = 0; x <= end; x += 2) b.put(x, 6, 0, wall).put(x, 6, 2, wall);
        return b;
    }

    static Design prop(Random r, int which) {
        Design b;
        switch (which) {
            case 0:
                b = new Design("lamp post", Kind.DECORATION);
                b.put(0, 0, 0, "stone_bricks").fill(0, 1, 0, 0, 3, 0, any(r, "oak_fence", "cobblestone_wall", "spruce_fence"));
                return b.put(0, 4, 0, any(r, "lantern", "glowstone", "sea_lantern", "redstone_lamp"));
            case 1:
                b = new Design("fountain", Kind.DECORATION).fill(0, 0, 0, 4, 0, 4, "stone_bricks").fill(0, 1, 0, 4, 1, 4, "stone_brick_slab");
                b.fill(1, 1, 1, 3, 1, 3, "water").fill(2, 1, 2, 2, 3, 2, "stone_brick_wall");
                for (int x = 1; x < 4; x++) for (int z = 1; z < 4; z++) if (x != 2 || z != 2) b.land.add(java.util.Arrays.asList(x, 1, z));
                return b.put(2, 4, 2, "sea_lantern");
            case 2: {
                String m = any(r, "quartz_block", "smooth_stone", "oxidized_copper", "white_wool");
                b = new Design("statue", Kind.DECORATION).fill(0, 0, 0, 4, 1, 4, "polished_andesite");
                b.fill(1, 2, 2, 1, 4, 2, m).fill(3, 2, 2, 3, 4, 2, m).fill(1, 5, 2, 3, 7, 2, m).fill(0, 6, 2, 0, 7, 2, m).fill(4, 6, 2, 4, 9, 2, m);
                return b.put(2, 8, 2, m).put(2, 9, 2, "carved_pumpkin");
            }
            case 3:
                b = new Design("bench", Kind.DECORATION);
                return b.put(0, 1, 0, "spruce_trapdoor").put(1, 1, 0, "spruce_stairs").put(2, 1, 0, "spruce_stairs").put(3, 1, 0, "spruce_stairs").put(4, 1, 0, "spruce_trapdoor");
            default:
                b = new Design("market stall", Kind.DECORATION);
                for (int x = 0; x <= 3; x += 3) for (int z = 0; z <= 2; z += 2) b.fill(x, 1, z, x, 2, z, "oak_fence");
                b.fill(1, 1, 0, 2, 1, 0, "barrel");
                for (int x = 0; x <= 3; x++) b.fill(x, 3, 0, x, 3, 2, x % 2 == 0 ? "red_wool" : "white_wool");
                return b;
        }
    }

    /** Circuits on a floor of plain blocks, or laid straight on the grass. */
    static Design redstone(Random r, int which) {
        Design b = new Design("redstone", Kind.REDSTONE);
        String floor = any(r, "white_wool", "smooth_stone", "stone", "light_blue_concrete");
        switch (which) {
            case 0:   // a clock of repeaters with lamps
                b.fill(0, 1, 0, 7, 1, 5, floor);
                for (int x = 0; x <= 7; x++) for (int z = 0; z <= 5; z += 5) b.put(x, 2, z, x % 3 == 1 ? "repeater[delay=4]" : "redstone_wire");
                for (int z = 1; z < 5; z++) b.put(0, 2, z, "redstone_wire").put(7, 2, z, "comparator[mode=compare]");
                return b.fill(3, 2, 2, 4, 2, 3, "redstone_lamp");
            case 1:   // a sorter: hoppers, chests, comparators
                for (int i = 0; i < 4; i++) {
                    b.put(i, 1, 0, "chest").put(i, 2, 1, "hopper").put(i, 3, 1, "hopper").put(i, 3, 2, "comparator").put(i, 2, 2, floor)
                        .put(i, 1, 2, "redstone_torch").put(i, 1, 3, floor).put(i, 2, 3, "redstone_wire").put(i, 1, 1, "hopper");
                }
                return b;
            case 2:   // a piston door in a wall piece
                b.fill(0, 1, 0, 8, 1, 2, floor).fill(0, 2, 1, 8, 4, 1, floor);
                b.fill(4, 2, 1, 4, 3, 1, "air");
                for (int x = 2; x <= 6; x += 4) for (int y = 2; y <= 3; y++) b.put(x, y, 1, "sticky_piston").put(x, y, 0, "redstone_wire").put(x == 2 ? 1 : 7, y, 1, "observer");
                for (int x = 1; x <= 7; x++) b.put(x, 2, 2, x % 4 == 0 ? "repeater" : "redstone_wire");
                return b;
            default:  // wire on the grass from a lever to a lamp
                for (int x = 1; x <= 12; x++) b.put(x, 1, 1, x % 5 == 0 ? "repeater" : "redstone_wire");
                return b.put(0, 1, 1, "lever").put(13, 1, 1, "redstone_lamp");
        }
    }

    /** Hand-built trees that use more than one wood and a crown of placed leaves. */
    static Design tree(Random r, int which) {
        Design b = new Design("built tree " + which, Kind.BUILT_TREE);
        String leaves = any(r, "oak_leaves", "azalea_leaves", "jungle_leaves") + "[distance=7,persistent=true]";
        String more = any(r, "spruce_leaves", "moss_block", "dark_oak_leaves");
        if (more.endsWith("leaves")) more += "[distance=7,persistent=true]";
        int c = 6, h = 7 + r.nextInt(4);
        switch (which) {
            case 0:   // two woods, roots round the foot, branches to the crown
                for (int y = 1; y <= h; y++) b.put(c, y, c, y < 4 ? "dark_oak_wood[axis=y]" : "spruce_wood[axis=y]");
                b.put(c + 1, 1, c, "dark_oak_wood[axis=x]").put(c, 1, c - 1, "dark_oak_wood[axis=z]").put(c - 1, 1, c, "spruce_wood[axis=x]");
                for (int i = 1; i <= 3; i++) b.put(c + i, h - 3 + i, c, "spruce_wood[axis=x]").put(c - i, h - 2 + i, c, "spruce_wood[axis=x]");
                break;
            case 1:   // a trunk of planks, walls and terracotta
                for (int y = 1; y <= h; y++) b.put(c, y, c, any(r, "brown_terracotta", "spruce_planks", "mud_bricks", "stripped_dark_oak_wood[axis=y]"));
                b.put(c + 1, 1, c, "mud_brick_wall").put(c, 1, c + 1, "spruce_planks");
                for (int i = 1; i <= 2; i++) b.put(c + i, h - 1, c, "spruce_fence").put(c, h - 1, c - i, "spruce_fence");
                break;
            default:  // a bush-like fence trunk
                for (int y = 1; y <= h; y++) b.put(c, y, c, "dark_oak_fence");
        }
        double rx = 3.2 + r.nextDouble() * 1.6, ry = 2.2 + r.nextDouble();
        for (int x = 0; x <= 12; x++) for (int y = h - 3; y <= h + 4; y++) for (int z = 0; z <= 12; z++) {
            double at = Math.pow((x - c) / rx, 2) + Math.pow((y - h) / ry, 2) + Math.pow((z - c) / rx, 2);
            if (at <= 1 + r.nextDouble() * 0.15 && !b.cells.containsKey(java.util.Arrays.asList(x, y, z))) b.put(x, y, z, r.nextInt(5) == 0 ? more : leaves);
        }
        return b;
    }
}
