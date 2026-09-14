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
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.clipboard.ClipboardImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import java.util.Map;
import dev.buildpali.core.platform.fabric.v1_21_1.io.SpongeSchematicReader;
import dev.buildpali.core.platform.fabric.v1_21_1.io.SpongeSchematicWriter;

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

    // ---- share codes (Axiom's Clipboard Installation): a blueprint as text, to copy and paste

    /** "bpschem1:&lt;name&gt;:&lt;base64 of the gzipped blueprint&gt;". */
    public static final String CODE_PREFIX = "bpschem1:";
    private static final java.util.regex.Pattern CODE =
        java.util.regex.Pattern.compile("^bpschem1:([A-Za-z0-9_-]{1,48}):([A-Za-z0-9+/=]+)$");
    /** Most bytes a code may unpack to: a code is small, but gzip could make it a bomb. */
    private static final int MAX_UNPACKED = 16 << 20;

    /** A blueprint's name as a code allows it: letters, digits, '_' and '-', at most 48. */
    public static String codeName(String name) {
        String n = name == null ? "" : name.replaceAll("[^A-Za-z0-9_-]+", "_");
        if (n.isEmpty()) n = "blueprint";
        return n.length() > 48 ? n.substring(0, 48) : n;
    }

    public static String encodeCode(Clipboard clipboard, String name) throws java.io.IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        try (java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(bytes)) {
            new ClipboardIOImpl("schematic", "Schematic").write(new SimpleClipboardData(codeName(name), clipboard), gz);
        }
        return CODE_PREFIX + codeName(name) + ":" + java.util.Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    /** A code's name and blueprint. */
    public record Decoded(String name, Clipboard clipboard) {}

    /** @throws IllegalArgumentException when {@code code} isn't a BuildPali blueprint code */
    public static Decoded decodeCode(String code) throws java.io.IOException {
        java.util.regex.Matcher m = CODE.matcher(code == null ? "" : code.trim());
        if (!m.matches()) throw new IllegalArgumentException("not a BuildPali blueprint code");
        byte[] zipped = java.util.Base64.getDecoder().decode(m.group(2));
        byte[] raw;
        try (java.util.zip.GZIPInputStream gz = new java.util.zip.GZIPInputStream(new java.io.ByteArrayInputStream(zipped))) {
            raw = gz.readNBytes(MAX_UNPACKED + 1);
        }
        if (raw.length > MAX_UNPACKED) throw new IllegalArgumentException("the blueprint code unpacks too big");
        Clipboard clipboard = new ClipboardIOImpl("schematic", "Schematic").read(new java.io.ByteArrayInputStream(raw)).getClipboard();
        return new Decoded(m.group(1), clipboard);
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

        /**
         * Moves {@code name} (in BuildPali's folder) into {@code folder} ("" or "/": the top).
         *
         * @return its new name, as the library lists it
         */
        default String move(String name, String folder) throws Exception {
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
                // subfolders are the browser's folders; names are paths with '/' ("castles/tower.bpschem")
                try (java.util.stream.Stream<Path> files = Files.walk(dir, MAX_FOLDER_DEPTH + 1)) {
                    files.filter(Files::isRegularFile).filter(this::isSchematicFile).forEach(p -> {
                        String name = dir.relativize(p).toString().replace('\\', '/');
                        if (!isListable(name)) return;        // hidden folders, odd names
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

        /** How deep blueprint folders may nest ("a/b/c/name" is depth 3). */
        private static final int MAX_FOLDER_DEPTH = 8;

        /**
         * Names arrive from clients (browser packets, command arguments), so they
         * must stay inside the folder: '/'-separated segments ("castles/tower"),
         * none empty, none starting with '.', no backslash or ':', at most
         * {@link #MAX_FOLDER_DEPTH} folders deep.
         */
        private static String checkName(String name) {
            String n = name == null ? "" : name.trim();
            if (n.isEmpty() || n.length() > 200 || n.contains("\\") || n.contains(":")) {
                throw new IllegalArgumentException("Invalid schematic name: " + name);
            }
            String[] segments = n.split("/", -1);
            if (segments.length > MAX_FOLDER_DEPTH + 1) {
                throw new IllegalArgumentException("Schematic folders nest too deep: " + name);
            }
            for (String seg : segments) {
                if (seg.isEmpty() || seg.startsWith(".") || seg.length() > 64) {
                    throw new IllegalArgumentException("Invalid schematic name: " + name);
                }
            }
            return n;
        }

        private static boolean isListable(String name) {
            try {
                checkName(name);
                return true;
            } catch (IllegalArgumentException e) {
                return false;
            }
        }

        /** {@code dir.resolve(name)}, refused if it would land outside {@code dir}. */
        private static Path inside(Path dir, String name) {
            Path base = dir.toAbsolutePath().normalize();
            Path p = base.resolve(name).normalize();
            if (!p.startsWith(base)) throw new IllegalArgumentException("Schematic name leaves the folder: " + name);
            return p;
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
                Path exact = inside(dir, n);
                if (isSchematicFile(exact) && Files.isRegularFile(exact)) return exact;
                for (String ext : extensions()) {
                    Path f = inside(dir, n + ext);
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
            // "castles/tower" saves into the castles folder, creating it
            Path file = inside(schematicsDir, n + "." + clipboardIO.getFileExtension());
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
            if (n.endsWith(".schem")) {
                // WorldEdit / FAWE / Axiom interchange format.
                return SpongeSchematicReader.read(file);
            }
            if (n.endsWith(".schematic")) {
                try {
                    return SpongeSchematicReader.read(file);
                } catch (Exception e) {
                    // Fall back to LegacySchematicFormat
                    try {
                        Class<?> legClass = Class.forName("dev.buildpali.io.logic.schematic.LegacySchematicFormat");
                        java.lang.reflect.Method loadMethod = legClass.getMethod("load", Path.class);
                        Object loadResult = loadMethod.invoke(null, file);
                        java.lang.reflect.Field blocksField = loadResult.getClass().getField("blocks");
                        @SuppressWarnings("unchecked")
                        Map<BlockPos3i, String> blocks = (Map<BlockPos3i, String>) blocksField.get(loadResult);
                        ClipboardImpl cb = new ClipboardImpl(new ClipboardIOImpl.ClipboardMetadataImpl());
                        for (Map.Entry<BlockPos3i, String> entry : blocks.entrySet()) {
                            cb.set(entry.getKey(), new FabricBlockImpl(entry.getValue()), null);
                        }
                        return cb;
                    } catch (Exception ignored) {
                        throw e;
                    }
                }
            }
            try (InputStream in = Files.newInputStream(file)) {
                return clipboardIO.read(in).getClipboard();
            }
        }

        @Override
        public String move(String name, String folder) throws Exception {
            // Only BuildPali's own folder, and never over another file: a move can't lose anything
            String n = checkName(name);
            Path from = null;
            Path exact = inside(schematicsDir, n);
            if (isSchematicFile(exact) && Files.isRegularFile(exact)) from = exact;
            for (String ext : extensions()) {
                if (from != null) break;
                Path f = inside(schematicsDir, n + ext);
                if (Files.isRegularFile(f)) from = f;
            }
            if (from == null) throw new FileNotFoundException("Schematic not found: " + name);
            String dir = folder == null ? "" : folder.trim().replaceAll("^/+|/+$", "");
            Path targetDir = dir.isEmpty() ? schematicsDir.toAbsolutePath().normalize() : inside(schematicsDir, checkName(dir));
            Path to = targetDir.resolve(from.getFileName().toString()).normalize();
            if (!to.startsWith(schematicsDir.toAbsolutePath().normalize())) throw new IllegalArgumentException("Leaves the folder: " + folder);
            if (Files.exists(to)) throw new java.nio.file.FileAlreadyExistsException(schematicsDir.relativize(to).toString());
            Files.createDirectories(targetDir);
            Files.move(from, to);
            return schematicsDir.toAbsolutePath().normalize().relativize(to).toString().replace('\\', '/');
        }

        @Override
        public boolean delete(String name) throws Exception {
            // Only BuildPali's own folder: files in WorldEdit's folder belong to
            // WorldEdit and are never deleted from here.
            String n = checkName(name);
            Path exact = inside(schematicsDir, n);
            if (isSchematicFile(exact) && Files.isRegularFile(exact)) {
                Files.delete(exact);
                return true;
            }
            for (String ext : extensions()) {
                Path f = inside(schematicsDir, n + ext);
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
            Path file = inside(dir, n + ".schem");
            Files.createDirectories(file.getParent());
            if (!overwrite && Files.exists(file)) {
                throw new java.nio.file.FileAlreadyExistsException(n + ".schem (add -f to replace it)");
            }
            SpongeSchematicWriter.write(clipboard, file);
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

