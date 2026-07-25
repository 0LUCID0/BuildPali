package dev.buildpali.core.logic.clipboard.schematic;
import dev.buildpali.api.clipboard.schematic.BlockEntityTransformer;
import java.util.List;


import dev.buildpali.api.world.BlockPos3i;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import dev.buildpali.api.nbt.NbtCompat;

/**
 * Writes Clipboard data to Sponge Schematic format (.schem) files.
 */
public class SchematicWriter {

    public static final String META_BP_BLOCK_ENTITIES = "BP_BLOCK_ENTITIES";

    // Local tag constants (moved from core shim) to avoid depending on core.SchematicFormat
    public static final String TAG_VERSION = "Version";
    public static final String TAG_DATA_VERSION = "DataVersion";
    public static final String TAG_WIDTH = "Width";
    public static final String TAG_HEIGHT = "Height";
    public static final String TAG_LENGTH = "Length";
    public static final String TAG_OFFSET = "Offset";
    public static final String TAG_PALETTE = "Palette";
    public static final String TAG_PALETTE_MAX = "PaletteMax";
    public static final String TAG_BLOCK_DATA = "BlockData";
    public static final String TAG_METADATA = "Metadata";
    public static final String TAG_META_NAME = "name";
    public static final String TAG_META_AUTHOR = "author";
    public static final String TAG_META_DATE = "date";

    // Default data version for Minecraft 1.21 (approximate constant retained locally)
    public static final int DATA_VERSION_1_21 = 3465;

    private final int dataVersion;
    private String author;
    private String name;
    private long date;

    public SchematicWriter() { this(DATA_VERSION_1_21); }
    public SchematicWriter(int dataVersion) { this.dataVersion = dataVersion; this.date = System.currentTimeMillis(); }

    public SchematicWriter setAuthor(String author) { this.author = author; return this; }
    public SchematicWriter setName(String name) { this.name = name; return this; }
    public SchematicWriter setDate(long timestamp) { this.date = timestamp; return this; }

    public void save(ClipboardData clipboard, File file) throws IOException {
        // Use local write() implementation to write a GZIP-compressed .schem file
        try (FileOutputStream fos = new FileOutputStream(file); GZIPOutputStream gzos = new GZIPOutputStream(fos)) {
            write(clipboard, gzos);
            gzos.finish();
        }
    }

    public void write(ClipboardData clipboard, OutputStream out) throws IOException {
        DataOutputStream dos = new DataOutputStream(out);

        // Root compound
        NbtCompat.writeCompoundStart(dos, "");

        // Version - use io module's canonical constant
        NbtCompat.writeInt(dos, TAG_VERSION, SchematicFormat.CURRENT_VERSION);
        NbtCompat.writeInt(dos, TAG_DATA_VERSION, dataVersion);

        // Dimensions
        NbtCompat.writeShort(dos, TAG_WIDTH, (short) clipboard.getWidth());
        NbtCompat.writeShort(dos, TAG_HEIGHT, (short) clipboard.getHeight());
        NbtCompat.writeShort(dos, TAG_LENGTH, (short) clipboard.getLength());

        // Offset
        int[] offset = clipboard.getOffset();
        NbtCompat.writeIntArray(dos, TAG_OFFSET, offset);

        // Build palette
        Map<String, Integer> palette = new HashMap<>();
        int paletteMax = buildPalette(clipboard, palette);

        // Write palette
        NbtCompat.writeInt(dos, TAG_PALETTE_MAX, paletteMax);
        NbtCompat.writeCompoundStart(dos, TAG_PALETTE);
        for (Map.Entry<String, Integer> entry : palette.entrySet()) {
            NbtCompat.writeInt(dos, entry.getKey(), entry.getValue());
        }
        NbtCompat.writeCompoundEnd(dos);

        // Write block data (varint encoded)
        byte[] blockData = encodeBlockData(clipboard, palette);
        NbtCompat.writeByteArray(dos, TAG_BLOCK_DATA, blockData);

        // Write block entities list if provided as raw object (List of compound maps)
        Object beRaw = clipboard.getBlockEntitiesRaw();
        if (beRaw instanceof List) {
            try {
                @SuppressWarnings("unchecked") List<?> list = (List<?>) beRaw;
                BlockEntityTransformer.writeBlockEntitiesListToNbtStream(dos, list, "BlockEntities");
            } catch (Exception ex) { }
        }

        // Metadata (optional)
        String beJson = clipboard.getBlockEntitiesJson();
        boolean anyMeta = hasMetadata() || (beJson != null && !beJson.isEmpty());
        if (anyMeta) {
            NbtCompat.writeCompoundStart(dos, TAG_METADATA);
            if (name != null && !name.isEmpty()) NbtCompat.writeString(dos, TAG_META_NAME, name);
            if (author != null && !author.isEmpty()) NbtCompat.writeString(dos, TAG_META_AUTHOR, author);
            if (date > 0) NbtCompat.writeLong(dos, TAG_META_DATE, date);
            if (beJson != null && !beJson.isEmpty()) NbtCompat.writeString(dos, META_BP_BLOCK_ENTITIES, beJson);
            NbtCompat.writeCompoundEnd(dos);
        }

        // End root compound
        NbtCompat.writeCompoundEnd(dos);
        dos.flush();
    }

    private int buildPalette(ClipboardData clipboard, Map<String, Integer> palette) {
        int nextId = 0;
        palette.put("minecraft:air", nextId++);
        int width = clipboard.getWidth(); int height = clipboard.getHeight(); int length = clipboard.getLength();
        for (int y=0;y<height;y++) for (int z=0;z<length;z++) for (int x=0;x<width;x++) {
            String blockState = clipboard.getBlock(x,y,z);
            if (blockState == null || blockState.isEmpty()) blockState = "minecraft:air";
            if (!palette.containsKey(blockState)) palette.put(blockState, nextId++);
        }
        return nextId;
    }

    private byte[] encodeBlockData(ClipboardData clipboard, Map<String, Integer> palette) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int width = clipboard.getWidth(), height = clipboard.getHeight(), length = clipboard.getLength();
        for (int y=0;y<height;y++) for (int z=0;z<length;z++) for (int x=0;x<width;x++) {
            String blockState = clipboard.getBlock(x,y,z);
            if (blockState == null || blockState.isEmpty()) blockState = "minecraft:air";
            int id = palette.getOrDefault(blockState, 0);
            writeVarInt(baos, id);
        }
        return baos.toByteArray();
    }

    private static void writeVarInt(OutputStream out, int value) throws IOException {
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    private boolean hasMetadata() { return author != null || name != null || date > 0; }

    // ClipboardData interface
    public interface ClipboardData {
        int getWidth(); int getHeight(); int getLength(); int[] getOffset(); String getBlock(int x, int y, int z);
        default String getBlockEntitiesJson() { return null; }
        default Object getBlockEntitiesRaw() { return null; }
    }
}
