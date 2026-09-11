package dev.buildpali.io.logic.schematic;

import com.google.gson.Gson;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.nbt.NbtCompat;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Sponge Schematic Format (.schem) — writes v2, reads v1–v3.
 * WorldEdit/FAWE 스케매틱과 호환됨.
 *
 * <p>Offsets follow WorldEdit, the de-facto reference implementation: in v1/v2 the
 * top-level {@code Offset} is the region's absolute minimum and the paste offset
 * (min − origin) lives in {@code Metadata.WEOffsetX/Y/Z}; in v3 {@code Offset} is the
 * paste offset itself. A loaded clipboard has its origin at (0,0,0) and every block at
 * its paste offset, so "block − origin" survives a save/load round trip.</p>
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class SchematicFormat {

    private static final int SCHEMATIC_VERSION = 2;
    private static final int DATA_VERSION = 3955; // MC 1.21.1 (3465, used before, is 1.20.1)

    /** Refuse obviously hostile headers before allocating for them. */
    private static final long MAX_VOLUME = 64L * 1024 * 1024;
    /** Largest palette index accepted; real palettes are a few thousand states at most. */
    private static final int MAX_PALETTE_INDEX = 1 << 20;
    private static final String AIR = "minecraft:air";

    // Public compatibility utilities (mirrors legacy core SchematicFormat helpers)
    public static final int CURRENT_VERSION = SCHEMATIC_VERSION;
    public static final String FILE_EXTENSION = ".schem";
    public static final String LEGACY_FILE_EXTENSION = ".schematic";

    public static boolean hasValidExtension(String filename) {
        if (filename == null) return false;
        String lower = filename.toLowerCase(Locale.ROOT);
        return lower.endsWith(FILE_EXTENSION) || lower.endsWith(LEGACY_FILE_EXTENSION);
    }

    public static String ensureExtension(String filename) {
        if (filename == null) return null;
        if (hasValidExtension(filename)) return filename;
        return filename + FILE_EXTENSION;
    }

    public static int getBlockIndex(int x, int y, int z, int width, int length) {
        return (y * length + z) * width + x;
    }

    public static int[] getCoordinates(int index, int width, int length) {
        int x = index % width;
        int z = (index / width) % length;
        int y = index / (width * length);
        return new int[]{ x, y, z };
    }

    /**
     * 클립보드를 .schem 파일로 저장 (Sponge Schematic v2)
     *
     * @param clipboard 저장할 클립보드
     * @param file 저장 경로
     * @throws IOException 저장 실패 시
     */
    public static void save(Clipboard clipboard, Path file) throws IOException {
        if (clipboard.getBlockCount() == 0) {
            throw new IOException("Cannot save empty clipboard");
        }

        ClipboardBounds bounds = clipboard.getBounds();
        final BlockPos3i min = bounds.getMin();
        BlockPos3i max = bounds.getMax();

        final int width = max.getX() - min.getX() + 1;
        int height = max.getY() - min.getY() + 1;
        final int length = max.getZ() - min.getZ() + 1;
        if (width > 0xFFFF || height > 0xFFFF || length > 0xFFFF) {
            throw new IOException("Clipboard too large for .schem: " + width + "x" + height + "x" + length);
        }
        long volume = (long) width * height * length;
        if (volume > MAX_VOLUME) {
            throw new IOException("Clipboard too large for .schem: " + volume + " cells");
        }

        // Palette keys are full block states so stairs/logs/doors keep their orientation.
        // Index 0 is air: cells the clipboard holds no entry for must stay empty.
        final Map<String, Integer> palette = new LinkedHashMap<>();
        palette.put(AIR, 0);
        final int[] blockData = new int[(int) volume];
        final int wl = width * length;

        clipboard.streamBlocks().forEach(entry -> {
            BlockPos3i pos = entry.position();
            int x = pos.getX() - min.getX();
            int y = pos.getY() - min.getY();
            int z = pos.getZ() - min.getZ();

            // YZX ordering (Sponge format)
            int index = y * wl + z * width + x;
            if (index >= 0 && index < blockData.length) {
                String state = stateString(entry.block());
                Integer palIdx = palette.get(state);
                if (palIdx == null) {
                    palIdx = palette.size();
                    palette.put(state, palIdx);
                }
                blockData[index] = palIdx;
            }
        });

        BlockPos3i origin = clipboard.getOrigin();
        int[] pasteOffset = {
            min.getX() - origin.getX(),
            min.getY() - origin.getY(),
            min.getZ() - origin.getZ()
        };

        try (OutputStream fos = Files.newOutputStream(file);
             GZIPOutputStream gzos = new GZIPOutputStream(fos);
             DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(gzos))) {

            NbtCompat.writeCompoundStart(dos, "Schematic");
            NbtCompat.writeInt(dos, "Version", SCHEMATIC_VERSION);
            NbtCompat.writeInt(dos, "DataVersion", DATA_VERSION);
            NbtCompat.writeShort(dos, "Width", (short) width);
            NbtCompat.writeShort(dos, "Height", (short) height);
            NbtCompat.writeShort(dos, "Length", (short) length);

            // WorldEdit reads a v2 Offset as the absolute minimum and takes the paste
            // offset from Metadata.WEOffset*. Writing the paste offset in both places makes
            // it reconstruct origin = (0,0,0) and paste at the same spot relative to the player.
            NbtCompat.writeIntArray(dos, "Offset", pasteOffset);

            NbtCompat.writeInt(dos, "PaletteMax", palette.size());
            NbtCompat.writeCompoundStart(dos, "Palette");
            for (Map.Entry<String, Integer> e : palette.entrySet()) {
                NbtCompat.writeInt(dos, e.getKey(), e.getValue());
            }
            NbtCompat.writeCompoundEnd(dos);

            // One unsigned varint per cell, so palettes past 255 states survive.
            NbtCompat.writeByteArray(dos, "BlockData", NbtCompat.encodeVarint(blockData));

            NbtCompat.writeCompoundStart(dos, "Metadata");
            ClipboardMetadata meta = clipboard.getMetadata();
            if (meta != null && meta.getCreator() != null) {
                NbtCompat.writeString(dos, "Author", meta.getCreator());
            }
            if (meta != null && meta.getName() != null) {
                NbtCompat.writeString(dos, "Name", meta.getName());
            }
            NbtCompat.writeLong(dos, "Date", System.currentTimeMillis());
            NbtCompat.writeInt(dos, "WEOffsetX", pasteOffset[0]);
            NbtCompat.writeInt(dos, "WEOffsetY", pasteOffset[1]);
            NbtCompat.writeInt(dos, "WEOffsetZ", pasteOffset[2]);
            NbtCompat.writeCompoundEnd(dos);

            NbtCompat.writeCompoundEnd(dos); // root
        }
    }

    /**
     * .schem 파일에서 클립보드 로드 (Sponge Schematic v1–v3)
     *
     * @param file 로드할 파일
     * @param blockFactory 블록 생성 팩토리 (receives a bare id; properties are applied
     *                     with {@link Block#withProperty})
     * @param clipboardFactory 클립보드 생성 팩토리
     * @return 로드된 클립보드
     * @throws IOException 로드 실패 시
     */
    public static Clipboard load(Path file, BlockFactory blockFactory, ClipboardFactory clipboardFactory) throws IOException {
        if (!Files.exists(file)) {
            throw new FileNotFoundException("Schematic file not found: " + file);
        }

        Map<String, Object> root;
        try (InputStream fis = Files.newInputStream(file);
             GZIPInputStream gzis = new GZIPInputStream(fis);
             DataInputStream dis = new DataInputStream(new BufferedInputStream(gzis))) {
            if (dis.readByte() != 10) {
                throw new IOException("Invalid schematic: expected compound tag");
            }
            dis.readUTF(); // root name: "Schematic" in v1/v2, "" in v3
            root = NbtCompat.readNbtCompound(dis);
        }

        // v3 wraps everything in a "Schematic" compound under an unnamed root.
        Map<String, Object> schem = compound(root, "Schematic");
        if (schem == null) {
            schem = root;
        }

        int version = intOf(schem.get("Version"), 1);
        int width = unsignedShort(schem.get("Width"));
        int height = unsignedShort(schem.get("Height"));
        int length = unsignedShort(schem.get("Length"));
        if (width == 0 || height == 0 || length == 0) {
            throw new IOException("Invalid schematic: missing dimensions");
        }
        long volume = (long) width * height * length;
        if (volume > MAX_VOLUME) {
            throw new IOException("Schematic too large: " + width + "x" + height + "x" + length);
        }

        Map<String, Object> paletteTag;
        byte[] blockData;
        Object blockEntities;
        if (version >= 3) {
            Map<String, Object> blocks = compound(schem, "Blocks");
            if (blocks == null) {
                throw new IOException("Invalid v3 schematic: no Blocks container");
            }
            paletteTag = compound(blocks, "Palette");
            blockData = bytesOf(blocks.get("Data"));
            blockEntities = blocks.get("BlockEntities");
        } else {
            paletteTag = compound(schem, "Palette");
            blockData = bytesOf(schem.get("BlockData"));
            blockEntities = schem.containsKey("BlockEntities") ? schem.get("BlockEntities") : schem.get("TileEntities");
        }
        if (paletteTag == null || paletteTag.isEmpty() || blockData == null) {
            // Legacy MCEdit .schematic (numeric ids) has neither.
            throw new IOException("Unsupported schematic (no Sponge palette; legacy MCEdit format?)");
        }

        Map<String, Object> metadataTag = compound(schem, "Metadata");
        int[] offset = pasteOffset(version, schem, metadataTag);
        String author = metadataTag != null && metadataTag.get("Author") instanceof String
            ? (String) metadataTag.get("Author") : "Unknown";

        // Resolve each palette entry once; null = air or a block the factory can't make.
        int maxIdx = -1;
        Map<Integer, String> paletteById = new HashMap<>();
        for (Map.Entry<String, Object> e : paletteTag.entrySet()) {
            if (!(e.getValue() instanceof Number)) continue;
            int idx = ((Number) e.getValue()).intValue();
            if (idx < 0 || idx > MAX_PALETTE_INDEX) {
                throw new IOException("Corrupt palette index " + idx + " for " + e.getKey());
            }
            paletteById.put(idx, e.getKey());
            if (idx > maxIdx) maxIdx = idx;
        }
        Block[] paletteBlocks = new Block[maxIdx + 1];
        for (Map.Entry<Integer, String> e : paletteById.entrySet()) {
            paletteBlocks[e.getKey()] = createBlock(blockFactory, e.getValue());
        }

        // properties to pass via metadata
        Map<String, String> properties = new HashMap<>();
        Gson gson = new Gson();
        try {
            properties.put("BP_PALETTE", gson.toJson(paletteById));
            if (blockEntities != null) {
                properties.put("BP_BLOCK_ENTITIES", gson.toJson(blockEntities));
            }
        } catch (Exception ignored) {}

        MutableClipboard clipboard = clipboardFactory.createClipboard(new SimpleMetadata(author, properties));
        clipboard.setOrigin(new BlockPos3i(0, 0, 0));

        // Palette indices: unsigned LEB128 varints in YZX order.
        int total = (int) volume;
        int wl = width * length;
        int i = 0;
        for (int index = 0; index < total; index++) {
            int value = 0;
            int shift = 0;
            while (true) {
                if (i >= blockData.length) {
                    throw new IOException("Truncated block data: " + index + " of " + total + " cells");
                }
                byte b = blockData[i++];
                value |= (b & 0x7F) << shift;
                if ((b & 0x80) == 0) break;
                shift += 7;
                if (shift > 28) {
                    throw new IOException("Corrupt varint in block data at cell " + index);
                }
            }
            Block block = value < paletteBlocks.length ? paletteBlocks[value] : null;
            if (block != null) {
                int y = index / wl;
                int rem = index - y * wl;
                int z = rem / width;
                int x = rem - z * width;
                clipboard.set(new BlockPos3i(offset[0] + x, offset[1] + y, offset[2] + z), block);
            }
        }

        return clipboard;
    }

    /** "minecraft:oak_stairs[facing=east,half=bottom]" — properties sorted for stable output. */
    static String stateString(Block block) {
        Map<String, String> props = block.getProperties();
        if (props == null || props.isEmpty()) {
            return block.getId();
        }
        StringBuilder sb = new StringBuilder(block.getId()).append('[');
        boolean first = true;
        for (Map.Entry<String, String> e : new TreeMap<>(props).entrySet()) {
            if (!first) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
            first = false;
        }
        return sb.append(']').toString();
    }

    /** Parses a palette state; the factory gets the bare id, properties go through withProperty. */
    private static Block createBlock(BlockFactory factory, String state) {
        int open = state.indexOf('[');
        String id = open < 0 ? state : state.substring(0, open);
        if (id.equals(AIR) || id.equals("air")) {
            return null;
        }
        Block block = factory.createBlock(id);
        if (block == null || open < 0 || !state.endsWith("]")) {
            return block;
        }
        String body = state.substring(open + 1, state.length() - 1);
        for (String kv : body.split(",")) {
            int eq = kv.indexOf('=');
            if (eq > 0) {
                block = block.withProperty(kv.substring(0, eq).trim(), kv.substring(eq + 1).trim());
            }
        }
        return block;
    }

    /** min − origin: v3 stores it as Offset; v1/v2 (WorldEdit) as Metadata.WEOffset*. */
    private static int[] pasteOffset(int version, Map<String, Object> schem, Map<String, Object> metadata) {
        if (version >= 3) {
            Object o = schem.get("Offset");
            if (o instanceof int[] && ((int[]) o).length >= 3) {
                int[] off = (int[]) o;
                return new int[]{off[0], off[1], off[2]};
            }
            return new int[3];
        }
        if (metadata != null && metadata.get("WEOffsetX") instanceof Number) {
            return new int[]{
                intOf(metadata.get("WEOffsetX"), 0),
                intOf(metadata.get("WEOffsetY"), 0),
                intOf(metadata.get("WEOffsetZ"), 0)
            };
        }
        // No WorldEdit metadata: WorldEdit itself pastes such files with origin = min.
        return new int[3];
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> compound(Map<String, Object> parent, String key) {
        Object o = parent.get(key);
        return o instanceof Map ? (Map<String, Object>) o : null;
    }

    private static byte[] bytesOf(Object o) {
        return o instanceof byte[] ? (byte[]) o : null;
    }

    private static int intOf(Object o, int fallback) {
        return o instanceof Number ? ((Number) o).intValue() : fallback;
    }

    private static int unsignedShort(Object o) {
        if (o instanceof Short) return ((Short) o) & 0xFFFF;
        return o instanceof Number ? ((Number) o).intValue() : 0;
    }

    /**
     * 블록 ID로부터 Block 인스턴스를 생성하는 팩토리 인터페이스
     */
    @FunctionalInterface
    public interface BlockFactory {
        Block createBlock(String blockId);
    }

    /**
     * 클립보드 생성 팩토리 인터페이스
     */
    @FunctionalInterface
    public interface ClipboardFactory {
        MutableClipboard createClipboard(ClipboardMetadata metadata);
    }

    /**
     * 수정 가능한 클립보드 인터페이스
     */
    public interface MutableClipboard extends Clipboard {
        void setOrigin(BlockPos3i origin);
        void set(BlockPos3i pos, Block block);
    }

    /**
     * 간단한 메타데이터 구현 (properties 포함)
     */
    private static class SimpleMetadata implements ClipboardMetadata {
        private final String author;
        private final Map<String,String> properties;

        SimpleMetadata(String author, Map<String,String> properties) {
            this.author = author;
            this.properties = properties != null ? Collections.unmodifiableMap(new HashMap<>(properties)) : Collections.emptyMap();
        }

        @Override public String getName() { return "Schematic"; }
        @Override public String getCreator() { return author; }
        @Override public Instant getCreatedAt() { return Instant.now(); }
        @Override public int getBlockCount() { return 0; }
        @Override public Map<String, String> getProperties() { return properties; }
    }
}
