package dev.buildpali.core.logic.edit;

import dev.buildpali.api.world.Block;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import dev.buildpali.core.logic.edit.mask.Mask;
import java.util.LinkedHashMap;
import java.util.Locale;

/**
 * What only the game knows about blocks, for mask and pattern syntax: which block ids and
 * tags exist, what a tag holds, which blocks are solid, and every state a block can take.
 * The platform installs its implementation at start-up; until then (unit tests) the
 * answers are lenient — every id exists, no tags, solid means "not air", no state list.
 */
public interface PlatformBlockInfo {

    /** Whether {@code blockId} ("minecraft:stone") is a registered block. */
    boolean blockExists(String blockId);

    /** Registered counterpart with the same family role, or null if no counterpart is known. */
    default String materialVariant(String blockId, String fromBase, String toBase) {
        return null;
    }

    /** Counterpart of a form in the same block family, or null if the pair is unknown. */
    default String formVariant(String blockId, String fromForm, String toForm) {
        return null;
    }

    /** Whether the block tag {@code tagId} ("minecraft:wool") exists. */
    boolean tagExists(String tagId);

    /** Whether {@code blockId} is in the block tag {@code tagId}. */
    boolean inTag(String blockId, String tagId);

    /** The block ids in {@code tagId}, empty when it doesn't exist. */
    List<String> tagBlocks(String tagId);

    /** Whether {@code blockId} stops movement (WorldEdit's #solid), in its default state. */
    boolean isSolid(String blockId);

    /** Whether {@code blockId} fills its whole block (WorldEdit's #fullcube), in its default state. */
    default boolean isFullCube(String blockId) {
        return isSolid(blockId);
    }

    /**
     * How high {@code blockId} stands where something walks into it (its collision box top, blocks; 0 for none - air, a
     * flower, a carpet's 1/16 is 0.0625). Lenient default: 1 for solid blocks, else 0.
     */
    default double collisionHeight(String blockId) {
        return isSolid(blockId) ? 1 : 0;
    }

    /** Every state {@code blockId} can take, as property maps; empty when unknown. */
    List<Map<String, String>> allStates(String blockId);

    /**
     * Refuses a block whose data ({@link Block#getDataKey()}) cannot belong to it: it keeps no data, or none of a name
     * in it. Lenient default: everything fits.
     */
    default void requireDataFits(Block block) {
    }

    /** Whether {@code biomeId} ("minecraft:plains") is a registered biome. */
    boolean biomeExists(String biomeId);

    /** Resolves the surface block ID for a biome dynamically, or returns null to use heuristic fallback. */
    default String resolveBiomeSurface(String biomeId) {
        return null;
    }

    /** The installed implementation (never null). */
    /**
     * A block's colour (0xRRGGBB), its top face in the game's default resources ({@link BlockColorTable#vanilla()});
     * -1 when it has none (air, glass). A platform may fall back to the map colour for blocks the table lacks.
     */
    default int colorOf(String blockId) {
        return BlockColorTable.vanilla().top(namespaced(blockId));
    }

    /** As {@link #colorOf(String)}, in {@code playerId}'s pack when they sent its colours. */
    default int colorOf(String blockId, String playerId) {
        String id = namespaced(blockId);
        if (BlockColorTable.hasPlayerTable(playerId)) {
            int c = BlockColorTable.forPlayer(playerId).top(id);
            if (c >= 0) return c;
        }
        return colorOf(id);
    }

    /**
     * Full, solid blocks to build with, id → colour, for patterns that pick a block by colour
     * (FAWE's #darken, #desaturate ...). Without the game: the image palette.
     */
    default Map<String, Integer> buildingColors() {
        return ImagePalette.colors();
    }

    /** As {@link #buildingColors()}, coloured as {@code playerId}'s pack draws them when they sent its colours. */
    default Map<String, Integer> buildingColors(String playerId) {
        final Map<String, Integer> base = buildingColors();
        if (!BlockColorTable.hasPlayerTable(playerId)) return base;
        final BlockColorTable table = BlockColorTable.forPlayer(playerId);
        return table.derived(base, () -> {
            Map<String, Integer> out = new LinkedHashMap<String, Integer>();
            for (Map.Entry<String, Integer> e : base.entrySet()) {
                int c = table.top(e.getKey());
                out.put(e.getKey(), c >= 0 ? c : e.getValue());
            }
            return Collections.unmodifiableMap(out);
        });
    }

    /** The building blocks and the colour an in-game map draws each in before shading. Without the game: the image palette. */
    default Map<String, Integer> mapColors() {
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
        String s = id == null ? "" : id.trim().toLowerCase(Locale.ROOT);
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
