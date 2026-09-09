package dev.buildpali.core.logic.schematic;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.clipboard.ClipboardBounds;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.api.clipboard.MutableClipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboard;
import dev.buildpali.api.clipboard.impl.SimpleClipboardBounds;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;


import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.schematic.SchematicIO;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.Stream;

/**
 * Manages schematic files for players.
 * Handles saving, loading, listing, and deleting schematics.
 */
public class SchematicManager {

    private final Path schematicsDir;
    private final BlockFactory blockFactory;

    /** Simple factory interface to avoid direct dependency on external modules */
    @FunctionalInterface
    public interface BlockFactory {
        Block createBlock(String blockId);
    }

    public SchematicManager(Path schematicsDir, BlockFactory blockFactory) {
        this.schematicsDir = schematicsDir;
        this.blockFactory = blockFactory;

        // Ensure directory exists
        try {
            Files.createDirectories(schematicsDir);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create schematics directory", e);
        }
    }

    private SchematicIO findSchematicIO() {
        ServiceLoader<SchematicIO> loader = ServiceLoader.load(SchematicIO.class);
        for (SchematicIO impl : loader) return impl;
        return null;
    }

    private SchematicIO.BlockFactory toApiBlockFactory(BlockFactory bf) {
        return bf == null ? null : (id -> bf.createBlock(id));
    }

    /**
     * Save a clipboard to a schematic file.
     */
    public void save(Clipboard clipboard, String name) throws IOException {
        SchematicIO io = findSchematicIO();
        if (io == null) throw new UnsupportedOperationException("No SchematicIO implementation available at runtime");
        Path file = schematicsDir.resolve(sanitizeName(name) + ".schem");
        io.save(clipboard, file);
    }

    /**
     * Load a clipboard from a schematic file.
     */
    public Clipboard load(String name) throws IOException {
        SchematicIO io = findSchematicIO();
        if (io == null) throw new UnsupportedOperationException("No SchematicIO implementation available at runtime");
        Path file = schematicsDir.resolve(sanitizeName(name) + ".schem");
        if (!Files.exists(file)) {
            file = schematicsDir.resolve(sanitizeName(name));
            if (!Files.exists(file)) throw new IOException("Schematic not found: " + name);
        }
        // Convert core BlockFactory to API BlockFactory
        SchematicIO.BlockFactory bf = toApiBlockFactory(this.blockFactory);
        SchematicIO.ClipboardFactory cf = metadata -> {
            // Provide a minimal mutable clipboard implementation backed by a linked map
            return new MutableClipboard() {
                private final Map<BlockPos3i, Block> blocks = new LinkedHashMap<>();
                private BlockPos3i origin = BlockPos3i.ZERO;
                private final ClipboardMetadata md = metadata;

                @Override public void setOrigin(BlockPos3i o) { this.origin = o; }
                @Override public void set(BlockPos3i pos, Block block) { this.blocks.put(pos, block); }

                @Override public BlockPos3i getOrigin() { return origin; }
                @Override public ClipboardBounds getBounds() { return SimpleClipboardBounds.fromPositions(blocks.keySet()); }
                @Override public Clipboard withOrigin(BlockPos3i newOrigin) {
                    Map<BlockPos3i, String> idMap = new LinkedHashMap<>();
                    for (Entry<BlockPos3i, Block> e : blocks.entrySet()) {
                        idMap.put(e.getKey(), e.getValue() == null ? "minecraft:air" : e.getValue().getId());
                    }
                    return SimpleClipboard.fromBlockIds(idMap, newOrigin);
                }

                @Override public int getBlockCount() { return blocks.size(); }
                @Override public Stream<ClipboardBlockEntry> streamBlocks() { return blocks.entrySet().stream().map(e -> new ClipboardBlockEntry(e.getKey(), e.getValue())); }
                @Override public ClipboardMetadata getMetadata() { return md; }
            };
        };
        return io.load(file, bf, cf);
    }

    /**
     * List all available schematics
     */
    public List<SchematicInfo> list() throws IOException {
        List<SchematicInfo> result = new ArrayList<>();

        if (!Files.exists(schematicsDir)) {
            return result;
        }

        try (Stream<Path> stream = Files.list(schematicsDir)) {
            stream.filter(p -> p.toString().endsWith(".schem") || p.toString().endsWith(".schematic"))
                  .forEach(p -> {
                      String fileName = p.getFileName().toString();
                      String name = stripSchematicExtension(fileName);
                      try {
                          long size = Files.size(p);
                          long modified = Files.getLastModifiedTime(p).toMillis();
                          result.add(new SchematicInfo(name, size, modified));
                      } catch (IOException ignored) {
                          result.add(new SchematicInfo(name, 0, 0));
                      }
                  });
        }

        // Sort by name
        result.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        return result;
    }

    /**
     * Delete a schematic file
     */
    public boolean delete(String name) throws IOException {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");

        if (!Files.exists(file)) {
            file = schematicsDir.resolve(safeName + ".schematic");
        }

        if (Files.exists(file)) {
            Files.delete(file);
            return true;
        }
        return false;
    }

    /**
     * Check if a schematic exists
     */
    public boolean exists(String name) {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");
        if (Files.exists(file)) return true;

        file = schematicsDir.resolve(safeName + ".schematic");
        return Files.exists(file);
    }

    /**
     * Get the path to the schematics directory
     */
    public Path getSchematicsDir() {
        return schematicsDir;
    }

    private static String stripSchematicExtension(String fileName) {
        if (fileName.endsWith(".schematic")) {
            return fileName.substring(0, fileName.length() - 10);
        } else if (fileName.endsWith(".schem")) {
            return fileName.substring(0, fileName.length() - 6);
        }
        return fileName;
    }

    private static final java.util.regex.Pattern INVALID_FILENAME_CHARS =
            java.util.regex.Pattern.compile("[^a-zA-Z0-9_\\-.]");

    /**
     * Sanitize name to prevent directory traversal
     */
    private String sanitizeName(String name) {
        return INVALID_FILENAME_CHARS.matcher(name).replaceAll("_");
    }

    /**
     * Schematic file information
     */
    public static class SchematicInfo {
        private final String name;
        private final long sizeBytes;
        private final long modifiedTime;

        public SchematicInfo(String name, long sizeBytes, long modifiedTime) {
            this.name = name;
            this.sizeBytes = sizeBytes;
            this.modifiedTime = modifiedTime;
        }

        public String getName() {
            return name;
        }

        public long getSizeBytes() {
            return sizeBytes;
        }

        public long getModifiedTime() {
            return modifiedTime;
        }

        public String getFormattedSize() {
            if (sizeBytes < 1024) return sizeBytes + " B";
            if (sizeBytes < 1024 * 1024) return String.format("%.1f KB", sizeBytes / 1024.0);
            return String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0));
        }
    }
}
