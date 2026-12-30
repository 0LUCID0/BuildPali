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

    // what a block says of the thing it is part of
    /** Only circuits have it: wire, repeaters, pistons. */
    static final int CIRCUIT = 1;
    /** Circuits and houses have it: hoppers, buttons, lamps. */
    static final int MACHINE = 2;
    /** Doors, windows, beds: somebody lives there. */
    static final int HOME = 4;
    /** Lies flat on the ground where people walk: a slab, a carpet, a rail. */
    static final int FLAT = 8;
    /** Loose ground people lay paths of, and the world has too. */
    static final int LOOSE = 16;
    /** Only people lay it, in the ground: a dirt path. */
    static final int TRODDEN = 32;
    /** Ground that walls are built of too: stone, terracotta, packed ice. */
    static final int MASONRY = 64;
    /** Not ground, but the world has it on its own: glowstone, bones, a pumpkin. */
    static final int WILD = 128;
    static final int FENCE = 256;
    static final int LIQUID = 512;
    /** Lies on what is below it and falls with it. */
    static final int SNOW = 1024;

    // vanilla blocks no tag covers
    private static final Set<String> TRUNK_IDS = ids("mushroom_stem");
    private static final Set<String> CROWN_IDS = ids("red_mushroom_block", "brown_mushroom_block", "shroomlight");
    private static final Set<String> HANGING_IDS = ids("vine", "cocoa", "mangrove_propagule", "weeping_vines",
        "weeping_vines_plant", "twisting_vines", "twisting_vines_plant", "moss_carpet");
    private static final Set<String> GROUND_IDS = ids("bedrock", "clay", "end_stone", "obsidian", "magma_block",
        "soul_sand", "soul_soil", "water", "lava", "dirt_path", "farmland", "smooth_basalt", "dripstone_block",
        "pointed_dripstone", "bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass", "infested_stone",
        "infested_deepslate", "amethyst_block", "budding_amethyst", "powder_snow", "sculk", "suspicious_sand",
        "suspicious_gravel", "snow_block");
    private static final Set<String> COVER_IDS = ids("brown_mushroom", "red_mushroom", "pink_petals", "sweet_berry_bush",
        "crimson_roots", "warped_roots", "nether_sprouts", "crimson_fungus", "warped_fungus", "dead_bush", "azalea",
        "flowering_azalea", "big_dripleaf", "big_dripleaf_stem", "small_dripleaf", "bamboo", "cactus", "sugar_cane",
        "sculk_vein", "amethyst_cluster", "large_amethyst_bud", "medium_amethyst_bud", "small_amethyst_bud", "lily_pad",
        "sea_pickle", "cobweb", "spore_blossom", "turtle_egg", "frogspawn", "torchflower", "pitcher_plant");
    private static final Set<String> CIRCUIT_IDS = ids("redstone_wire", "repeater", "comparator", "redstone_torch",
        "redstone_wall_torch", "observer", "piston", "sticky_piston", "piston_head", "redstone_block", "target");
    private static final Set<String> MACHINE_IDS = ids("hopper", "dispenser", "dropper", "crafter", "redstone_lamp", "lever",
        "tripwire", "tripwire_hook", "daylight_detector", "note_block", "slime_block", "honey_block", "tnt");
    private static final Set<String> LOOSE_IDS = ids("gravel", "coarse_dirt", "rooted_dirt", "packed_mud");
    private static final Set<String> WILD_IDS = ids("glowstone", "bone_block", "pumpkin", "melon", "sponge", "wet_sponge",
        "chorus_plant", "chorus_flower", "sculk_shrieker", "sculk_sensor", "sculk_catalyst", "bee_nest", "mossy_cobblestone", "vine", "cave_vines", "cave_vines_plant", "moss_carpet", "ochre_froglight");
    private static final Set<String> NOT_MASONRY = ids("bedrock", "clay", "magma_block", "soul_sand", "soul_soil", "water", "lava",
        "dirt_path", "farmland", "pointed_dripstone", "bubble_column", "kelp", "kelp_plant", "seagrass", "tall_seagrass",
        "gravel", "sand", "red_sand", "suspicious_sand", "suspicious_gravel", "powder_snow", "sculk", "budding_amethyst", "ice");

    private final byte[] roles;
    private final int[] traits;
    private final String[] materials;
    private final String[] kinds;

    BlockRoles(ObjectScene scene) {
        roles = new byte[scene.stateCount()];
        kinds = new String[scene.stateCount()];
        traits = new int[scene.stateCount()];
        materials = new String[scene.stateCount()];
        for (int s = 1; s < roles.length; s++) {
            Block block = scene.block(s);
            roles[s] = roleOf(block, scene.tags(s));
            traits[s] = traitsOf(block, scene.tags(s), roles[s]);
            materials[s] = material(path(block.getId()));
            kinds[s] = roles[s] == TRUNK ? woodKind(path(block.getId()))
                : roles[s] == CROWN || roles[s] == PLACED_CROWN ? crownKind(path(block.getId())) : "";
        }
    }

    byte role(int state) { return roles[state]; }

    /** For a trunk or crown state, the species its name says ({@code oak} for oak logs and oak leaves); else empty. */
    String kind(int state) { return kinds[state]; }

    boolean is(int state, int trait) { return (traits[state] & trait) != 0; }

    /** What it is made of: {@code spruce} for spruce planks and stairs, {@code stone_brick} for stone brick slabs. */
    String material(int state) { return materials[state]; }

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
        if (id.equals("minecraft:snow")) return COVER;   // a layer; a tag counts it as land
        if (isGround(id, tags)) return GROUND;
        if (COVER_IDS.contains(id) || tags.contains("minecraft:flowers") || tags.contains("minecraft:saplings")
            || tags.contains("minecraft:replaceable")) return COVER;
        return OTHER;
    }

    private static int traitsOf(Block block, Set<String> tags, byte role) {
        String id = block.getId(), path = path(id);
        int t = 0;
        if (CIRCUIT_IDS.contains(id)) t |= CIRCUIT;
        if (MACHINE_IDS.contains(id) || tags.contains("minecraft:buttons") || tags.contains("minecraft:pressure_plates")) t |= MACHINE;
        if (tags.contains("minecraft:doors") || path.endsWith("_bed") || path.endsWith("glass") || path.endsWith("glass_pane")
            || path.equals("iron_bars")) t |= HOME;
        if (tags.contains("minecraft:rails") || tags.contains("minecraft:wool_carpets")
            || tags.contains("minecraft:slabs") && "bottom".equals(block.getProperties().getOrDefault("type", "bottom"))) t |= FLAT;
        if (LOOSE_IDS.contains(id)) t |= LOOSE;
        if (id.equals("minecraft:dirt_path")) t |= TRODDEN;
        if (role == GROUND && !NOT_MASONRY.contains(id) && !path.contains("_ore") && !path.startsWith("infested")) t |= MASONRY;
        if (WILD_IDS.contains(id)) t |= WILD;
        if (tags.contains("minecraft:fences") || tags.contains("minecraft:walls") || tags.contains("minecraft:fence_gates")) t |= FENCE;
        if (id.equals("minecraft:water") || id.equals("minecraft:lava")) t |= LIQUID;
        if (id.equals("minecraft:snow")) t |= SNOW;
        return t;
    }

    private static String material(String path) {
        String p = path.startsWith("stripped_") ? path.substring("stripped_".length()) : path;
        if (p.endsWith("_bricks")) p = p.substring(0, p.length() - 1);
        return cut(p, "_planks", "_stairs", "_slab", "_fence_gate", "_fence", "_wall", "_log", "_wood", "_stem", "_hyphae", "_trapdoor", "_door");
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
