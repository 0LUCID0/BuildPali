package dev.buildpali.io.logic.schematic;

import dev.buildpali.api.io.SafeFiles;
import dev.buildpali.api.nbt.NbtCompat;
import dev.buildpali.api.world.BlockPos3i;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.lang.reflect.Type;

/**
 * MCEdit Legacy Schematic Format (.schematic) — read and write support.
 *
 * <p>This is the older WorldEdit/MCEdit format, used by Minecraft versions
 * up to 1.12.2.  Files are GZIP-compressed NBT compounds:</p>
 *
 * <pre>
 * Compound "Schematic" {
 *   Width:  SHORT
 *   Height: SHORT
 *   Length: SHORT
 *   Materials: STRING ("Alpha")
 *   Blocks:    BYTE_ARRAY  (YZX order, lower 8 bits of legacy block ID)
 *   AddBlocks: BYTE_ARRAY  (optional, upper 4 bits packed)
 *   Data:      BYTE_ARRAY  (legacy meta / damage)
 *   TileEntities: LIST
 * }
 * </pre>
 *
 * <p><strong>ID mapping</strong>: Legacy numeric block IDs are mapped to modern
 * string IDs using a built-in table (covers the most common ~200 blocks from
 * MC 1.12 that are still present in 1.21).  Unknown IDs are silently replaced
 * with {@code minecraft:stone} on load and skipped on save (save always
 * produces a Sponge v2 {@code .schem} unless the target is explicitly
 * {@code .schematic}).</p>
 *
 * @author BuildPali
 * @since 0.5.0
 */
public class LegacySchematicFormat {

    public static final String FILE_EXTENSION = ".schematic";

    // NBT tag type IDs
    private static final byte TAG_END      = 0;
    private static final byte TAG_BYTE     = 1;
    private static final byte TAG_SHORT    = 2;
    private static final byte TAG_INT      = 3;
    private static final byte TAG_STRING   = 8;
    private static final byte TAG_LIST     = 9;
    private static final byte TAG_COMPOUND = 10;
    private static final byte TAG_BYTEARRAY = 7;

    private LegacySchematicFormat() {}

    public static boolean hasValidExtension(String filename) {
        return filename != null && filename.toLowerCase(Locale.ROOT).endsWith(FILE_EXTENSION);
    }

    // =========================================================================
    // Load
    // =========================================================================

    public static class LoadResult {
        public final Map<BlockPos3i, String> blocks;
        public final int width, height, length;

        public LoadResult(Map<BlockPos3i, String> blocks, int w, int h, int l) {
            this.blocks  = Collections.unmodifiableMap(blocks);
            this.width   = w; this.height = h; this.length = l;
        }
    }

    @SuppressWarnings("unchecked")
    public static LoadResult load(Path path) throws IOException {
        try (DataInputStream dis = new DataInputStream(
                new GZIPInputStream(new BufferedInputStream(Files.newInputStream(path))))) {

            byte rootType = dis.readByte();
            if (rootType != TAG_COMPOUND) throw new IOException("Expected root TAG_Compound");
            dis.readUTF(); // root name ("Schematic")

            Map<String, Object> root = NbtCompat.readNbtCompound(dis);

            int width  = toShort(root.get("Width"));
            int height = toShort(root.get("Height"));
            int length = toShort(root.get("Length"));

            byte[] blocksArr = (byte[]) root.get("Blocks");
            byte[] addArr    = (byte[]) root.get("AddBlocks"); // optional
            byte[] dataArr   = (byte[]) root.get("Data");      // metadata / damage
            if (blocksArr == null) throw new IOException("Missing Blocks array");

            if (width <= 0 || height <= 0 || length <= 0) {
                throw new IOException("Invalid schematic dimensions: " + width + "x" + height + "x" + length);
            }
            long volume = (long) width * height * length;
            if (volume > blocksArr.length) {
                throw new IOException("Schematic Blocks array too short: expected " + volume + ", got " + blocksArr.length);
            }
            if (addArr != null && ((volume + 1L) >> 1) > addArr.length) {
                throw new IOException("Schematic AddBlocks array too short: expected " + ((volume + 1L) >> 1) + ", got " + addArr.length);
            }

            Map<BlockPos3i, String> result = new LinkedHashMap<>();
            int size = (int) volume;

            int x = 0, y = 0, z = 0;
            for (int i = 0; i < size; i++) {
                int legacyId = blocksArr[i] & 0xFF;
                if (addArr != null) {
                    int addByte = addArr[i >> 1] & 0xFF;
                    if ((i & 1) == 0) legacyId |= (addByte & 0x0F) << 8;
                    else              legacyId |= (addByte & 0xF0) << 4;
                }

                int meta = (dataArr != null && i < dataArr.length) ? (dataArr[i] & 0xFF) : 0;

                if (legacyId != 0) {
                    String modernId = legacyToModern(legacyId, meta);
                    if (modernId != null) {
                        result.put(new BlockPos3i(x, y, z), modernId);
                    }
                }

                // YZX order: increment x, then z, then y
                if (++x == width) {
                    x = 0;
                    if (++z == length) {
                        z = 0;
                        y++;
                    }
                }
            }

            return new LoadResult(result, width, height, length);
        }
    }

