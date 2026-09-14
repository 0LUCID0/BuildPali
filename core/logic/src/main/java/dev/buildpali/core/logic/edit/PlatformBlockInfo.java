package dev.buildpali.core.logic.edit;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import dev.buildpali.core.logic.edit.mask.Mask;

/**
 * What only the game knows about blocks, for mask and pattern syntax: which block ids and
 * tags exist, what a tag holds, which blocks are solid, and every state a block can take.
 * The platform installs its implementation at start-up; until then (unit tests) the
 * answers are lenient — every id exists, no tags, solid means "not air", no state list.
 */
public interface PlatformBlockInfo {

    /** Whether {@code blockId} ("minecraft:stone") is a registered block. */
    boolean blockExists(String blockId);

    /** Whether the block tag {@code tagId} ("minecraft:wool") exists. */
    boolean tagExists(String tagId);

    /** Whether {@code blockId} is in the block tag {@code tagId}. */
    boolean inTag(String blockId, String tagId);

    /** The block ids in {@code tagId}, empty when it doesn't exist. */
    List<String> tagBlocks(String tagId);

    /** Whether {@code blockId} stops movement (WorldEdit's #solid), in its default state. */
    boolean isSolid(String blockId);

    /** Every state {@code blockId} can take, as property maps; empty when unknown. */
    List<Map<String, String>> allStates(String blockId);

    /** Whether {@code biomeId} ("minecraft:plains") is a registered biome. */
    boolean biomeExists(String biomeId);

    /** Resolves the surface block ID for a biome dynamically, or returns null to use heuristic fallback. */
    default String resolveBiomeSurface(String biomeId) {
        return null;
    }

    /** The installed implementation (never null). */
    /**
     * A block's colour (0xRRGGBB), as the game draws it on maps; -1 when it has none (air, glass).
     * Without the game: the image palette's colours.
     */
    default int colorOf(String blockId) {
        Integer c = ImagePalette.colors().get(namespaced(blockId));
        return c != null ? c : -1;
    }

    /**
     * Full, solid blocks to build with, id → colour, for patterns that pick a block by colour
     * (FAWE's #darken, #desaturate ...). Without the game: the image palette.
     */
    default Map<String, Integer> buildingColors() {
        return ImagePalette.colors();
    }

    static PlatformBlockInfo get() {
        return Holder.current;
    }

    /** Installs the platform's implementation; null restores the lenient default. */
    static void install(PlatformBlockInfo info) {
        Holder.current = info != null ? info : Holder.LENIENT;
    }

    /** Whether a platform implementation is installed (strict answers are available). */
    static boolean installed() {
        return Holder.current != Holder.LENIENT;
    }

    /** Normalises "stone" / "Minecraft:Stone" to "minecraft:stone". */
    static String namespaced(String id) {
        String s = id == null ? "" : id.trim().toLowerCase(java.util.Locale.ROOT);
        return s.indexOf(':') >= 0 ? s : "minecraft:" + s;
    }

    final class Holder {
        static final PlatformBlockInfo LENIENT = new PlatformBlockInfo() {
            @Override public boolean blockExists(String blockId) { return true; }
            @Override public boolean tagExists(String tagId) { return false; }
            @Override public boolean inTag(String blockId, String tagId) { return false; }
            @Override public List<String> tagBlocks(String tagId) { return Collections.emptyList(); }
            @Override public boolean isSolid(String blockId) { return !Mask.isAir(blockId); }
            @Override public List<Map<String, String>> allStates(String blockId) { return Collections.emptyList(); }
            @Override public boolean biomeExists(String biomeId) { return true; }
        };
        static volatile PlatformBlockInfo current = LENIENT;

        private Holder() {}
    }
}
