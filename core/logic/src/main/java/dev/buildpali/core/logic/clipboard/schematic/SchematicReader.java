package dev.buildpali.core.logic.clipboard.schematic;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * Reads Sponge Schematic format (.schem) files into clipboard data.
 *
 * <p>Supports Sponge Schematic Specification v1, v2, and v3.</p>
 *
 * @deprecated 이 클래스는 3dio 모듈로 이동되었습니다.
 *             를 사용하세요.
 * @author BuildPali
 */
public class SchematicReader {

    /**
     * Result of reading a schematic file.
     */
    public static final class SchematicData implements SchematicWriter.ClipboardData {
        private final int version;
        private final int dataVersion;
        private final int width;
        private final int height;
        private final int length;
        private final int[] offset;
        private final Map<Integer, String> palette;
        private final int[] blockData;
        private final Map<String, String> metadata;
        private final Object blockEntities;

        SchematicData(int version, int dataVersion, int width, int height, int length,
                      int[] offset, Map<Integer, String> palette, int[] blockData,
                      Map<String, String> metadata, Object blockEntities) {
            this.version = version;
            this.dataVersion = dataVersion;
            this.width = width;
            this.height = height;
            this.length = length;
            this.offset = offset != null ? offset : new int[3];
            this.palette = palette;
            this.blockData = blockData;
            this.metadata = metadata != null ? metadata : new HashMap<>();
            this.blockEntities = blockEntities;
        }

        public int getVersion() { return version; }
        public int getDataVersion() { return dataVersion; }

        @Override
        public int getWidth() { return width; }

        @Override
        public int getHeight() { return height; }

        @Override
        public int getLength() { return length; }

        @Override
        public int[] getOffset() { return offset.clone(); }

        @Override
        public String getBlock(int x, int y, int z) {
            int index = SchematicFormat.getBlockIndex(x, y, z, width, length);
            if (index < 0 || index >= blockData.length) {
                return "minecraft:air";
            }
            int paletteId = blockData[index];
            return palette.getOrDefault(paletteId, "minecraft:air");
        }

        /**
         * Gets the palette ID at a position (for advanced use).
         */
        public int getPaletteId(int x, int y, int z) {
            int index = SchematicFormat.getBlockIndex(x, y, z, width, length);
            if (index < 0 || index >= blockData.length) {
                return 0;
            }
            return blockData[index];
        }

        public Map<Integer, String> getPalette() {
            return new HashMap<>(palette);
        }

        public int getPaletteSize() {
            return palette.size();
        }

        public String getMetadata(String key) {
            return metadata.get(key);
        }

        public String getAuthor() {
            return metadata.get(SchematicFormat.TAG_META_AUTHOR);
        }

        public String getName() {
            return metadata.get(SchematicFormat.TAG_META_NAME);
        }

        public long getTotalBlocks() {
            return (long) width * height * length;
        }

        /** Returns parsed BlockEntities structure (List of compound maps) or null. */
        public Object getBlockEntities() { return blockEntities; }

        @Override
        public String toString() {
            return String.format("SchematicData[v%d, %dx%dx%d, palette=%d, blocks=%d]",
                version, width, height, length, palette.size(), blockData.length);
        }
    }

    // ========================================================================
    // Reading Methods
    // ========================================================================

