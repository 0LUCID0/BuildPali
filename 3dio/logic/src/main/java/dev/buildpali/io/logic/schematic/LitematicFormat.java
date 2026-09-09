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
 * Litematica Schematic Format (.litematic) — read and write support.
 *
 * <p>Litematica uses GZIP-compressed NBT with a bit-packed block storage
 * inside each "region" sub-compound.  The format in brief:</p>
 *
 * <pre>
 * Compound {
 *   Version:     INT  (currently 6)
 *   MinecraftDataVersion: INT
 *   Metadata: Compound { … }
 *   Regions: Compound {
 *     "&lt;regionName&gt;": Compound {
 *       Position: Compound { x, y, z }
 *       Size:     Compound { x, y, z }
 *       BlockStatePalette: LIST[Compound { Name, Properties }]
 *       BlockStates:       LONG_ARRAY  (bit-packed palette indices)
 *       Entities:          LIST
 *       TileEntities:      LIST
 *     }
 *   }
 * }
 * </pre>
 *
 * <p>On <strong>load</strong>: all regions are merged into a single block map
 * with absolute coordinates.  The first region's position is used as the
 * overall origin.</p>
 *
 * <p>On <strong>save</strong>: the block map is stored as a single region
 * named {@code "Main"} with its origin at (0,0,0).</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class LitematicFormat {

    public static final String FILE_EXTENSION = ".litematic";
    private static final int FORMAT_VERSION = 6;
    private static final int DATA_VERSION   = 3953; // MC 1.21.1

    // NBT type IDs
    private static final byte TAG_END      = 0;
    private static final byte TAG_INT      = 3;
    private static final byte TAG_LONG     = 4;
    private static final byte TAG_STRING   = 8;
    private static final byte TAG_LIST     = 9;
    private static final byte TAG_COMPOUND = 10;
    private static final byte TAG_LONGARRAY = 12;

    private LitematicFormat() {}

    public static boolean hasValidExtension(String filename) {
        return filename != null && filename.toLowerCase(Locale.ROOT).endsWith(FILE_EXTENSION);
    }

    // =========================================================================
    // Load
    // =========================================================================

    public static class LoadResult {
        public final Map<BlockPos3i, String> blocks;
        public final int width, height, depth;

        public LoadResult(Map<BlockPos3i, String> blocks, int w, int h, int d) {
            this.blocks = Collections.unmodifiableMap(blocks);
            this.width = w; this.height = h; this.depth = d;
        }
    }

    @SuppressWarnings("unchecked")
    public static LoadResult load(Path path) throws IOException {
        try (DataInputStream dis = new DataInputStream(
                new GZIPInputStream(new BufferedInputStream(Files.newInputStream(path))))) {

            byte rootType = dis.readByte();
            if (rootType != TAG_COMPOUND) throw new IOException("Expected root TAG_Compound");
            dis.readUTF(); // root name (usually "")

            Map<String, Object> root = NbtCompat.readNbtCompound(dis);

            Map<String, Object> regions =
                (Map<String, Object>) root.get("Regions");
            if (regions == null) throw new IOException("Missing 'Regions' tag");

            Map<BlockPos3i, String> allBlocks = new LinkedHashMap<>();
            int maxW = 0, maxH = 0, maxD = 0;

            for (Map.Entry<String, Object> regionEntry : regions.entrySet()) {
                Map<String, Object> region = (Map<String, Object>) regionEntry.getValue();

                // Size
                Map<String, Object> sizeTag = (Map<String, Object>) region.get("Size");
                if (sizeTag == null) continue;
                int sizeX = Math.abs(toInt(sizeTag.get("x")));
                int sizeY = Math.abs(toInt(sizeTag.get("y")));
                int sizeZ = Math.abs(toInt(sizeTag.get("z")));
                if (sizeX == 0 || sizeY == 0 || sizeZ == 0) continue;

                // Palette
                List<Object> paletteList = (List<Object>) region.get("BlockStatePalette");
                if (paletteList == null) continue;
                List<String> palette = new ArrayList<>(paletteList.size());
                for (Object pe : paletteList) {
                    Map<String, Object> entry = (Map<String, Object>) pe;
                    String name = (String) entry.get("Name");
                    palette.add(name != null ? name : "minecraft:air");
                }

                // Block states (bit-packed long array)
                long[] blockStates = (long[]) region.get("BlockStates");
                if (blockStates == null) continue;

                int bits = Math.max(4, requiredBits(palette.size()));
                long mask = (1L << bits) - 1L;
                int blocksPerLong = 64 / bits;

                int total = sizeX * sizeY * sizeZ;
                int longIdx = 0;
                int blockInLong = 0;
                long packed = blockStates.length > 0 ? blockStates[0] : 0L;

                int x = 0, y = 0, z = 0;
                for (int i = 0; i < total; i++) {
                    if (longIdx >= blockStates.length) break;
                    int paletteIdx = (int) ((packed >> (blockInLong * bits)) & mask);

                    blockInLong++;
                    if (blockInLong == blocksPerLong) {
                        blockInLong = 0;
                        longIdx++;
                        if (longIdx < blockStates.length) {
                            packed = blockStates[longIdx];
                        }
                    }

                    if (paletteIdx >= 0 && paletteIdx < palette.size()) {
                        String blockId = palette.get(paletteIdx);
                        if (!isAir(blockId)) {
                            allBlocks.put(new BlockPos3i(x, y, z), blockId);
                        }
                    }

                    // Incremental coordinate advance: x + z*sizeX + y*sizeX*sizeZ
                    x++;
                    if (x == sizeX) {
                        x = 0;
                        z++;
                        if (z == sizeZ) {
                            z = 0;
                            y++;
                        }
                    }
                }

                if (sizeX > maxW) maxW = sizeX;
                if (sizeY > maxH) maxH = sizeY;
                if (sizeZ > maxD) maxD = sizeZ;
            }

            return new LoadResult(allBlocks, maxW, maxH, maxD);
        }
    }

    // =========================================================================
    // Save
    // =========================================================================

    public static void save(Map<BlockPos3i, String> blocks, String name, Path path)
            throws IOException {

        // Bounding box
        int maxX = 0, maxY = 0, maxZ = 0;
        for (BlockPos3i p : blocks.keySet()) {
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        int sizeX = maxX + 1, sizeY = maxY + 1, sizeZ = maxZ + 1;

        // Build palette
        List<String> palette = new ArrayList<>();
        palette.add("minecraft:air"); // index 0
        Map<String, Integer> paletteIndex = new LinkedHashMap<>();
        paletteIndex.put("minecraft:air", 0);
        for (String id : blocks.values()) {
            String nid = normalizeId(id);
            if (!paletteIndex.containsKey(nid)) {
                paletteIndex.put(nid, palette.size());
                palette.add(nid);
            }
        }

        // Pack block states (Zero division stride packing)
        int bits = Math.max(4, requiredBits(palette.size()));
        int total = sizeX * sizeY * sizeZ;
        int blocksPerLong = 64 / bits;
        long mask = (1L << bits) - 1L;
        int longCount = (total + blocksPerLong - 1) / blocksPerLong;
        long[] blockStates = new long[longCount];

        int saveLongIdx = 0;
        int saveBlockInLong = 0;
        int sx = 0, sy = 0, sz = 0;
        BlockPos3i.Mutable queryPos = new BlockPos3i.Mutable();
        Map<String, Integer> idToPaletteIndex = new HashMap<>(paletteIndex.size());

        for (int i = 0; i < total; i++) {
            String blockId = blocks.get(queryPos.set(sx, sy, sz));
            int pIdx = 0;
            if (blockId != null) {
                Integer idx = idToPaletteIndex.get(blockId);
                if (idx == null) {
                    idx = paletteIndex.getOrDefault(normalizeId(blockId), 0);
                    idToPaletteIndex.put(blockId, idx);
                }
                pIdx = idx;
            }

            blockStates[saveLongIdx] |= ((long)(pIdx & mask)) << (saveBlockInLong * bits);

            saveBlockInLong++;
            if (saveBlockInLong == blocksPerLong) {
                saveBlockInLong = 0;
                saveLongIdx++;
            }

            sx++;
            if (sx == sizeX) {
                sx = 0;
                sz++;
                if (sz == sizeZ) {
                    sz = 0;
                    sy++;
                }
            }
        }

        Files.createDirectories(path.getParent() != null
            ? path.getParent() : path.toAbsolutePath().getParent());

        try (DataOutputStream dos = new DataOutputStream(
                new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(path))))) {

            // Root compound ""
            dos.writeByte(TAG_COMPOUND); dos.writeUTF("");

            // Version
            writeInt(dos, "Version", FORMAT_VERSION);
            writeInt(dos, "MinecraftDataVersion", DATA_VERSION);

            // Metadata
            dos.writeByte(TAG_COMPOUND); dos.writeUTF("Metadata");
            dos.writeByte(TAG_STRING); dos.writeUTF("Name"); dos.writeUTF(name);
            writeInt(dos, "RegionCount", 1);
            dos.writeByte(TAG_END);

            // Regions
            dos.writeByte(TAG_COMPOUND); dos.writeUTF("Regions");
            dos.writeByte(TAG_COMPOUND); dos.writeUTF("Main");

            // Position
            dos.writeByte(TAG_COMPOUND); dos.writeUTF("Position");
            writeInt(dos, "x", 0); writeInt(dos, "y", 0); writeInt(dos, "z", 0);
            dos.writeByte(TAG_END);

            // Size
            dos.writeByte(TAG_COMPOUND); dos.writeUTF("Size");
            writeInt(dos, "x", sizeX); writeInt(dos, "y", sizeY); writeInt(dos, "z", sizeZ);
            dos.writeByte(TAG_END);

            // Palette
            dos.writeByte(TAG_LIST); dos.writeUTF("BlockStatePalette");
            dos.writeByte(TAG_COMPOUND); dos.writeInt(palette.size());
            for (String id : palette) {
                dos.writeByte(TAG_STRING); dos.writeUTF("Name"); dos.writeUTF(id);
                dos.writeByte(TAG_END);
            }

            // BlockStates
            dos.writeByte(TAG_LONGARRAY); dos.writeUTF("BlockStates");
            dos.writeInt(blockStates.length);
            for (long l : blockStates) dos.writeLong(l);

            // Entities (empty)
            dos.writeByte(TAG_LIST); dos.writeUTF("Entities");
            dos.writeByte(TAG_COMPOUND); dos.writeInt(0);

            // TileEntities (empty)
            dos.writeByte(TAG_LIST); dos.writeUTF("TileEntities");
            dos.writeByte(TAG_COMPOUND); dos.writeInt(0);

            dos.writeByte(TAG_END); // close Main region
            dos.writeByte(TAG_END); // close Regions
            dos.writeByte(TAG_END); // close root
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static void writeInt(DataOutputStream dos, String name, int value)
            throws IOException {
        dos.writeByte(TAG_INT); dos.writeUTF(name); dos.writeInt(value);
    }

    private static int requiredBits(int paletteSize) {
        if (paletteSize <= 1) return 1;
        return 32 - Integer.numberOfLeadingZeros(paletteSize - 1);
    }

    private static String normalizeId(String id) {
        if (id == null) return "minecraft:air";
        return id.contains(":") ? id : "minecraft:" + id;
    }

    private static boolean isAir(String id) {
        return id == null || id.equals("air") || id.equals("minecraft:air")
            || id.endsWith(":air");
    }

    private static int toInt(Object o) {
        return (o instanceof Number) ? ((Number) o).intValue() : 0;
    }
}

