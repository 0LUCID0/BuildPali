package dev.buildpali.core.logic.schematic;

import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Sponge Schematic Format (.schem) v2 implementation.
 * Compatible with WorldEdit/FAWE schematics.
 *
 * @deprecated 이 클래스는 3dio 모듈로 이동되었습니다.
 *             {@link dev.buildpali.io.logic.schematic.SchematicFormat}를 사용하세요.
 *             이 클래스는 하위 호환성을 위해 유지되며, 향후 버전에서 제거될 예정입니다.
 */
@Deprecated
public class SchematicFormat {

    private static final int SCHEMATIC_VERSION = 2;
    private static final int DATA_VERSION = 3465; // MC 1.21.1

    /**
     * Save clipboard to .schem file (Sponge Schematic v2)
     * @deprecated {@link dev.buildpali.io.logic.schematic.SchematicFormat#save}를 사용하세요.
     */
    @Deprecated
    public static void save(Clipboard clipboard, Path file) throws IOException {
        if (clipboard.getBlockCount() == 0) {
            throw new IOException("Cannot save empty clipboard");
        }

        ClipboardBounds bounds = clipboard.getBounds();
        BlockPos3i min = bounds.getMin();
        BlockPos3i max = bounds.getMax();

        int width = max.getX() - min.getX() + 1;
        int height = max.getY() - min.getY() + 1;
        int length = max.getZ() - min.getZ() + 1;

        // Build palette
        Map<String, Integer> palette = new LinkedHashMap<>();
        List<ClipboardBlockEntry> entries = new ArrayList<>();
        clipboard.streamBlocks().forEach(entries::add);

        for (ClipboardBlockEntry entry : entries) {
            String blockId = entry.block().getId();
            if (!palette.containsKey(blockId)) {
                palette.put(blockId, palette.size());
            }
        }

        // Calculate bits per block
        int paletteSize = palette.size();

        // Build block data as varint array
        byte[] blockData = new byte[width * height * length];
        Arrays.fill(blockData, (byte) 0); // Default to palette index 0 (usually air)

        for (ClipboardBlockEntry entry : entries) {
            BlockPos3i pos = entry.position();
            int x = pos.getX() - min.getX();
            int y = pos.getY() - min.getY();
            int z = pos.getZ() - min.getZ();

            // YZX ordering (Sponge format)
            int index = (y * length + z) * width + x;
            if (index >= 0 && index < blockData.length) {
                Integer paletteIndex = palette.get(entry.block().getId());
                blockData[index] = (byte) (paletteIndex != null ? paletteIndex : 0);
            }
        }

        // Calculate origin offset
        BlockPos3i origin = clipboard.getOrigin();
        int offsetX = min.getX() - origin.getX();
        int offsetY = min.getY() - origin.getY();
        int offsetZ = min.getZ() - origin.getZ();

        // Write NBT
        try (OutputStream fos = Files.newOutputStream(file);
             GZIPOutputStream gzos = new GZIPOutputStream(fos);
             DataOutputStream dos = new DataOutputStream(gzos)) {

            // Root compound tag
            writeTagName(dos, 10, "Schematic");

            // Version
            writeTagName(dos, 3, "Version");
            dos.writeInt(SCHEMATIC_VERSION);

            // DataVersion
            writeTagName(dos, 3, "DataVersion");
            dos.writeInt(DATA_VERSION);

            // Width, Height, Length (shorts)
            writeTagName(dos, 2, "Width");
            dos.writeShort(width);
            writeTagName(dos, 2, "Height");
            dos.writeShort(height);
            writeTagName(dos, 2, "Length");
            dos.writeShort(length);

            // Offset (int array)
            writeTagName(dos, 11, "Offset");
            dos.writeInt(3);
            dos.writeInt(offsetX);
            dos.writeInt(offsetY);
            dos.writeInt(offsetZ);

            // Palette compound
            writeTagName(dos, 10, "Palette");
            for (Map.Entry<String, Integer> e : palette.entrySet()) {
                writeTagName(dos, 3, e.getKey());
                dos.writeInt(e.getValue());
            }
            dos.writeByte(0); // End Palette compound

            // PaletteMax
            writeTagName(dos, 3, "PaletteMax");
            dos.writeInt(paletteSize);

            // BlockData (byte array with varint encoding)
            byte[] varintData = encodeVarint(blockData);
            writeTagName(dos, 7, "BlockData");
            dos.writeInt(varintData.length);
            dos.write(varintData);

            // Metadata compound
            writeTagName(dos, 10, "Metadata");
            ClipboardMetadata meta = clipboard.getMetadata();
            if (meta != null && meta.getCreator() != null) {
                writeTagName(dos, 8, "Author");
                dos.writeUTF(meta.getCreator());
            }
            writeTagName(dos, 8, "Date");
            dos.writeUTF(new Date().toString());
            dos.writeByte(0); // End Metadata compound

            dos.writeByte(0); // End root compound
        }
    }