    /**
     * Loads a schematic from a file.
     *
     * @param file the schematic file
     * @return the loaded schematic data
     * @throws IOException if reading fails
     */
    public SchematicData load(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file);
             GZIPInputStream gzis = new GZIPInputStream(fis)) {
            return read(gzis);
        }
    }

    /**
     * Reads schematic data from an input stream.
     *
     * @param in the input stream (uncompressed NBT)
     * @return the loaded schematic data
     * @throws IOException if reading fails
     */
    public SchematicData read(InputStream in) throws IOException {
        NbtReader nbt = new NbtReader(new DataInputStream(in));
        return parseSchematic(nbt);
    }

    /**
     * Parses the schematic NBT structure.
     */
    private SchematicData parseSchematic(NbtReader nbt) throws IOException {
        // Read root compound tag
        byte tagType = nbt.readByte();
        if (tagType != NbtReader.TAG_COMPOUND) {
            throw new IOException("Invalid schematic: root must be compound tag");
        }
        nbt.readUtf(); // Root name (usually empty or "Schematic")

        // Initialize fields
        int version = 0;
        int dataVersion = 0;
        int width = 0, height = 0, length = 0;
        int[] offset = new int[3];
        Map<String, Integer> paletteRaw = new HashMap<>();
        byte[] blockDataRaw = null;
        Map<String, String> metadata = new HashMap<>();
        Object blockEntities = null;

        // Parse compound contents
        while (true) {
            byte type = nbt.readByte();
            if (type == NbtReader.TAG_END) break;

            String name = nbt.readUtf();

            switch (name) {
                case SchematicFormat.TAG_VERSION:
                    version = nbt.readInt();
                    break;
                case SchematicFormat.TAG_DATA_VERSION:
                    dataVersion = nbt.readInt();
                    break;
                case SchematicFormat.TAG_WIDTH:
                    width = nbt.readShort() & 0xFFFF;
                    break;
                case SchematicFormat.TAG_HEIGHT:
                    height = nbt.readShort() & 0xFFFF;
                    break;
                case SchematicFormat.TAG_LENGTH:
                    length = nbt.readShort() & 0xFFFF;
                    break;
                case SchematicFormat.TAG_OFFSET:
                    offset = nbt.readIntArray();
                    break;
                case SchematicFormat.TAG_PALETTE:
                    paletteRaw = readPalette(nbt);
                    break;
                case SchematicFormat.TAG_PALETTE_MAX:
                    nbt.readInt(); // Skip, we calculate from palette
                    break;
                case SchematicFormat.TAG_BLOCK_DATA:
                    blockDataRaw = nbt.readByteArray();
                    break;
                case SchematicFormat.TAG_METADATA:
                    metadata = readMetadata(nbt);
                    break;
                case "BlockEntities":
                    // Read a list of compound block entity data if present and store as JSON in metadata
                    if (type == NbtReader.TAG_LIST) {
                        Object list = nbt.readList();
                        // convert list to JSON string (simple serializer)
                        String json = NbtJsonSerializer.toJson(list);
                        metadata.put(SchematicWriter.META_BP_BLOCK_ENTITIES, json);
                        blockEntities = list; // also store raw list object
                    } else {
                        nbt.skipTag(type);
                    }
                    break;
                default:
                    // Skip unknown tags
                    nbt.skipTag(type);
                    break;
            }
        }

        // Validate
        if (width <= 0 || height <= 0 || length <= 0) {
            throw new IOException("Invalid schematic dimensions: " + width + "x" + height + "x" + length);
        }
        if (blockDataRaw == null) {
            throw new IOException("Missing BlockData in schematic");
        }

        // Invert palette (String->Int to Int->String)
        Map<Integer, String> palette = new HashMap<>();
        for (Map.Entry<String, Integer> entry : paletteRaw.entrySet()) {
            palette.put(entry.getValue(), entry.getKey());
        }

        // Decode varint block data
        int[] blockData = decodeBlockData(blockDataRaw, width * height * length);

        return new SchematicData(version, dataVersion, width, height, length,
            offset, palette, blockData, metadata, blockEntities);
    }

    /**
     * Reads the palette compound.
     */
    private Map<String, Integer> readPalette(NbtReader nbt) throws IOException {
        Map<String, Integer> palette = new HashMap<>();

        while (true) {
            byte type = nbt.readByte();
            if (type == NbtReader.TAG_END) break;

            String blockState = nbt.readUtf();
            int id = nbt.readInt();
            palette.put(blockState, id);
        }

        return palette;
    }

    /**
     * Reads metadata compound.
     */
    private Map<String, String> readMetadata(NbtReader nbt) throws IOException {
        Map<String, String> meta = new HashMap<>();

        while (true) {
            byte type = nbt.readByte();
            if (type == NbtReader.TAG_END) break;

            String name = nbt.readUtf();

            switch (type) {
                case NbtReader.TAG_STRING:
                    meta.put(name, nbt.readUtf());
                    break;
                case NbtReader.TAG_LONG:
                    meta.put(name, String.valueOf(nbt.readLong()));
                    break;
                case NbtReader.TAG_INT:
                    meta.put(name, String.valueOf(nbt.readInt()));
                    break;
                default:
                    nbt.skipTagValue(type);
                    break;
            }
        }

        return meta;
    }

    /**
     * Decodes varint-encoded block data.
     */
    private int[] decodeBlockData(byte[] encoded, int expectedSize) throws IOException {
        int[] result = new int[expectedSize];
        ByteArrayInputStream bais = new ByteArrayInputStream(encoded);

        for (int i = 0; i < expectedSize; i++) {
            result[i] = readVarInt(bais);
        }

        return result;
    }

    /**
     * Reads a variable-length integer.
     */
    private static int readVarInt(InputStream in) throws IOException {
        int value = 0;
        int position = 0;
        int b;

        while (true) {
            b = in.read();
            if (b < 0) {
                throw new IOException("Unexpected end of varint data");
            }

            value |= (b & 0x7F) << position;

            if ((b & 0x80) == 0) {
                break;
            }

            position += 7;
            if (position >= 32) {
                throw new IOException("VarInt too large");
            }
        }

        return value;
    }

    // ========================================================================
    // Simple NBT Reader
    // ========================================================================

    /**
     * Simple NBT reader for schematic parsing.
     */
    private static class NbtReader {
        static final byte TAG_END = 0;
        static final byte TAG_BYTE = 1;
        static final byte TAG_SHORT = 2;
        static final byte TAG_INT = 3;
        static final byte TAG_LONG = 4;
        static final byte TAG_FLOAT = 5;
        static final byte TAG_DOUBLE = 6;
        static final byte TAG_BYTE_ARRAY = 7;
        static final byte TAG_STRING = 8;
        static final byte TAG_LIST = 9;
        static final byte TAG_COMPOUND = 10;
        static final byte TAG_INT_ARRAY = 11;
        static final byte TAG_LONG_ARRAY = 12;

        private final DataInputStream dis;

        NbtReader(DataInputStream dis) {
            this.dis = dis;
        }

        byte readByte() throws IOException {
            return dis.readByte();
        }

        short readShort() throws IOException {
            return dis.readShort();
        }

        int readInt() throws IOException {
            return dis.readInt();
        }

        long readLong() throws IOException {
            return dis.readLong();
        }

        String readUtf() throws IOException {
            int length = dis.readUnsignedShort();
            byte[] bytes = new byte[length];
            dis.readFully(bytes);
            return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        }

        byte[] readByteArray() throws IOException {
            int length = dis.readInt();
            byte[] data = new byte[length];
            dis.readFully(data);
            return data;
        }

        int[] readIntArray() throws IOException {
            int length = dis.readInt();
            int[] data = new int[length];
            for (int i = 0; i < length; i++) {
                data[i] = dis.readInt();
            }
            return data;
        }

        void skipTag(byte type) throws IOException {
            readUtf(); // Name already read
            skipTagValue(type);
        }

        void skipTagValue(byte type) throws IOException {
            switch (type) {
                case TAG_BYTE: dis.skipBytes(1); break;
                case TAG_SHORT: dis.skipBytes(2); break;
                case TAG_INT: dis.skipBytes(4); break;
                case TAG_LONG: dis.skipBytes(8); break;
                case TAG_FLOAT: dis.skipBytes(4); break;
                case TAG_DOUBLE: dis.skipBytes(8); break;
                case TAG_BYTE_ARRAY:
                    int baLen = dis.readInt();
                    dis.skipBytes(baLen);
                    break;
                case TAG_STRING:
                    int strLen = dis.readUnsignedShort();
                    dis.skipBytes(strLen);
                    break;
                case TAG_LIST:
                    byte listType = dis.readByte();
                    int listLen = dis.readInt();
                    for (int i = 0; i < listLen; i++) {
                        skipTagValue(listType);
                    }
                    break;
                case TAG_COMPOUND:
                    while (true) {
                        byte t = dis.readByte();
                        if (t == TAG_END) break;
                        readUtf(); // name
                        skipTagValue(t);
                    }
                    break;
                case TAG_INT_ARRAY:
                    int iaLen = dis.readInt();
                    dis.skipBytes(iaLen * 4);
                    break;
                case TAG_LONG_ARRAY:
                    int laLen = dis.readInt();
                    dis.skipBytes(laLen * 8);
                    break;
            }
        }

        Object readList() throws IOException {
            byte type = dis.readByte();
            int length = dis.readInt();
            java.util.List<Object> list = new java.util.ArrayList<>(length);

            for (int i = 0; i < length; i++) {
                list.add(readValue(type));
            }

            return list;
        }

        private Object readValue(byte type) throws IOException {
            switch (type) {
                case TAG_BYTE: return dis.readByte();
                case TAG_SHORT: return dis.readShort();
                case TAG_INT: return dis.readInt();
                case TAG_LONG: return dis.readLong();
                case TAG_FLOAT: return dis.readFloat();
                case TAG_DOUBLE: return dis.readDouble();
                case TAG_BYTE_ARRAY:
                    int baLen = dis.readInt();
                    byte[] byteArray = new byte[baLen];
                    dis.readFully(byteArray);
                    return byteArray;
                case TAG_STRING:
                    return readUtf();
                case TAG_LIST:
                    return readList();
                case TAG_COMPOUND:
                    return readCompound();
                case TAG_INT_ARRAY:
                    int iaLen = dis.readInt();
                    int[] intArray = new int[iaLen];
                    for (int i = 0; i < iaLen; i++) {
                        intArray[i] = dis.readInt();
                    }
                    return intArray;
                case TAG_LONG_ARRAY:
                    int laLen = dis.readInt();
                    long[] longArray = new long[laLen];
                    for (int i = 0; i < laLen; i++) {
                        longArray[i] = dis.readLong();
                    }
                    return longArray;
                default:
                    skipTagValue(type);
                    return null;
            }
        }

        private Object readCompound() throws IOException {
            Map<String, Object> map = new HashMap<>();

            while (true) {
                byte type = dis.readByte();
                if (type == TAG_END) break;

                String key = readUtf();
                Object value = readValue(type);
                map.put(key, value);
            }

            return map;
        }
    }

    // Simple JSON serializer for the dynamic NBT value structures we produce
    private static class NbtJsonSerializer {
        static String toJson(Object obj) {
            StringBuilder sb = new StringBuilder();
            writeValue(sb, obj);
            return sb.toString();
        }

        private static void writeValue(StringBuilder sb, Object obj) {
            if (obj == null) {
                sb.append("null");
            } else if (obj instanceof Map) {
                sb.append('{');
                boolean first = true;
                for (Object k : ((Map<?,?>)obj).keySet()) {
                    if (!first) sb.append(','); first = false;
                    sb.append('"').append(escape(k.toString())).append('"').append(':');
                    writeValue(sb, ((Map<?,?>)obj).get(k));
                }
                sb.append('}');
            } else if (obj instanceof java.util.List) {
                sb.append('[');
                boolean first = true;
                for (Object e : (java.util.List)obj) {
                    if (!first) sb.append(','); first = false;
                    writeValue(sb, e);
                }
                sb.append(']');
            } else if (obj instanceof String) {
                sb.append('"').append(escape((String)obj)).append('"');
            } else if (obj instanceof Number || obj instanceof Boolean) {
                sb.append(obj.toString());
            } else if (obj instanceof byte[]) {
                sb.append('[');
                byte[] a = (byte[])obj; for (int i=0;i<a.length;i++){ if (i>0) sb.append(','); sb.append(a[i]); }
                sb.append(']');
            } else if (obj instanceof int[]) {
                sb.append('[');
                int[] a = (int[])obj; for (int i=0;i<a.length;i++){ if (i>0) sb.append(','); sb.append(a[i]); }
                sb.append(']');
            } else if (obj instanceof long[]) {
                sb.append('[');
                long[] a = (long[])obj; for (int i=0;i<a.length;i++){ if (i>0) sb.append(','); sb.append(a[i]); }
                sb.append(']');
            } else {
                sb.append('"').append(escape(obj.toString())).append('"');
            }
        }

        private static String escape(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n","\\n");
        }
    }
}
