package dev.buildpali.core.logic.schematic;

import dev.buildpali.api.clipboard.Clipboard;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Manages schematic files for players.
 * Handles saving, loading, listing, and deleting schematics.
 *
 * @deprecated 이 클래스는 3dio 모듈로 이동되었습니다.
 *             {@link dev.buildpali.io.logic.schematic.SchematicManager}를 사용하세요.
 *             이 클래스는 하위 호환성을 위해 유지되며, 향후 버전에서 제거될 예정입니다.
 */
@Deprecated
public class SchematicManager {

    private final Path schematicsDir;
    private final SchematicFormat.BlockFactory blockFactory;

    /**
     * @deprecated {@link dev.buildpali.io.logic.schematic.SchematicManager}를 사용하세요.
     */
    @Deprecated
    public SchematicManager(Path schematicsDir, SchematicFormat.BlockFactory blockFactory) {
        this.schematicsDir = schematicsDir;
        this.blockFactory = blockFactory;

        // Ensure directory exists
        try {
            Files.createDirectories(schematicsDir);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create schematics directory", e);
        }
    }

    /**
     * Save a clipboard to a schematic file
     */
    public void save(Clipboard clipboard, String name) throws IOException {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");
        SchematicFormat.save(clipboard, file);
    }

    /**
     * Load a clipboard from a schematic file
     */
    public Clipboard load(String name) throws IOException {
        String safeName = sanitizeName(name);
        Path file = schematicsDir.resolve(safeName + ".schem");

        if (!Files.exists(file)) {
            // Try without extension
            file = schematicsDir.resolve(safeName);
            if (!Files.exists(file)) {
                throw new IOException("Schematic not found: " + name);
            }
        }

        return SchematicFormat.load(file, blockFactory);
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
                      String name = fileName.replaceAll("\\.(schem|schematic)$", "");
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

    /**
     * Sanitize name to prevent directory traversal
     */
    private String sanitizeName(String name) {
        return name.replaceAll("[^a-zA-Z0-9_\\-.]", "_");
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

