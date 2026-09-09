package dev.buildpali.core.logic.clipboard.schematic;

/**
 * Sponge Schematic format constants and version information.
 *
 * <p>Based on the Sponge Schematic Specification v2 and v3.</p>
 *
 * @deprecated 이 클래스는 3dio 모듈로 이동되었습니다.
 *             {@link dev.buildpali.io.logic.schematic.SchematicFormat}를 사용하세요.
 * @see <a href="https://github.com/SpongePowered/Schematic-Specification">Sponge Schematic Specification</a>
 * @author BuildPali
 */
public final class SchematicFormat {

    private SchematicFormat() {}

    // ========================================================================
    // Format Versions
    // ========================================================================

    /** Sponge Schematic v1 (legacy) */
    public static final int VERSION_1 = 1;

    /** Sponge Schematic v2 (1.13+) */
    public static final int VERSION_2 = 2;

    /** Sponge Schematic v3 (latest) */
    public static final int VERSION_3 = 3;

    /** Current default version for writing */
    public static final int CURRENT_VERSION = VERSION_2;

    // ========================================================================
    // NBT Tag Names (Sponge Spec v2)
    // ========================================================================

    /** Root compound tag name (optional in some implementations) */
    public static final String TAG_SCHEMATIC = "Schematic";

    /** Version tag */
    public static final String TAG_VERSION = "Version";

    /** Data version tag (Minecraft data version) */
    public static final String TAG_DATA_VERSION = "DataVersion";

    /** Width (X-axis size) */
    public static final String TAG_WIDTH = "Width";

    /** Height (Y-axis size) */
    public static final String TAG_HEIGHT = "Height";

    /** Length (Z-axis size) */
    public static final String TAG_LENGTH = "Length";

    /** Palette compound tag */
    public static final String TAG_PALETTE = "Palette";

    /** Palette max ID */
    public static final String TAG_PALETTE_MAX = "PaletteMax";

    /** Block data byte array (varint encoded) */
    public static final String TAG_BLOCK_DATA = "BlockData";

    /** Block entities list */
    public static final String TAG_BLOCK_ENTITIES = "BlockEntities";

    /** Entities list */
    public static final String TAG_ENTITIES = "Entities";

    /** Metadata compound */
    public static final String TAG_METADATA = "Metadata";

    /** Offset array [x, y, z] */
    public static final String TAG_OFFSET = "Offset";

    // ========================================================================
    // Block Entity Tags
    // ========================================================================

    public static final String TAG_BE_ID = "Id";
    public static final String TAG_BE_POS = "Pos";

    // ========================================================================
    // Metadata Tags
    // ========================================================================

    public static final String TAG_META_NAME = "Name";
    public static final String TAG_META_AUTHOR = "Author";
    public static final String TAG_META_DATE = "Date";
    public static final String TAG_META_REQUIRED_MODS = "RequiredMods";

    // ========================================================================
    // File Extension
    // ========================================================================

    /** Standard schematic file extension */
    public static final String FILE_EXTENSION = ".schem";

    /** Legacy schematic file extension (MCEdit) */
    public static final String LEGACY_FILE_EXTENSION = ".schematic";

    // ========================================================================
    // Data Version Mapping (Minecraft versions)
    // ========================================================================

    /** Minecraft 1.13 data version */
    public static final int DATA_VERSION_1_13 = 1519;

    /** Minecraft 1.16 data version */
    public static final int DATA_VERSION_1_16 = 2566;

    /** Minecraft 1.17 data version */
    public static final int DATA_VERSION_1_17 = 2724;

    /** Minecraft 1.18 data version */
    public static final int DATA_VERSION_1_18 = 2860;

    /** Minecraft 1.19 data version */
    public static final int DATA_VERSION_1_19 = 3105;

    /** Minecraft 1.20 data version */
    public static final int DATA_VERSION_1_20 = 3463;

    /** Minecraft 1.21 data version */
    public static final int DATA_VERSION_1_21 = 3953;

    // ========================================================================
    // Utility Methods
    // ========================================================================

    /**
     * Checks if a file has a valid schematic extension.
     *
     * @param filename the filename to check
     * @return true if it has .schem or .schematic extension
     */
    public static boolean hasValidExtension(String filename) {
        if (filename == null) return false;
        String lower = filename.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(FILE_EXTENSION) || lower.endsWith(LEGACY_FILE_EXTENSION);
    }

    /**
     * Ensures a filename has the .schem extension.
     *
     * @param filename the filename
     * @return filename with .schem extension
     */
    public static String ensureExtension(String filename) {
        if (filename == null) return null;
        if (hasValidExtension(filename)) return filename;
        return filename + FILE_EXTENSION;
    }

    /**
     * Calculates the index in the block data array for a position.
     * Uses the standard (Y * length + Z) * width + X ordering.
     *
     * @param x X coordinate (0 to width-1)
     * @param y Y coordinate (0 to height-1)
     * @param z Z coordinate (0 to length-1)
     * @param width schematic width
     * @param length schematic length
     * @return the array index
     */
    public static int getBlockIndex(int x, int y, int z, int width, int length) {
        return (y * length + z) * width + x;
    }

    /**
     * Calculates coordinates from block data index.
     *
     * @param index the array index
     * @param width schematic width
     * @param length schematic length
     * @return array of [x, y, z]
     */
    public static int[] getCoordinates(int index, int width, int length) {
        int x = index % width;
        int z = (index / width) % length;
        int y = index / (width * length);
        return new int[] { x, y, z };
    }
}

