package dev.buildpali.core.logic.clipboard;
import java.time.Instant;


import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.annotations.SPI;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Map;
import java.util.Objects;
import java.util.HashMap;

/**
 * Clipboard file I/O.
 *
 * <p>Format is a small self-describing binary blob: a magic string, a format
 * version, the origin, then one record per block (position + block id). It is
 * deliberately simple rather than NBT/WorldEdit-compatible — these files back
 * BuildPali's own blueprint browser. Reading a WorldEdit {@code .schem} is a
 * separate concern.</p>
 *
 * <p>Previously both {@code write} and {@code read} were stubs: write emitted
 * only {@code "<formatId>:<name>"} and read always returned an empty
 * "placeholder" clipboard, so nothing round-tripped.</p>
 */
@SPI
public class ClipboardIOImpl implements ClipboardIO {

    private final String formatId;
    public ClipboardIOImpl(String formatId, String formatName) {
        this.formatId = Objects.requireNonNull(formatId, "formatId cannot be null");
        Objects.requireNonNull(formatName, "formatName cannot be null");
    }

    @Override
    public String getFormatId() {
        return formatId;
    }

    /** File extension; must match what {@code SchematicManagerState} scans for. */
    public static final String EXTENSION = "bpschem";

    private static final String MAGIC = "BPCB";
    /** 2 adds per-block data (block-entity SNBT); version 1 files still load. */
    private static final int VERSION = 2;
    /** Upper bound for one block's data, so a corrupt length can't allocate wildly. */
    private static final int MAX_DATA_BYTES = 16 * 1024 * 1024;

    @Override
    public String getFileExtension() {
        return EXTENSION;
    }

    @Override
    public void write(ClipboardData data, OutputStream output) throws IOException {
        Objects.requireNonNull(data, "data cannot be null");
        Objects.requireNonNull(output, "output cannot be null");

        Clipboard clipboard = data.getClipboard();
        java.io.DataOutputStream out = new java.io.DataOutputStream(output);
        out.writeUTF(MAGIC);
        out.writeInt(VERSION);
        out.writeUTF(data.getMetadata() != null && data.getMetadata().getName() != null
                ? data.getMetadata().getName() : "Unnamed");

        dev.buildpali.api.world.BlockPos3i origin =
                clipboard != null ? clipboard.getOrigin() : dev.buildpali.api.world.BlockPos3i.ORIGIN;
        out.writeInt(origin.getX());
        out.writeInt(origin.getY());
        out.writeInt(origin.getZ());

        int count = clipboard != null ? clipboard.getBlockCount() : 0;
        out.writeInt(count);
        if (clipboard != null) {
            // Collect first so a mismatch between getBlockCount() and the stream
            // can't desynchronise the reader.
            java.util.List<dev.buildpali.api.clipboard.ClipboardBlockEntry> entries =
                    new java.util.ArrayList<>(count);
            clipboard.streamBlocks().forEach(entries::add);
            for (int i = 0; i < count && i < entries.size(); i++) {
                dev.buildpali.api.clipboard.ClipboardBlockEntry e = entries.get(i);
                dev.buildpali.api.world.BlockPos3i pos = e.position();
                out.writeInt(pos.getX());
                out.writeInt(pos.getY());
                out.writeInt(pos.getZ());
                dev.buildpali.api.world.Block b = e.block();
                String id = b != null && b.getId() != null ? b.getId() : "minecraft:air";
                out.writeUTF(id);
                // Properties matter: without them stairs, doors and logs come
                // back in their default orientation.
                Map<String, String> props = b != null ? b.getProperties() : null;
                if (props == null || props.isEmpty()) {
                    out.writeInt(0);
                } else {
                    out.writeInt(props.size());
                    for (Map.Entry<String, String> pe : props.entrySet()) {
                        out.writeUTF(pe.getKey() == null ? "" : pe.getKey());
                        out.writeUTF(pe.getValue() == null ? "" : pe.getValue());
                    }
                }
                // Block-entity data (chest contents, sign text), length-prefixed UTF-8:
                // writeUTF caps at 64 KB, which a shulker box of books can exceed.
                String blockData = b != null ? b.getDataKey() : null;
                if (blockData == null) {
                    out.writeInt(-1);
                } else {
                    byte[] bytes = blockData.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    out.writeInt(bytes.length);
                    out.write(bytes);
                }
            }
        }
        out.flush();
    }