    /**
     * Load clipboard from .schem file (Sponge Schematic v2)
     */
    public static Clipboard load(Path file, BlockFactory blockFactory) throws IOException {
        if (!Files.exists(file)) {
            throw new FileNotFoundException("Schematic file not found: " + file);
        }

        try (InputStream fis = Files.newInputStream(file);
             GZIPInputStream gzis = new GZIPInputStream(fis);
             DataInputStream dis = new DataInputStream(gzis)) {

            // Read root compound
            byte rootType = dis.readByte();
            if (rootType != 10) {
                throw new IOException("Invalid schematic: expected compound tag");
            }
            int width = 0, height = 0, length = 0;
            int[] offset = {0, 0, 0};
            Map<Integer, String> palette = new HashMap<>();
            byte[] blockData = null;
            String author = "Unknown";

            // Parse NBT tags
            while (true) {
                byte tagType = dis.readByte();
                if (tagType == 0) break; // End tag

                String tagName = dis.readUTF();

                switch (tagType) {
                    case 2: // Short
                        short shortVal = dis.readShort();
                        if ("Width".equals(tagName)) {
                            width = shortVal;
                        } else if ("Height".equals(tagName)) {
                            height = shortVal;
                        } else if ("Length".equals(tagName)) {
                            length = shortVal;
                        }
                        break;
                    case 3: // Int
                        if (tagName.equals("Version") || tagName.equals("DataVersion") || tagName.equals("PaletteMax")) {
                            // Just read and skip
                        }
                        break;
                    case 7: // Byte array
                        int baLen = dis.readInt();
                        byte[] baData = new byte[baLen];
                        dis.readFully(baData);
                        if (tagName.equals("BlockData")) {
                            blockData = baData;
                        }
                        break;
                    case 10: // Compound
                        if (tagName.equals("Palette")) {
                            palette = readPaletteCompound(dis);
                        } else if (tagName.equals("Metadata")) {
                            author = readMetadataCompound(dis);
                        } else {
                            skipCompound(dis);
                        }
                        break;
                    case 11: // Int array
                        int iaLen = dis.readInt();
                        int[] iaData = new int[iaLen];
                        for (int i = 0; i < iaLen; i++) {
                            iaData[i] = dis.readInt();
                        }
                        if (tagName.equals("Offset") && iaLen >= 3) {
                            offset = iaData;
                        }
                        break;
                    default:
                        skipTag(dis, tagType);
                }
            }

            if (blockData == null || width == 0 || height == 0 || length == 0) {
                throw new IOException("Invalid schematic: missing required data");
            }

            // Decode varint block data
            int[] decodedBlocks = decodeVarint(blockData, width * height * length);

            // Build clipboard
            ClipboardImpl clipboard = new ClipboardImpl(new SimpleMetadata(author));

            // Set origin based on offset
            clipboard = (ClipboardImpl) clipboard.withOrigin(new BlockPos3i(-offset[0], -offset[1], -offset[2]));

            for (int y = 0; y < height; y++) {
                for (int z = 0; z < length; z++) {
                    for (int x = 0; x < width; x++) {
                        int index = (y * length + z) * width + x;
                        int paletteIndex = decodedBlocks[index];
                        String blockId = palette.getOrDefault(paletteIndex, "minecraft:air");

                        if (!blockId.equals("minecraft:air")) {
                            Block block = blockFactory.createBlock(blockId);
                            BlockPos3i pos = new BlockPos3i(x - offset[0], y - offset[1], z - offset[2]);
                            clipboard.set(pos, block, null);
                        }
                    }
                }
            }

            return clipboard;
        }
    }