    // =========================================================================
    // Save — writes as legacy .schematic (best-effort: only handles simple IDs)
    // =========================================================================

    public static void save(Map<BlockPos3i, String> blocks, Path path) throws IOException {
        // Compute bounding box
        int maxX = 0, maxY = 0, maxZ = 0;
        for (BlockPos3i p : blocks.keySet()) {
            if (p.getX() > maxX) maxX = p.getX();
            if (p.getY() > maxY) maxY = p.getY();
            if (p.getZ() > maxZ) maxZ = p.getZ();
        }
        short width  = (short)(maxX + 1);
        short height = (short)(maxY + 1);
        short length = (short)(maxZ + 1);
        int w = width & 0xFFFF;
        int h = height & 0xFFFF;
        int l = length & 0xFFFF;
        int wl = w * l;
        int size = wl * h;

        byte[] blockData = new byte[size];
        byte[] metaData  = new byte[size];

        for (Map.Entry<BlockPos3i, String> e : blocks.entrySet()) {
            BlockPos3i p = e.getKey();
            int idx = p.getY() * wl + p.getZ() * w + p.getX();
            int[] leg = modernToLegacy(e.getValue());
            if (leg[0] > 0 && leg[0] <= 255 && idx < size) {
                blockData[idx] = (byte) leg[0];
                metaData[idx]  = (byte) (leg[1] & 0x0F);
            }
        }

        SafeFiles.write(path, out -> {
            try (DataOutputStream dos = new DataOutputStream(new GZIPOutputStream(out))) {

                dos.writeByte(TAG_COMPOUND); dos.writeUTF("Schematic");

                // Width, Height, Length
                writeShort(dos, "Width",  width);
                writeShort(dos, "Height", height);
                writeShort(dos, "Length", length);

                // Materials
                dos.writeByte(TAG_STRING); dos.writeUTF("Materials"); dos.writeUTF("Alpha");

                // Blocks
                dos.writeByte(TAG_BYTEARRAY); dos.writeUTF("Blocks");
                dos.writeInt(blockData.length); dos.write(blockData);

                // Data (metadata)
                dos.writeByte(TAG_BYTEARRAY); dos.writeUTF("Data");
                dos.writeInt(metaData.length); dos.write(metaData);

                // TileEntities (empty list)
                dos.writeByte(TAG_LIST); dos.writeUTF("TileEntities");
                dos.writeByte(TAG_COMPOUND); dos.writeInt(0);

                dos.writeByte(TAG_END); // close root compound
            }
        });
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static void writeShort(DataOutputStream dos, String name, short value)
            throws IOException {
        dos.writeByte(TAG_SHORT); dos.writeUTF(name); dos.writeShort(value);
    }

    private static int toShort(Object o) {
        if (o instanceof Number) {
            int v = ((Number) o).intValue();
            return v < 0 ? v + 65536 : v; // unsigned short
        }
        return 0;
    }

    // =========================================================================
    // Legacy ID tables (MC 1.12 → modern string IDs)
    // Only the most common blocks are listed; unknown IDs map to stone.
    // =========================================================================

    private static final Map<String, String> TABLE = new HashMap<>(2048);
    private static final Map<String, Integer> MODERN_TO_LEGACY_ID = new HashMap<>(2048);
    private static final Map<String, Integer> MODERN_TO_LEGACY_META = new HashMap<>(2048);
    private static final String[] LEGACY_TO_MODERN = new String[4096];
    private static final Map<String, Integer> MODERN_TO_LEGACY = new HashMap<>(256);
    static {
        LEGACY_TO_MODERN[0]  = null;                           // air
        LEGACY_TO_MODERN[1]  = "minecraft:stone";
        LEGACY_TO_MODERN[2]  = "minecraft:grass_block";
        LEGACY_TO_MODERN[3]  = "minecraft:dirt";
        LEGACY_TO_MODERN[4]  = "minecraft:cobblestone";
        LEGACY_TO_MODERN[5]  = "minecraft:oak_planks";
        LEGACY_TO_MODERN[7]  = "minecraft:bedrock";
        LEGACY_TO_MODERN[8]  = "minecraft:water";
        LEGACY_TO_MODERN[9]  = "minecraft:water";
        LEGACY_TO_MODERN[10] = "minecraft:lava";
        LEGACY_TO_MODERN[11] = "minecraft:lava";
        LEGACY_TO_MODERN[12] = "minecraft:sand";
        LEGACY_TO_MODERN[13] = "minecraft:gravel";
        LEGACY_TO_MODERN[14] = "minecraft:gold_ore";
        LEGACY_TO_MODERN[15] = "minecraft:iron_ore";
        LEGACY_TO_MODERN[16] = "minecraft:coal_ore";
        LEGACY_TO_MODERN[17] = "minecraft:oak_log";
        LEGACY_TO_MODERN[18] = "minecraft:oak_leaves";
        LEGACY_TO_MODERN[20] = "minecraft:glass";
        LEGACY_TO_MODERN[21] = "minecraft:lapis_ore";
        LEGACY_TO_MODERN[22] = "minecraft:lapis_block";
        LEGACY_TO_MODERN[24] = "minecraft:sandstone";
        LEGACY_TO_MODERN[25] = "minecraft:note_block";
        LEGACY_TO_MODERN[27] = "minecraft:powered_rail";
        LEGACY_TO_MODERN[28] = "minecraft:detector_rail";
        LEGACY_TO_MODERN[31] = "minecraft:short_grass";
        LEGACY_TO_MODERN[32] = "minecraft:dead_bush";
        LEGACY_TO_MODERN[35] = "minecraft:white_wool";
        LEGACY_TO_MODERN[37] = "minecraft:dandelion";
        LEGACY_TO_MODERN[38] = "minecraft:poppy";
        LEGACY_TO_MODERN[39] = "minecraft:brown_mushroom";
        LEGACY_TO_MODERN[40] = "minecraft:red_mushroom";
        LEGACY_TO_MODERN[41] = "minecraft:gold_block";
        LEGACY_TO_MODERN[42] = "minecraft:iron_block";
        LEGACY_TO_MODERN[43] = "minecraft:stone_slab";
        LEGACY_TO_MODERN[44] = "minecraft:stone_slab";
        LEGACY_TO_MODERN[45] = "minecraft:bricks";
        LEGACY_TO_MODERN[46] = "minecraft:tnt";
        LEGACY_TO_MODERN[47] = "minecraft:bookshelf";
        LEGACY_TO_MODERN[48] = "minecraft:mossy_cobblestone";
        LEGACY_TO_MODERN[49] = "minecraft:obsidian";
        LEGACY_TO_MODERN[50] = "minecraft:torch";
        LEGACY_TO_MODERN[51] = "minecraft:fire";
        LEGACY_TO_MODERN[53] = "minecraft:oak_stairs";
        LEGACY_TO_MODERN[54] = "minecraft:chest";
        LEGACY_TO_MODERN[56] = "minecraft:diamond_ore";
        LEGACY_TO_MODERN[57] = "minecraft:diamond_block";
        LEGACY_TO_MODERN[58] = "minecraft:crafting_table";
        LEGACY_TO_MODERN[60] = "minecraft:farmland";
        LEGACY_TO_MODERN[61] = "minecraft:furnace";
        LEGACY_TO_MODERN[67] = "minecraft:cobblestone_stairs";
        LEGACY_TO_MODERN[73] = "minecraft:redstone_ore";
        LEGACY_TO_MODERN[78] = "minecraft:snow";
        LEGACY_TO_MODERN[79] = "minecraft:ice";
        LEGACY_TO_MODERN[80] = "minecraft:snow_block";
        LEGACY_TO_MODERN[81] = "minecraft:cactus";
        LEGACY_TO_MODERN[82] = "minecraft:clay";
        LEGACY_TO_MODERN[86] = "minecraft:carved_pumpkin";
        LEGACY_TO_MODERN[87] = "minecraft:netherrack";
        LEGACY_TO_MODERN[88] = "minecraft:soul_sand";
        LEGACY_TO_MODERN[89] = "minecraft:glowstone";
        LEGACY_TO_MODERN[91] = "minecraft:jack_o_lantern";
        LEGACY_TO_MODERN[95] = "minecraft:white_stained_glass";
        LEGACY_TO_MODERN[97] = "minecraft:stone"; // infested
        LEGACY_TO_MODERN[98] = "minecraft:stone_bricks";
        LEGACY_TO_MODERN[99] = "minecraft:brown_mushroom_block";
        LEGACY_TO_MODERN[100] = "minecraft:red_mushroom_block";
        LEGACY_TO_MODERN[101] = "minecraft:iron_bars";
        LEGACY_TO_MODERN[102] = "minecraft:glass_pane";
        LEGACY_TO_MODERN[103] = "minecraft:melon";
        LEGACY_TO_MODERN[112] = "minecraft:nether_bricks";
        LEGACY_TO_MODERN[121] = "minecraft:end_stone";
        LEGACY_TO_MODERN[129] = "minecraft:emerald_ore";
        LEGACY_TO_MODERN[133] = "minecraft:emerald_block";
        LEGACY_TO_MODERN[152] = "minecraft:redstone_block";
        LEGACY_TO_MODERN[153] = "minecraft:nether_quartz_ore";
        LEGACY_TO_MODERN[155] = "minecraft:quartz_block";
        LEGACY_TO_MODERN[159] = "minecraft:white_terracotta";
        LEGACY_TO_MODERN[160] = "minecraft:white_stained_glass_pane";
        LEGACY_TO_MODERN[161] = "minecraft:acacia_leaves";
        LEGACY_TO_MODERN[162] = "minecraft:acacia_log";
        LEGACY_TO_MODERN[163] = "minecraft:acacia_stairs";
        LEGACY_TO_MODERN[164] = "minecraft:dark_oak_stairs";
        LEGACY_TO_MODERN[168] = "minecraft:prismarine";
        LEGACY_TO_MODERN[170] = "minecraft:hay_block";
        LEGACY_TO_MODERN[172] = "minecraft:terracotta";
        LEGACY_TO_MODERN[173] = "minecraft:coal_block";
        LEGACY_TO_MODERN[174] = "minecraft:packed_ice";
        LEGACY_TO_MODERN[179] = "minecraft:red_sandstone";
        LEGACY_TO_MODERN[201] = "minecraft:purpur_block";
        LEGACY_TO_MODERN[206] = "minecraft:end_stone_bricks";
        LEGACY_TO_MODERN[208] = "minecraft:grass_path";
        LEGACY_TO_MODERN[213] = "minecraft:magma_block";
        LEGACY_TO_MODERN[214] = "minecraft:nether_wart_block";
        LEGACY_TO_MODERN[215] = "minecraft:red_nether_bricks";
        LEGACY_TO_MODERN[216] = "minecraft:bone_block";
        LEGACY_TO_MODERN[220] = "minecraft:white_shulker_box";
        LEGACY_TO_MODERN[235] = "minecraft:white_glazed_terracotta";
        LEGACY_TO_MODERN[251] = "minecraft:white_concrete";
        LEGACY_TO_MODERN[252] = "minecraft:white_concrete_powder";

        for (int i = 1; i < LEGACY_TO_MODERN.length; i++) {
            String m = LEGACY_TO_MODERN[i];
            if (m != null && !MODERN_TO_LEGACY.containsKey(m)) {
                MODERN_TO_LEGACY.put(m, i);
                if (m.startsWith("minecraft:")) {
                    MODERN_TO_LEGACY.put(m.substring(10), i);
                }
            }
        }

        // Comprehensive legacy id:meta mapping table from legacy-mappings/legacy_1_12.json
        try {
            InputStream is = LegacySchematicFormat.class.getClassLoader().getResourceAsStream("legacy-mappings/legacy_1_12.json");
            if (is != null) {
                try (Reader r = new InputStreamReader(is, java.nio.charset.StandardCharsets.UTF_8)) {
                    Gson g = new Gson();
                    Type type = new TypeToken<Map<String, String>>() {}.getType();
                    Map<String, String> loaded = g.fromJson(r, type);
                    if (loaded != null) {
                        TABLE.putAll(loaded);
                        for (Map.Entry<String, String> entry : loaded.entrySet()) {
                            String k = entry.getKey();
                            String target = entry.getValue();
                            if (k.contains(":")) {
                                String[] parts = k.split(":");
                                try {
                                    int legId = Integer.parseInt(parts[0]);
                                    int meta = Integer.parseInt(parts[1]);
                                    if (!MODERN_TO_LEGACY_ID.containsKey(target)) {
                                        MODERN_TO_LEGACY_ID.put(target, legId);
                                        MODERN_TO_LEGACY_META.put(target, meta);
                                    }
                                    String bare = target.contains("[") ? target.substring(0, target.indexOf('[')) : target;
                                    if (!MODERN_TO_LEGACY_ID.containsKey(bare)) {
                                        MODERN_TO_LEGACY_ID.put(bare, legId);
                                        MODERN_TO_LEGACY_META.put(bare, meta);
                                    }
                                } catch (NumberFormatException ignored) {}
                            }
                        }
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    public static String legacyToModern(int id, int meta) {
        String key = id + ":" + meta;
        String mapped = TABLE.get(key);
        if (mapped != null) return mapped;
        mapped = TABLE.get(id + ":0");
        if (mapped != null) return mapped;
        mapped = TABLE.get(String.valueOf(id));
        if (mapped != null) return mapped;
        if (id >= 0 && id < LEGACY_TO_MODERN.length && LEGACY_TO_MODERN[id] != null) {
            return LEGACY_TO_MODERN[id];
        }
        return "minecraft:stone";
    }

    public static String legacyToModern(int id) {
        return legacyToModern(id, 0);
    }

    public static int[] modernToLegacy(String id) {
        if (id == null) return new int[]{0, 0};
        String norm = id.contains(":") ? id : "minecraft:" + id;
        Integer leg = MODERN_TO_LEGACY_ID.get(norm);
        Integer meta = MODERN_TO_LEGACY_META.get(norm);
        if (leg != null) {
            return new int[]{leg, meta != null ? meta : 0};
        }
        String bare = norm.contains("[") ? norm.substring(0, norm.indexOf('[')) : norm;
        leg = MODERN_TO_LEGACY_ID.get(bare);
        meta = MODERN_TO_LEGACY_META.get(bare);
        if (leg != null) {
            return new int[]{leg, meta != null ? meta : 0};
        }
        Integer fallbackLeg = MODERN_TO_LEGACY.get(bare);
        if (fallbackLeg != null) {
            return new int[]{fallbackLeg, 0};
        }
        return new int[]{1, 0};
    }
}

