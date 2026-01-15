package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.clipboard.Clipboard;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

/**
 * Manages schematic storage state.
 * Independent from BuildPaliCommandRegistry.
 */
public final class SchematicManagerState {
    private SchematicManagerState() {}

    private static SchematicManagerAdapter schematicManager = new NoopSchematicManagerAdapter();

    /**
     * Initialize schematic manager with storage path.
     */
    public static void initSchematicManager(Path schematicsDir) {
        try {
            java.nio.file.Files.createDirectories(schematicsDir);
            schematicManager = new FileSchematicManagerAdapter(schematicsDir);
        } catch (Exception e) {
            schematicManager = new NoopSchematicManagerAdapter();
        }
    }

    public static void setSchematicManagerAdapter(SchematicManagerAdapter adapter) {
        schematicManager = adapter != null ? adapter : new NoopSchematicManagerAdapter();
    }

    public static SchematicManagerAdapter getSchematicManager() {
        return schematicManager;
    }

    // ========== Adapter Interface ==========

    public interface SchematicManagerAdapter {
        List<SchematicInfo> list();
        boolean exists(String name);
        void save(Clipboard clipboard, String name) throws Exception;
        Clipboard load(String name) throws Exception;
        boolean delete(String name) throws Exception;
    }

    // ========== SchematicInfo ==========

    public static class SchematicInfo {
        private final String name;
        private final String formattedSize;

        public SchematicInfo(String name, String formattedSize) {
            this.name = name;
            this.formattedSize = formattedSize;
        }

        public String getName() { return name; }
        public String getFormattedSize() { return formattedSize; }
    }

    // ========== No-op Adapter ==========

    private static class NoopSchematicManagerAdapter implements SchematicManagerAdapter {
        @Override
        public List<SchematicInfo> list() { return Collections.emptyList(); }
        @Override
        public boolean exists(String name) { return false; }
        @Override
        public void save(Clipboard clipboard, String name) {
            throw new UnsupportedOperationException("Schematic manager not initialized");
        }
        @Override
        public Clipboard load(String name) {
            throw new UnsupportedOperationException("Schematic manager not initialized");
        }
        @Override
        public boolean delete(String name) {
            throw new UnsupportedOperationException("Schematic manager not initialized");
        }
    }

    // ========== File-based Adapter ==========

    private static class FileSchematicManagerAdapter implements SchematicManagerAdapter {
        private final Path schematicsDir;

        FileSchematicManagerAdapter(Path schematicsDir) {
            this.schematicsDir = schematicsDir;
        }

        @Override
        public List<SchematicInfo> list() {
            try {
                return java.nio.file.Files.list(schematicsDir)
                    .filter(p -> p.toString().endsWith(".schem") || p.toString().endsWith(".schematic"))
                    .map(p -> {
                        String name = p.getFileName().toString();
                        String size;
                        try {
                            long bytes = java.nio.file.Files.size(p);
                            size = formatSize(bytes);
                        } catch (Exception e) {
                            size = "?";
                        }
                        return new SchematicInfo(name, size);
                    })
                    .toList();
            } catch (Exception e) {
                return Collections.emptyList();
            }
        }

        @Override
        public boolean exists(String name) {
            return java.nio.file.Files.exists(schematicsDir.resolve(name + ".schem")) ||
                   java.nio.file.Files.exists(schematicsDir.resolve(name + ".schematic"));
        }

        @Override
        public void save(Clipboard clipboard, String name) throws Exception {
            // TODO: Implement schematic saving
            throw new UnsupportedOperationException("Schematic saving not yet implemented");
        }

        @Override
        public Clipboard load(String name) throws Exception {
            // TODO: Implement schematic loading
            throw new UnsupportedOperationException("Schematic loading not yet implemented");
        }

        @Override
        public boolean delete(String name) throws Exception {
            Path path = schematicsDir.resolve(name + ".schem");
            if (!java.nio.file.Files.exists(path)) {
                path = schematicsDir.resolve(name + ".schematic");
            }
            if (java.nio.file.Files.exists(path)) {
                java.nio.file.Files.delete(path);
                return true;
            }
            return false;
        }

        private String formatSize(long bytes) {
            if (bytes < 1024) return bytes + "B";
            if (bytes < 1024 * 1024) return String.format("%.1fKB", bytes / 1024.0);
            return String.format("%.1fMB", bytes / (1024.0 * 1024.0));
        }
    }
}