    // === Helper methods ===

    private static void writeTagName(DataOutputStream dos, int type, String name) throws IOException {
        dos.writeByte(type);
        dos.writeUTF(name);
    }

    private static byte[] encodeVarint(byte[] data) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        for (byte b : data) {
            int value = b & 0xFF;
            while ((value & ~0x7F) != 0) {
                baos.write((value & 0x7F) | 0x80);
                value >>>= 7;
            }
            baos.write(value);
        }
        return baos.toByteArray();
    }

    private static int[] decodeVarint(byte[] data, int expectedSize) {
        int[] result = new int[expectedSize];
        int index = 0;
        int i = 0;
        while (i < data.length && index < expectedSize) {
            int value = 0;
            int shift = 0;
            while (i < data.length) {
                byte b = data[i++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) break;
                shift += 7;
            }
            result[index++] = value;
        }
        return result;
    }

    private static Map<Integer, String> readPaletteCompound(DataInputStream dis) throws IOException {
        Map<Integer, String> palette = new HashMap<>();
        while (true) {
            byte tagType = dis.readByte();
            if (tagType == 0) break;
            String blockId = dis.readUTF();
            if (tagType == 3) { // Int
                int paletteIndex = dis.readInt();
                palette.put(paletteIndex, blockId);
            } else {
                skipTag(dis, tagType);
            }
        }
        return palette;
    }

    private static String readMetadataCompound(DataInputStream dis) throws IOException {
        String author = "Unknown";
        while (true) {
            byte tagType = dis.readByte();
            if (tagType == 0) break;
            String tagName = dis.readUTF();
            if (tagType == 8 && tagName.equals("Author")) { // String
                author = dis.readUTF();
            } else {
                skipTag(dis, tagType);
            }
        }
        return author;
    }

    private static void skipCompound(DataInputStream dis) throws IOException {
        while (true) {
            byte tagType = dis.readByte();
            if (tagType == 0) break;
            dis.readUTF(); // tag name
            skipTag(dis, tagType);
        }
    }

    private static void skipTag(DataInputStream dis, int type) throws IOException {
        switch (type) {
            case 1:
                dis.readByte();
                break;
            case 2:
                dis.readShort();
                break;
            case 3:
                dis.readInt();
                break;
            case 4:
                dis.readLong();
                break;
            case 5:
                dis.readFloat();
                break;
            case 6:
                dis.readDouble();
                break;
            case 7: {
                int len = dis.readInt();
                dis.skipBytes(len);
                break;
            }
            case 8:
                dis.readUTF();
                break;
            case 9: {
                byte listType = dis.readByte();
                int listLen = dis.readInt();
                for (int i = 0; i < listLen; i++) {
                    skipTag(dis, listType);
                }
                break;
            }
            case 10:
                skipCompound(dis);
                break;
            case 11: {
                int len = dis.readInt();
                dis.skipBytes(len * 4);
                break;
            }
            case 12: {
                int len = dis.readInt();
                dis.skipBytes(len * 8);
                break;
            }
        }
    }

    /**
     * Factory interface for creating Block instances from IDs
     */
    @FunctionalInterface
    public interface BlockFactory {
        Block createBlock(String blockId);
    }

    /**
     * Simple metadata implementation
     */
    private static class SimpleMetadata implements ClipboardMetadata {
        private final String author;

        SimpleMetadata(String author) {
            this.author = author;
        }

        @Override
        public String getName() {
            return "Schematic";
        }

        @Override
        public String getCreator() {
            return author;
        }

        @Override
        public java.time.Instant getCreatedAt() {
            return java.time.Instant.now();
        }

        @Override
        public int getBlockCount() {
            return 0;
        }

        @Override
        public Map<String, String> getProperties() {
            return Collections.emptyMap();
        }
    }
}

