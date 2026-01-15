package dev.buildpali.core.logic.clipboard.schematic;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * Writes Clipboard data to Sponge Schematic format (.schem) files.
 *
 * <p>Implements the Sponge Schematic Specification v2 for maximum compatibility
 * with WorldEdit, Litematica, and other schematic tools.</p>
 *
 * <h2>Format Structure</h2>
 * <pre>
 * Schematic (Compound)
 * ├── Version: 2 (Int)
 * ├── DataVersion: 3953 (Int, Minecraft data version)
 * ├── Width: short
 * ├── Height: short
 * ├── Length: short
 * ├── Palette (Compound)
 * │   ├── "minecraft:air": 0
 * │   ├── "minecraft:stone": 1
 * │   └── ...
 * ├── PaletteMax: int
 * ├── BlockData: byte[] (varint encoded)
 * ├── Offset: int[3]
 * └── Metadata (Compound, optional)
 * </pre>
 *
 * @deprecated 이 클래스는 3dio 모듈로 이동되었습니다.
 *             {@link dev.buildpali.io.logic.schematic.SchematicFormat#save}를 사용하세요.
 * @author BuildPali
 */
public class SchematicWriter {

    public static final String META_BP_BLOCK_ENTITIES = "BP_BLOCK_ENTITIES";

    private final int dataVersion;
    private String author;
    private String name;
    private long date;

    /**
     * Creates a new SchematicWriter with default settings.
     */
    public SchematicWriter() {
        this(SchematicFormat.DATA_VERSION_1_21);
    }

    /**
     * Creates a new SchematicWriter with specified Minecraft data version.
     *
     * @param dataVersion the Minecraft data version
     */
    public SchematicWriter(int dataVersion) {
        this.dataVersion = dataVersion;
        this.date = System.currentTimeMillis();
    }

    /**
     * Sets the author metadata.
     */
    public SchematicWriter setAuthor(String author) {
        this.author = author;
        return this;
    }

    /**
     * Sets the schematic name metadata.
     */
    public SchematicWriter setName(String name) {
        this.name = name;
        return this;
    }

    /**
     * Sets the creation date metadata.
     */
    public SchematicWriter setDate(long timestamp) {
        this.date = timestamp;
        return this;
    }

    /**
     * Saves clipboard data to a file.
     *
     * @param clipboard the clipboard data to save
     * @param file the output file
     * @throws IOException if writing fails
     */
    public void save(ClipboardData clipboard, File file) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        try (FileOutputStream fos = new FileOutputStream(file);
             GZIPOutputStream gzos = new GZIPOutputStream(fos)) {
            write(clipboard, gzos);
        }
    }

    /**
     * Writes clipboard data to an output stream (without GZIP).
     *
     * @param clipboard the clipboard data
     * @param out the output stream
     * @throws IOException if writing fails
     */
    public void write(ClipboardData clipboard, OutputStream out) throws IOException {
        NbtWriter nbt = new NbtWriter(out);

        // Root compound
        nbt.writeCompoundStart("");

        // Version
        nbt.writeInt(SchematicFormat.TAG_VERSION, SchematicFormat.CURRENT_VERSION);
        nbt.writeInt(SchematicFormat.TAG_DATA_VERSION, dataVersion);

        // Dimensions
        nbt.writeShort(SchematicFormat.TAG_WIDTH, (short) clipboard.getWidth());
        nbt.writeShort(SchematicFormat.TAG_HEIGHT, (short) clipboard.getHeight());
        nbt.writeShort(SchematicFormat.TAG_LENGTH, (short) clipboard.getLength());

        // Offset
        int[] offset = clipboard.getOffset();
        nbt.writeIntArray(SchematicFormat.TAG_OFFSET, offset);

        // Build palette
        Map<String, Integer> palette = new HashMap<>();
        int paletteMax = buildPalette(clipboard, palette);

        // Write palette
        nbt.writeInt(SchematicFormat.TAG_PALETTE_MAX, paletteMax);
        nbt.writeCompoundStart(SchematicFormat.TAG_PALETTE);
        for (Map.Entry<String, Integer> entry : palette.entrySet()) {
            nbt.writeInt(entry.getKey(), entry.getValue());
        }
        nbt.writeCompoundEnd();

        // Write block data (varint encoded)
        byte[] blockData = encodeBlockData(clipboard, palette);
        nbt.writeByteArray(SchematicFormat.TAG_BLOCK_DATA, blockData);

        // Write block entities list if provided as raw object (List of compound maps)
        Object beRaw = clipboard.getBlockEntitiesRaw();
        if (beRaw instanceof java.util.List) {
            try {
                @SuppressWarnings("unchecked") java.util.List<?> list = (java.util.List<?>) beRaw;
                nbt.writeList("BlockEntities", list);
            } catch (Exception ex) {
                // ignore - best-effort
            }
        }

        // Metadata (optional) - include block-entity JSON if provided by clipboard
        String beJson = clipboard.getBlockEntitiesJson();
        boolean anyMeta = hasMetadata() || (beJson != null && !beJson.isEmpty());
        if (anyMeta) {
            writeMetadata(nbt, beJson);
        }

        // End root compound
        nbt.writeCompoundEnd();
        nbt.flush();
    }

    /**
     * Builds the palette mapping from block states to integer IDs.
     * Returns the palette size.
     */
    private int buildPalette(ClipboardData clipboard, Map<String, Integer> palette) {
        int nextId = 0;

        // Air is always ID 0
        palette.put("minecraft:air", nextId++);

        int width = clipboard.getWidth();
        int height = clipboard.getHeight();
        int length = clipboard.getLength();

        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    String blockState = clipboard.getBlock(x, y, z);
                    if (blockState == null || blockState.isEmpty()) {
                        blockState = "minecraft:air";
                    }

                    if (!palette.containsKey(blockState)) {
                        palette.put(blockState, nextId++);
                    }
                }
            }
        }

        return nextId;
    }

    /**
     * Encodes block data as a varint byte array.
     * Uses the palette to convert block states to integer IDs.
     */
    private byte[] encodeBlockData(ClipboardData clipboard, Map<String, Integer> palette)
            throws IOException {

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        int width = clipboard.getWidth();
        int height = clipboard.getHeight();
        int length = clipboard.getLength();

        // Iterate in Y, Z, X order (Sponge spec)
        for (int y = 0; y < height; y++) {
            for (int z = 0; z < length; z++) {
                for (int x = 0; x < width; x++) {
                    String blockState = clipboard.getBlock(x, y, z);
                    if (blockState == null || blockState.isEmpty()) {
                        blockState = "minecraft:air";
                    }

                    int id = palette.getOrDefault(blockState, 0);
                    writeVarInt(baos, id);
                }
            }
        }

        return baos.toByteArray();
    }

    /**
     * Writes a variable-length integer (varint).
     * Same encoding as Minecraft protocol.
     */
    private static void writeVarInt(OutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    /**
     * Checks if there is metadata to write.
     */
    private boolean hasMetadata() {
        return author != null || name != null || date > 0;
    }

    /**
     * Writes metadata compound.
     */
    private void writeMetadata(NbtWriter nbt, String blockEntitiesJson) throws IOException {
        nbt.writeCompoundStart(SchematicFormat.TAG_METADATA);

        if (name != null && !name.isEmpty()) {
            nbt.writeString(SchematicFormat.TAG_META_NAME, name);
        }
        if (author != null && !author.isEmpty()) {
            nbt.writeString(SchematicFormat.TAG_META_AUTHOR, author);
        }
        if (date > 0) {
            nbt.writeLong(SchematicFormat.TAG_META_DATE, date);
        }

        if (blockEntitiesJson != null && !blockEntitiesJson.isEmpty()) {
            nbt.writeString(META_BP_BLOCK_ENTITIES, blockEntitiesJson);
        }

        nbt.writeCompoundEnd();
    }

    // ========================================================================
    // Clipboard Data Interface
    // ========================================================================

    /**
     * Interface for clipboard data that can be saved.
     */
    public interface ClipboardData {
        /** Gets the width (X-axis size) */
        int getWidth();

        /** Gets the height (Y-axis size) */
        int getHeight();

        /** Gets the length (Z-axis size) */
        int getLength();

        /** Gets the offset from origin [x, y, z] */
        int[] getOffset();

        /**
         * Gets the block state at the given position.
         * Returns the full block state string (e.g., "minecraft:oak_stairs[facing=north,half=bottom]")
         */
        String getBlock(int x, int y, int z);


        /**
         * Optional: returns a JSON string containing block-entity (tile entity) NBT data
         * keyed by positions. Implementations may return null if not available.
         */
        default String getBlockEntitiesJson() { return null; }
        /**
         * Optional: returns a raw object representing block-entities (List<Map<String,Object>>),
         * as parsed by SchematicReader. Implementations may return null if not available.
         */
        default Object getBlockEntitiesRaw() { return null; }
    }

    // ========================================================================
    // Simple NBT Writer (minimal implementation)
    // ========================================================================

    /**
     * Simple NBT writer for schematic output.
     */
    private static class NbtWriter {
        private static final byte TAG_END = 0;
        private static final byte TAG_BYTE = 1;
        private static final byte TAG_SHORT = 2;
        private static final byte TAG_INT = 3;
        private static final byte TAG_LONG = 4;
        private static final byte TAG_FLOAT = 5;
        private static final byte TAG_DOUBLE = 6;
        private static final byte TAG_BYTE_ARRAY = 7;
        private static final byte TAG_STRING = 8;
        private static final byte TAG_LIST = 9;
        private static final byte TAG_COMPOUND = 10;
        private static final byte TAG_INT_ARRAY = 11;
        private static final byte TAG_LONG_ARRAY = 12;

        private final DataOutputStream dos;

        NbtWriter(OutputStream out) {
            this.dos = new DataOutputStream(out);
        }

        void writeCompoundStart(String name) throws IOException {
            dos.writeByte(TAG_COMPOUND);
            writeUtf(name);
        }

        void writeCompoundEnd() throws IOException {
            dos.writeByte(TAG_END);
        }

        void writeShort(String name, short value) throws IOException {
            dos.writeByte(TAG_SHORT);
            writeUtf(name);
            dos.writeShort(value);
        }

        void writeInt(String name, int value) throws IOException {
            dos.writeByte(TAG_INT);
            writeUtf(name);
            dos.writeInt(value);
        }

        void writeLong(String name, long value) throws IOException {
            dos.writeByte(TAG_LONG);
            writeUtf(name);
            dos.writeLong(value);
        }

        void writeString(String name, String value) throws IOException {
            dos.writeByte(TAG_STRING);
            writeUtf(name);
            writeUtf(value);
        }

        void writeByteArray(String name, byte[] value) throws IOException {
            dos.writeByte(TAG_BYTE_ARRAY);
            writeUtf(name);
            dos.writeInt(value.length);
            dos.write(value);
        }

        void writeIntArray(String name, int[] value) throws IOException {
            dos.writeByte(TAG_INT_ARRAY);
            writeUtf(name);
            dos.writeInt(value.length);
            for (int v : value) {
                dos.writeInt(v);
            }
        }

        private void writeUtf(String value) throws IOException {
            byte[] bytes = value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            dos.writeShort(bytes.length);
            dos.write(bytes);
        }

        void flush() throws IOException {
            dos.flush();
        }

        // Write a list tag given a Java List of objects. Elements can be Map (compound), String, Number, byte[], int[], long[] or nested lists.
        void writeList(String name, java.util.List<?> list) throws IOException {
            dos.writeByte(TAG_LIST);
            writeUtf(name);

            if (list == null || list.isEmpty()) {
                dos.writeByte(TAG_END);
                dos.writeInt(0);
                return;
            }

            // Determine element type from first non-null element
            byte elemType = TAG_END;
            for (Object e : list) { if (e != null) { elemType = tagForObject(e); break; } }
            if (elemType == TAG_END) { dos.writeByte(TAG_END); dos.writeInt(0); return; }

            dos.writeByte(elemType);
            dos.writeInt(list.size());

            for (Object e : list) {
                writeValueByTag(e, elemType);
            }
        }

        private byte tagForObject(Object o) {
            if (o == null) return TAG_END;
            if (o instanceof String) return TAG_STRING;
            if (o instanceof Integer) return TAG_INT;
            if (o instanceof Long) return TAG_LONG;
            if (o instanceof Short) return TAG_SHORT;
            if (o instanceof Byte) return TAG_BYTE;
            if (o instanceof Float) return TAG_FLOAT;
            if (o instanceof Double) return TAG_DOUBLE;
            if (o instanceof byte[]) return TAG_BYTE_ARRAY;
            if (o instanceof int[]) return TAG_INT_ARRAY;
            if (o instanceof long[]) return TAG_LONG_ARRAY;
            if (o instanceof java.util.List) return TAG_LIST;
            if (o instanceof Map) return TAG_COMPOUND;
            // fallback to string
            return TAG_STRING;
        }

        private void writeValueByTag(Object obj, byte tag) throws IOException {
            switch (tag) {
                case TAG_STRING:
                    writeUtf(obj == null ? "" : obj.toString());
                    break;
                case TAG_INT:
                    dos.writeInt(((Number)obj).intValue());
                    break;
                case TAG_LONG:
                    dos.writeLong(((Number)obj).longValue());
                    break;
                case TAG_SHORT:
                    dos.writeShort(((Number)obj).shortValue());
                    break;
                case TAG_BYTE:
                    dos.writeByte(((Number)obj).byteValue());
                    break;
                case TAG_FLOAT:
                    dos.writeFloat(((Number)obj).floatValue());
                    break;
                case TAG_DOUBLE:
                    dos.writeDouble(((Number)obj).doubleValue());
                    break;
                case TAG_BYTE_ARRAY: {
                    byte[] a = (byte[])obj; dos.writeInt(a.length); dos.write(a); break; }
                case TAG_INT_ARRAY: {
                    int[] a = (int[])obj; dos.writeInt(a.length); for (int v: a) dos.writeInt(v); break; }
                case TAG_LONG_ARRAY: {
                    long[] a = (long[])obj; dos.writeInt(a.length); for (long v: a) dos.writeLong(v); break; }
                case TAG_LIST: {
                    // nested list: write element type and length then values
                    java.util.List<?> list = (java.util.List<?>)obj;
                    if (list.isEmpty()) { dos.writeByte(TAG_END); dos.writeInt(0); break; }
                    byte elemType = tagForObject(list.get(0));
                    dos.writeByte(elemType);
                    dos.writeInt(list.size());
                    for (Object e: list) writeValueByTag(e, elemType);
                    break;
                }
                case TAG_COMPOUND: {
                    // write compound's entries: for each key, write type+name+value, then TAG_END
                    @SuppressWarnings("unchecked") Map<String, Object> map = (Map<String,Object>)obj;
                    for (Map.Entry<String,Object> en: map.entrySet()) {
                        Object v = en.getValue();
                        byte t = tagForObject(v);
                        dos.writeByte(t);
                        writeUtf(en.getKey());
                        writeValueByTag(v, t);
                    }
                    dos.writeByte(TAG_END);
                    break;
                }
                default:
                    // fallback to string
                    writeUtf(obj == null ? "" : obj.toString());
                    break;
            }
        }
    }
}
