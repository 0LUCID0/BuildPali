package dev.buildpali.io.logic.schematic;

import dev.buildpali.api.nbt.NbtCompat;
import dev.buildpali.api.world.BlockPos3i;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Minecraft NBT Structure Format (.nbt) — read and write support.
 *
 * <p>This is the format used by MC's built-in Structure Blocks and exported via
 * {@code /structure save}.  Files are GZIP-compressed NBT compounds with the
 * layout:</p>
 *
 * <pre>
 * Compound {
 *   DataVersion: INT
 *   size: LIST[INT × 3]            // [width, height, depth]
 *   palette: LIST[Compound …]      // [{name:STRING, Properties:Compound?}, …]
 *   blocks: LIST[Compound …]       // [{pos:LIST[INT×3], state:INT}, …]
 *   entities: LIST[Compound …]     // optional
 * }
 * </pre>
 *
 * <p>Only the block data is handled here; entities are ignored on import and
 * omitted on export.</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class StructureFormat {

    public static final String FILE_EXTENSION = ".nbt";
    /** MC 1.21.1 data version. */
    private static final int DATA_VERSION = 3953;

    // NBT type IDs
    private static final byte TAG_END       = 0;
    private static final byte TAG_BYTE      = 1;
    private static final byte TAG_INT       = 3;
    private static final byte TAG_STRING    = 8;
    private static final byte TAG_LIST      = 9;
    private static final byte TAG_COMPOUND  = 10;

    private StructureFormat() {}

    // =========================================================================
    // Public API
    // =========================================================================

    /**
     * Checks whether the given filename has the {@code .nbt} extension.
     */
    public static boolean hasValidExtension(String filename) {
        return filename != null && filename.toLowerCase(Locale.ROOT).endsWith(FILE_EXTENSION);
    }

    /**
     * Ensures the filename ends with {@code .nbt}.
     */
    public static String ensureExtension(String filename) {
        if (filename == null) return null;
        return hasValidExtension(filename) ? filename : filename + FILE_EXTENSION;
    }

    // =========================================================================
    // Save
    // =========================================================================

    /**
     * Saves a block map as a Minecraft {@code .nbt} structure file.
     *
     * @param blocks  absolute-position → blockId map (e.g. from clipboard)
     * @param origin  the minimum-corner position used to compute relative coords
     * @param path    target file path (will be GZIP-compressed)
     * @throws IOException on I/O failure
     */
    public static void save(Map<BlockPos3i, String> blocks, BlockPos3i origin, Path path)
            throws IOException {

        // Compute bounding box and build palette in a single pass
        int originX = origin.getX();
        int originY = origin.getY();
        int originZ = origin.getZ();

        int maxX = 0, maxY = 0, maxZ = 0;
        List<String> palette = new ArrayList<>();
        Map<String, Integer> paletteIndex = new LinkedHashMap<>();

        for (Map.Entry<BlockPos3i, String> entry : blocks.entrySet()) {
            BlockPos3i pos = entry.getKey();
            int rx = pos.getX() - originX;
            int ry = pos.getY() - originY;
            int rz = pos.getZ() - originZ;
            if (rx > maxX) maxX = rx;
            if (ry > maxY) maxY = ry;
            if (rz > maxZ) maxZ = rz;

            String normalized = normalizeId(entry.getValue());
            if (!paletteIndex.containsKey(normalized)) {
                paletteIndex.put(normalized, palette.size());
                palette.add(normalized);
            }
        }
        int width  = maxX + 1;
        int height = maxY + 1;
        int depth  = maxZ + 1;

        Files.createDirectories(path.getParent() != null ? path.getParent() : path.toAbsolutePath().getParent());
        try (DataOutputStream dos = new DataOutputStream(
                new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(path))))) {

            // Root compound: TAG_COMPOUND + name ""
            dos.writeByte(TAG_COMPOUND);
            dos.writeUTF("");

            // DataVersion
            writeInt(dos, "DataVersion", DATA_VERSION);

            // size list
            dos.writeByte(TAG_LIST); dos.writeUTF("size");
            dos.writeByte(TAG_INT); dos.writeInt(3);
            dos.writeInt(width); dos.writeInt(height); dos.writeInt(depth);

            // palette list
            dos.writeByte(TAG_LIST); dos.writeUTF("palette");
            dos.writeByte(TAG_COMPOUND); dos.writeInt(palette.size());
            for (String blockId : palette) {
                writePaletteEntry(dos, blockId);
            }

            // blocks list
            dos.writeByte(TAG_LIST); dos.writeUTF("blocks");
            dos.writeByte(TAG_COMPOUND); dos.writeInt(blocks.size());
            Map<String, Integer> idToStateCache = new HashMap<>(paletteIndex.size());
            for (Map.Entry<BlockPos3i, String> entry : blocks.entrySet()) {
                BlockPos3i p = entry.getKey();
                int rx = p.getX() - originX;
                int ry = p.getY() - originY;
                int rz = p.getZ() - originZ;
                String val = entry.getValue();
                Integer state = idToStateCache.get(val);
                if (state == null) {
                    state = paletteIndex.get(normalizeId(val));
                    idToStateCache.put(val, state);
                }
                writeBlockEntry(dos, rx, ry, rz, state);
            }

            // entities list (empty)
            dos.writeByte(TAG_LIST); dos.writeUTF("entities");
            dos.writeByte(TAG_COMPOUND); dos.writeInt(0);

            // End root compound
            dos.writeByte(TAG_END);
        }
    }

    // =========================================================================
    // Load
    // =========================================================================

    /**
     * Result of loading a {@code .nbt} structure file.
     */
    public static class LoadResult {
        /** Relative-to-origin block positions → blockId. */
        public final Map<BlockPos3i, String> blocks;
        /** Structure dimensions [width, height, depth]. */
        public final int[] size;

        public LoadResult(Map<BlockPos3i, String> blocks, int[] size) {
            this.blocks = Collections.unmodifiableMap(blocks);
            this.size   = size;
        }
    }

    /**
     * Loads a {@code .nbt} structure file.
     *
     * @param path path to the file
     * @return loaded block data with relative coordinates
     * @throws IOException on I/O or format error
     */
    @SuppressWarnings("unchecked")
    public static LoadResult load(Path path) throws IOException {
        try (DataInputStream dis = new DataInputStream(
                new GZIPInputStream(new BufferedInputStream(Files.newInputStream(path))))) {

            // Skip root tag header (type + name)
            byte rootType = dis.readByte();
            if (rootType != TAG_COMPOUND) {
                throw new IOException("Expected root TAG_Compound, got: " + rootType);
            }
            dis.readUTF(); // root name (usually "")

            Map<String, Object> root = NbtCompat.readNbtCompound(dis);

            // size
            List<Object> sizeList = (List<Object>) root.get("size");
            if (sizeList == null || sizeList.size() < 3) {
                throw new IOException("Missing or invalid 'size' tag");
            }
            int width  = toInt(sizeList.get(0));
            int height = toInt(sizeList.get(1));
            int depth  = toInt(sizeList.get(2));

            // palette
            List<Object> paletteList = (List<Object>) root.get("palette");
            if (paletteList == null) throw new IOException("Missing 'palette' tag");
            List<String> palette = new ArrayList<>(paletteList.size());
            for (Object entry : paletteList) {
                Map<String, Object> pe = (Map<String, Object>) entry;
                String name = (String) pe.get("name");
                palette.add(name != null ? name : "minecraft:air");
            }

            // blocks
            List<Object> blockList = (List<Object>) root.get("blocks");
            int initialCapacity = blockList != null ? Math.max(16, (int) (blockList.size() / 0.75f + 1)) : 16;
            Map<BlockPos3i, String> result = new LinkedHashMap<>(initialCapacity);
            if (blockList != null) {
                for (Object be : blockList) {
                    Map<String, Object> b = (Map<String, Object>) be;
                    List<Object> posList = (List<Object>) b.get("pos");
                    int state = toInt(b.get("state"));
                    if (posList != null && posList.size() == 3 && state >= 0 && state < palette.size()) {
                        int rx = toInt(posList.get(0));
                        int ry = toInt(posList.get(1));
                        int rz = toInt(posList.get(2));
                        String blockId = palette.get(state);
                        if (!isAir(blockId)) {
                            result.put(new BlockPos3i(rx, ry, rz), blockId);
                        }
                    }
                }
            }

            return new LoadResult(result, new int[]{width, height, depth});
        }
    }

    // =========================================================================
    // Private helpers
    // =========================================================================

    private static void writeInt(DataOutputStream dos, String name, int value)
            throws IOException {
        dos.writeByte(TAG_INT);
        dos.writeUTF(name);
        dos.writeInt(value);
    }

    /**
     * Writes a single palette entry.
     * Format: TAG_String "name" = blockId  +  TAG_End
     * (Properties compound is omitted — block-state variants are encoded in the ID)
     */
    private static void writePaletteEntry(DataOutputStream dos, String blockId)
            throws IOException {
        // name tag
        dos.writeByte(TAG_STRING);
        dos.writeUTF("name");
        dos.writeUTF(blockId);
        // end compound
        dos.writeByte(TAG_END);
    }

    /**
     * Writes a single block entry.
     * Format: TAG_List "pos" (INT×3) + TAG_Int "state" + TAG_End
     */
    private static void writeBlockEntry(DataOutputStream dos, int x, int y, int z, int state)
            throws IOException {
        // pos
        dos.writeByte(TAG_LIST); dos.writeUTF("pos");
        dos.writeByte(TAG_INT); dos.writeInt(3);
        dos.writeInt(x); dos.writeInt(y); dos.writeInt(z);
        // state
        writeInt(dos, "state", state);
        // end
        dos.writeByte(TAG_END);
    }

    private static String normalizeId(String id) {
        if (id == null || id.isEmpty()) return "minecraft:air";
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private static boolean isAir(String id) {
        return id == null
            || id.equals("minecraft:air")
            || id.equals("air")
            || id.endsWith(":air");
    }

    private static int toInt(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        return 0;
    }
}

