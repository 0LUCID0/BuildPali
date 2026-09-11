package dev.buildpali.core.platform.fabric.v1_21_1.command;
import java.io.FileNotFoundException;
import java.nio.file.Files;


import dev.buildpali.api.clipboard.Clipboard;
import dev.buildpali.api.clipboard.ClipboardData;
import dev.buildpali.api.clipboard.ClipboardIO;
import dev.buildpali.api.clipboard.ClipboardMetadata;
import dev.buildpali.core.logic.clipboard.ClipboardIOImpl;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.io.InputStream;
import java.io.OutputStream;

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
            Files.createDirectories(schematicsDir);
            ClipboardIO io = new ClipboardIOImpl("schematic", "Schematic");
            schematicManager = new FileSchematicManagerAdapter(schematicsDir, io);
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
        private final ClipboardIO clipboardIO;

        FileSchematicManagerAdapter(Path schematicsDir, ClipboardIO clipboardIO) {
            this.schematicsDir = schematicsDir;
            this.clipboardIO = clipboardIO;
        }

        @Override
        public List<SchematicInfo> list() {
            try {
                return Files.list(schematicsDir)
                    .filter(p -> {
                        String n = p.toString();
                        return n.endsWith("." + clipboardIO.getFileExtension())
                            || n.endsWith(".schem") || n.endsWith(".schematic");
                    })
                    .map(p -> {
                        String name = p.getFileName().toString();
                        String size;
                        try {
                            long bytes = Files.size(p);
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
            return Files.exists(schematicsDir.resolve(name + "." + clipboardIO.getFileExtension()))
                || Files.exists(schematicsDir.resolve(name + ".schem"))
                || Files.exists(schematicsDir.resolve(name + ".schematic"));
        }

        @Override
        public void save(Clipboard clipboard, String name) throws Exception {
            Path file = schematicsDir.resolve(name + "." + clipboardIO.getFileExtension());
            Files.createDirectories(file.getParent());
            ClipboardData data = new SimpleClipboardData(name, clipboard);
            try (OutputStream out = Files.newOutputStream(file)) {
                clipboardIO.write(data, out);
            }
        }

        @Override
        public Clipboard load(String name) throws Exception {
            Path file = schematicsDir.resolve(name + "." + clipboardIO.getFileExtension());
            if (!Files.exists(file)) {
                file = schematicsDir.resolve(name + ".schem");
            }
            if (!Files.exists(file)) {
                file = schematicsDir.resolve(name + ".schematic");
            }
            if (!Files.exists(file)) {
                throw new FileNotFoundException("Schematic not found: " + name);
            }
            try (InputStream in = Files.newInputStream(file)) {
                return clipboardIO.read(in).getClipboard();
            }
        }

        @Override
        public boolean delete(String name) throws Exception {
            Path path = schematicsDir.resolve(name + "." + clipboardIO.getFileExtension());
            if (!Files.exists(path)) {
                path = schematicsDir.resolve(name + ".schem");
            }
            if (!Files.exists(path)) {
                path = schematicsDir.resolve(name + ".schematic");
            }
            if (Files.exists(path)) {
                Files.delete(path);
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

    private static final class SimpleClipboardData implements ClipboardData {
        private final String id;
        private final Clipboard clipboard;

        SimpleClipboardData(String id, Clipboard clipboard) {
            this.id = id;
            this.clipboard = clipboard;
        }

        @Override public String getId() { return id; }
        @Override public Clipboard getClipboard() { return clipboard; }
        @Override public ClipboardMetadata getMetadata() { return clipboard.getMetadata(); }
    }
}

