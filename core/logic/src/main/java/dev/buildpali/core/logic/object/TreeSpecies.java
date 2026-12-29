package dev.buildpali.core.logic.object;

import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** Turns a tree into another species: its logs and leaves change, its shape, log directions and all else stay. */
public final class TreeSpecies {

    private static final String[] LOGS = {"_log", "_stem"}, WOOD = {"_wood", "_hyphae"};

    private final String name, log, wood, strippedLog, strippedWood, leaves;

    private TreeSpecies(String name, String log, String wood, String leaves, Set<String> blocks) {
        this.name = name;
        this.log = log;
        this.wood = blocks.contains(wood) ? wood : log;
        this.strippedLog = blocks.contains(stripped(log)) ? stripped(log) : log;
        this.strippedWood = blocks.contains(stripped(wood)) ? stripped(wood) : this.wood;
        this.leaves = leaves;
    }

    public String name() { return name; }

    /**
     * The species the game's blocks make up, by name: {@code oak}, {@code mod:maple}. {@code blocks} are all block ids.
     * One needs a log and leaves of the same name; an azalea grows on oak, and the nether's have wart blocks.
     */
    public static Map<String, TreeSpecies> of(Set<String> blocks) {
        Map<String, TreeSpecies> all = new LinkedHashMap<>();
        for (String id : new TreeSet<>(blocks)) {
            if (!id.endsWith("_leaves")) continue;
            String stem = id.substring(0, id.length() - "_leaves".length());
            if (blocks.contains(stem + "_log")) add(all, stem, stem + "_log", stem + "_wood", id, blocks);
        }
        if (blocks.contains("minecraft:azalea_leaves")) {
            add(all, "minecraft:azalea", "minecraft:oak_log", "minecraft:oak_wood", "minecraft:azalea_leaves", blocks);
        }
        if (blocks.contains("minecraft:crimson_stem")) {
            add(all, "minecraft:crimson", "minecraft:crimson_stem", "minecraft:crimson_hyphae", "minecraft:nether_wart_block", blocks);
            add(all, "minecraft:warped", "minecraft:warped_stem", "minecraft:warped_hyphae", "minecraft:warped_wart_block", blocks);
        }
        return all;
    }

    private static void add(Map<String, TreeSpecies> all, String stem, String log, String wood, String leaves, Set<String> blocks) {
        String name = stem.startsWith("minecraft:") ? stem.substring("minecraft:".length()) : stem;
        all.put(name, new TreeSpecies(name, log, wood, leaves, blocks));
    }

    private static String stripped(String id) {
        int colon = id.indexOf(':') + 1;
        return id.substring(0, colon) + "stripped_" + id.substring(colon);
    }

    /** {@code tree} as this species, with its name to match. */
    public VoxelObject apply(VoxelObject tree) {
        Map<BlockPos3i, ClipboardBlockEntry> blocks = new HashMap<>(tree.blocks().size() * 2);
        for (Map.Entry<BlockPos3i, ClipboardBlockEntry> e : tree.blocks().entrySet()) {
            Block is = e.getValue().block(), becomes = apply(is);
            blocks.put(e.getKey(), is == becomes ? e.getValue() : new ClipboardBlockEntry(e.getKey(), becomes, e.getValue().entityData()));
        }
        String kind = name.substring(name.indexOf(':') + 1), was = tree.metadata().kind();
        VoxelObject next = tree.withBlocks(blocks);
        if (!was.isEmpty() && tree.name().startsWith(was)) next = next.withName(kind + tree.name().substring(was.length()));
        return next.withMetadata(tree.metadata().withFinding(kind, tree.metadata().origin(), tree.metadata().confidence()));
    }

    /** The block of this species for one of another; the block itself when it is neither log nor leaves. */
    Block apply(Block block) {
        String id = block.getId(), path = id.substring(id.indexOf(':') + 1);
        boolean bare = path.startsWith("stripped_");
        if (ends(path, LOGS)) return change(block, bare ? strippedLog : log);
        if (ends(path, WOOD)) return change(block, bare ? strippedWood : wood);
        if (path.endsWith("_leaves")) return change(block, leaves);
        if (!path.endsWith("wart_block")) return block;
        if (!leaves.endsWith("_leaves")) return change(block, leaves);
        // a wart block has no distance to its log, so as leaves it would wither
        Map<String, String> placed = new LinkedHashMap<>();
        placed.put("distance", "7");
        placed.put("persistent", "true");
        placed.put("waterlogged", "false");
        return SimpleBlock.of(leaves, placed);
    }

    private static Block change(Block from, String to) {
        if (from.getId().equals(to)) return from;
        boolean plain = to.endsWith("wart_block");
        return plain ? SimpleBlock.of(to) : SimpleBlock.of(to, from.getProperties());
    }

    private static boolean ends(String path, String[] endings) {
        for (String e : endings) if (path.endsWith(e)) return !path.equals("mushroom_stem");
        return false;
    }
}
