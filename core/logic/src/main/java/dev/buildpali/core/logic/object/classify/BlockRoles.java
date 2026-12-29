package dev.buildpali.core.logic.object.classify;

import dev.buildpali.api.object.classify.ObjectScene;
import dev.buildpali.api.world.Block;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** What each block state of a scene can be part of (ground, trunk, crown, ...), read from its tags and state. */
final class BlockRoles {

    static final byte AIR = 0;
    /** Natural ground: stone, dirt, sand, ores, water. */
    static final byte GROUND = 1;
    /** Ground that trees grow on. */
    static final byte SOIL = 2;
    /** Grows or lies flat on the ground: short grass, flowers, a snow layer. */
    static final byte COVER = 3;
    static final byte TRUNK = 4;
    /** Roots standing above the ground, between a trunk and its soil. */
    static final byte ROOT = 5;
    static final byte CROWN = 6;
    /** A crown block somebody placed: it never withers. */
    static final byte PLACED_CROWN = 7;
    /** Hangs on trees: vines, cocoa, bee nests, propagules. */
    static final byte HANGING = 8;
    static final byte OTHER = 9;

    // vanilla blocks no tag covers
    private static final Set<String> TRUNK_IDS = ids("mushroom_stem");
    private static final Set<String> CROWN_IDS = ids("red_mushroom_block", "brown_mushroom_block", "shroomlight");
    private static final Set<String> HANGING_IDS = ids("vine", "cocoa", "mangrove_propagule", "weeping_vines",
        "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "moss_carpet");
    private static final Set<String> GROUND_IDS = ids("bedrock", "clay", "end_stone", "obsidian", "magma_block",
        "soul_sand", "soul_soil", "water", "lava", "dirt_path", "farmland", "smooth_basalt", "dripstone_block",
        "pointed_dripstone", "bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass", "infested_stone",
        "infested_deepslate");
    private static final Set<String> COVER_IDS = ids("brown_mushroom", "red_mushroom", "pink_petals", "sweet_berry_bush",
        "crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "dead_bush", "azalea",
        "flowering_azalea", "big_dripleaf", "big_dripleaf_stem", "small_dripleaf");

    private final byte[] roles;
    private final String[] kinds;

    BlockRoles(ObjectScene scene) {
        roles = new byte[scene.stateCount()];
        kinds = new String[scene.stateCount()];
        for (int s = 1; s < roles.length; s++) {
            Block block = scene.block(s);
            roles[s] = roleOf(block, scene.tags(s));
            kinds[s] = roles[s] == TRUNK ? woodKind(path(block.getId()))
                : roles[s] == CROWN || roles[s] == PLACED_CROWN ? crownKind(path(block.getId())) : "";
        }
    }

    byte role(int state) { return roles[state]; }

    /** For a trunk or crown state, the species its name says ({@code oak} for oak logs and oak leaves); else empty. */
    String kind(int state) { return kinds[state]; }

    private static byte roleOf(Block block, Set<String> tags) {
        String id = block.getId();
        if (tags.contains("minecraft:logs") || TRUNK_IDS.contains(id)) return TRUNK;
        if (tags.contains("minecraft:leaves")) {
            return "true".equals(block.getProperties().get("persistent")) ? PLACED_CROWN : CROWN;
        }
        if (tags.contains("minecraft:wart_blocks") || CROWN_IDS.contains(id)) return CROWN;
        if (id.equals("minecraft:mangrove_roots")) return ROOT;
        if (HANGING_IDS.contains(id) || id.equals("minecraft:bee_nest")) return HANGING;
        if (tags.contains("minecraft:dirt") || tags.contains("minecraft:nylium")) return SOIL;
        if (isGround(id, tags)) return GROUND;
        if (COVER_IDS.contains(id) || tags.contains("minecraft:flowers") || tags.contains("minecraft:saplings")
            || tags.contains("minecraft:replaceable")) return COVER;
        return OTHER;
    }

    private static boolean isGround(String id, Set<String> tags) {
        if (GROUND_IDS.contains(id)) return true;
        for (String t : new String[] {"overworld_carver_replaceables", "nether_carver_replaceables", "base_stone_overworld",
            "base_stone_nether", "sand", "ice", "coal_ores", "iron_ores", "copper_ores", "gold_ores", "redstone_ores",
            "lapis_ores", "diamond_ores", "emerald_ores"}) {
            if (tags.contains("minecraft:" + t)) return true;
        }
        return false;
    }

    private static String woodKind(String path) {
        if (path.equals("mushroom_stem")) return "mushroom";
        String p = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
        return cut(p, "_log", "_wood", "_stem", "_hyphae");
    }

    private static String crownKind(String path) {
        if (path.equals("nether_wart_block")) return "crimson";
        if (path.equals("shroomlight")) return "";
        String p = path.startsWith("flowering_") ? path.substring("flowering_".length()) : path;
        return cut(p, "_leaves", "_wart_block", "_block");
    }

    private static String cut(String s, String... endings) {
        for (String e : endings) if (s.endsWith(e)) return s.substring(0, s.length() - e.length());
        return s;
    }

    private static String path(String id) {
        return id.substring(id.indexOf(':') + 1);
    }

    private static Set<String> ids(String... paths) {
        Set<String> s = new HashSet<>();
        for (String p : Arrays.asList(paths)) s.add("minecraft:" + p);
        return s;
    }
}
