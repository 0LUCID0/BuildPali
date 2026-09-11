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

        /**
         * Writes {@code clipboard} as a Sponge .schem into WorldEdit's schematics folder,
         * where "//schem load name" finds it. The one deliberate write to that folder.
         *
         * @param overwrite replace an existing file (WorldEdit's "-f"); otherwise refuse
         * @return the file written
         */
        default Path exportForWorldEdit(Clipboard clipboard, String name, boolean overwrite) throws Exception {
            throw new UnsupportedOperationException("Schematic manager not initialized");
        }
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

        /**
         * WorldEdit's schematic folder, surfaced read-only so a user's existing
         * WorldEdit library shows up in the blueprint browser. BuildPali never
         * deletes files there, and writes only on an explicit export.
         */
        private Path worldEditDir() {
            Path configDir = schematicsDir.getParent() != null ? schematicsDir.getParent().getParent() : null;
            return configDir == null ? null : configDir.resolve("worldedit").resolve("schematics");
        }

        private boolean isSchematicFile(Path p) {
            String n = p.getFileName().toString();
            return n.endsWith("." + clipboardIO.getFileExtension())
                || n.endsWith(".schem") || n.endsWith(".schematic");
        }

        @Override
        public List<SchematicInfo> list() {
            List<SchematicInfo> out = new java.util.ArrayList<>();
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (Path dir : new Path[]{schematicsDir, worldEditDir()}) {
                if (dir == null || !Files.isDirectory(dir)) continue;
                try (java.util.stream.Stream<Path> files = Files.list(dir)) {
                    files.filter(this::isSchematicFile).forEach(p -> {
                        String name = p.getFileName().toString();
                        if (!seen.add(name)) return;          // BuildPali's own copy wins
                        String size;
                        try {
                            size = formatSize(Files.size(p));
                        } catch (Exception e) {
                            size = "?";
                        }
                        out.add(new SchematicInfo(name, size));
                    });
                } catch (Exception ignored) { }
            }
            return out;
        }

        private String[] extensions() {
            return new String[]{"." + clipboardIO.getFileExtension(), ".schem", ".schematic"};
        }

        /**
         * Names arrive from clients (browser packets, command arguments), so they
         * must stay a plain file name inside the folder — no separators, no "..".
         */
        private static String checkName(String name) {
            String n = name == null ? "" : name.trim();
            if (n.isEmpty() || n.length() > 128 || n.contains("/") || n.contains("\\")
                    || n.contains("..") || n.contains(":") || n.startsWith(".")) {
                throw new IllegalArgumentException("Invalid schematic name: " + name);
            }
            return n;
        }

        /**
         * The file for {@code name} — an exact file name as the browser lists it
         * ("house.bpschem"), or a bare name ("house") tried with each extension.
         * BuildPali's folder first, then WorldEdit's.
         */
        private Path resolve(String name) {
            String n = checkName(name);
            for (Path dir : new Path[]{schematicsDir, worldEditDir()}) {
                if (dir == null) continue;
                Path exact = dir.resolve(n);
                if (isSchematicFile(exact) && Files.isRegularFile(exact)) return exact;
                for (String ext : extensions()) {
                    Path f = dir.resolve(n + ext);
                    if (Files.isRegularFile(f)) return f;
                }
            }
            return null;
        }

        @Override
        public boolean exists(String name) {
            return resolve(name) != null;
        }

        @Override
        public void save(Clipboard clipboard, String name) throws Exception {
            String n = checkName(name).replaceAll("\\s+", "_");   // list entries are space-separated
            for (String ext : extensions()) {
                if (n.endsWith(ext)) n = n.substring(0, n.length() - ext.length());
            }
            checkName(n);
            Path file = schematicsDir.resolve(n + "." + clipboardIO.getFileExtension());
            Files.createDirectories(file.getParent());
            ClipboardData data = new SimpleClipboardData(name, clipboard);
            try (OutputStream out = Files.newOutputStream(file)) {
                clipboardIO.write(data, out);
            }
        }

        @Override
        public Clipboard load(String name) throws Exception {
            Path file = resolve(name);
            if (file == null) {
                throw new FileNotFoundException("Schematic not found: " + name);
            }
            String n = file.getFileName().toString();
            if (n.endsWith(".schem") || n.endsWith(".schematic")) {
                // WorldEdit / FAWE / Axiom interchange format.
                return dev.buildpali.core.platform.fabric.v1_21_1.io.SpongeSchematicReader.read(file);
            }
            try (InputStream in = Files.newInputStream(file)) {
                return clipboardIO.read(in).getClipboard();
            }
        }

        @Override
        public boolean delete(String name) throws Exception {
            // Only BuildPali's own folder: files in WorldEdit's folder belong to
            // WorldEdit and are never deleted from here.
            String n = checkName(name);
            Path exact = schematicsDir.resolve(n);
            if (isSchematicFile(exact) && Files.isRegularFile(exact)) {
                Files.delete(exact);
                return true;
            }
            for (String ext : extensions()) {
                Path f = schematicsDir.resolve(n + ext);
                if (Files.isRegularFile(f)) {
                    Files.delete(f);
                    return true;
                }
            }
            return false;
        }

        @Override
        public Path exportForWorldEdit(Clipboard clipboard, String name, boolean overwrite) throws Exception {
            Path dir = worldEditDir();
            if (dir == null) throw new java.io.IOException("No WorldEdit schematics folder");
            String n = checkName(name).replaceAll("\\s+", "_");
            if (n.endsWith(".schem")) n = n.substring(0, n.length() - ".schem".length());
            checkName(n);
            Files.createDirectories(dir);
            Path file = dir.resolve(n + ".schem");
            if (!overwrite && Files.exists(file)) {
                throw new java.nio.file.FileAlreadyExistsException(n + ".schem (add -f to replace it)");
            }
            dev.buildpali.core.platform.fabric.v1_21_1.io.SpongeSchematicWriter.write(clipboard, file);
            return file;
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