    @Override
    public ClipboardData read(InputStream input) throws IOException {
        Objects.requireNonNull(input, "input cannot be null");

        java.io.DataInputStream in = new java.io.DataInputStream(input);
        String magic = in.readUTF();
        if (!MAGIC.equals(magic)) {
            throw new IOException("Not a BuildPali clipboard file (magic=" + magic + ")");
        }
        int version = in.readInt();
        if (version < 1 || version > VERSION) {
            throw new IOException("Unsupported clipboard version: " + version);
        }
        String name = in.readUTF();

        ClipboardMetadataImpl meta = new ClipboardMetadataImpl();
        meta.setName(name);
        ClipboardImpl clipboard = new ClipboardImpl(meta);

        int ox = in.readInt(), oy = in.readInt(), oz = in.readInt();
        int count = in.readInt();
        if (count < 0 || count > MAX_BLOCKS) {
            throw new IOException("Implausible block count: " + count);
        }
        for (int i = 0; i < count; i++) {
            int x = in.readInt(), y = in.readInt(), z = in.readInt();
            String id = in.readUTF();
            int propCount = in.readInt();
            Map<String, String> props;
            if (propCount <= 0) {
                props = java.util.Collections.emptyMap();
            } else {
                props = new HashMap<>(propCount);
                for (int pi = 0; pi < propCount; pi++) {
                    String k = in.readUTF();
                    props.put(k, in.readUTF());
                }
            }
            String blockData = null;
            if (version >= 2) {
                int len = in.readInt();
                if (len > MAX_DATA_BYTES) {
                    throw new IOException("Implausible block data length: " + len);
                }
                if (len >= 0) {
                    byte[] bytes = new byte[len];
                    in.readFully(bytes);
                    blockData = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
                }
            }
            clipboard.set(dev.buildpali.api.world.BlockPos3i.of(x, y, z),
                    new SimpleBlock(id, props, blockData), null);
        }
        meta.setBlockCount(count);

        Clipboard positioned = clipboard.withOrigin(
                dev.buildpali.api.world.BlockPos3i.of(ox, oy, oz));
        return new SimpleClipboardData(name, positioned);
    }

    /** Upper bound so a corrupt header can't make the reader allocate wildly. */
    private static final int MAX_BLOCKS = 50_000_000;

    /** Minimal {@link dev.buildpali.api.world.Block} holding an id, properties and optional data. */
    private static final class SimpleBlock implements dev.buildpali.api.world.Block {
        private final String id;
        private final Map<String, String> properties;
        private final String data;

        SimpleBlock(String id, Map<String, String> properties, String data) {
            this.id = id;
            this.properties = properties == null ? java.util.Collections.emptyMap() : properties;
            this.data = data;
        }

        @Override public String getId() { return id; }
        @Override public Map<String, String> getProperties() { return properties; }
        @Override public String getDataKey() { return data; }

        @Override
        public dev.buildpali.api.world.Block withProperty(String name, String value) {
            Map<String, String> next = new HashMap<>(properties);
            next.put(name, value);
            return new SimpleBlock(id, next, data);
        }
    }

    /**
     * Simple metadata implementation.
     */
    public static class ClipboardMetadataImpl implements ClipboardMetadata {
        private String name = "Unnamed";
        private String creator = "Unknown";
        private Instant createdAt = Instant.now();
        private int blockCount = 0;
        private Map<String, String> properties = new HashMap<>();

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getCreator() {
            return creator;
        }

        @Override
        public Instant getCreatedAt() {
            return createdAt;
        }

        @Override
        public int getBlockCount() {
            return blockCount;
        }

        @Override
        public Map<String, String> getProperties() {
            return properties;
        }

        public void setName(String name) {
            this.name = Objects.requireNonNull(name, "name");
        }

        public void setCreator(String creator) {
            this.creator = Objects.requireNonNull(creator, "creator");
        }

        public void setBlockCount(int blockCount) {
            this.blockCount = blockCount;
        }
    }

    private static class SimpleClipboardData implements ClipboardData {
        private final String id;
        private final Clipboard clipboard;

        SimpleClipboardData(String id, Clipboard clipboard) {
            this.id = id;
            this.clipboard = clipboard;
        }

        @Override
        public Clipboard getClipboard() {
            return clipboard;
        }

        @Override
        public ClipboardMetadata getMetadata() {
            return clipboard.getMetadata();
        }

        @Override
        public String getId() {
            return id;
        }
    }
}
