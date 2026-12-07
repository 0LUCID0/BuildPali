package dev.buildpali.core.logic.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.core.logic.edit.pattern.WorldEditPatterns;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Disk-backed unified preset pack repository reading/writing {@code config/buildpali/presets/*.json}
 * and tracking per-pack enable/disable state cleanly in {@code preset_state.json} (Java 8 compatible).
 */
public final class PresetPackManager {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-presets");
    private static final String STATE_FILE = "preset_state.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type SET_TYPE = new TypeToken<List<String>>() {}.getType();

    private Path presetsDir;
    private final Map<String, PresetPack> packs = new LinkedHashMap<>();
    private final Set<String> disabledPacks = new LinkedHashSet<>();

    public static final class ImportResult {
        public final boolean imported;
        public final boolean hasConflicts;
        public final List<String> conflicts;
        public final int entries;
        public final String fileName;

        public ImportResult(boolean imported, boolean hasConflicts, List<String> conflicts, int entries, String fileName) {
            this.imported = imported;
            this.hasConflicts = hasConflicts;
            this.conflicts = conflicts != null ? Collections.unmodifiableList(new ArrayList<>(conflicts)) : Collections.emptyList();
            this.entries = entries;
            this.fileName = fileName;
        }
    }

    public synchronized void loadDirectory(Path dir) {
        this.presetsDir = dir;
        this.packs.clear();
        this.disabledPacks.clear();
        if (dir == null) return;
        try {
            if (!Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            loadDisabledState();
            List<Path> jsonFiles = new ArrayList<>();
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.json")) {
                for (Path p : stream) {
                    if (Files.isRegularFile(p) && !STATE_FILE.equals(p.getFileName().toString())) {
                        jsonFiles.add(p);
                    }
                }
            }
            Collections.sort(jsonFiles);
            for (Path p : jsonFiles) {
                try {
                    String raw = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                    String baseName = stripExtension(p.getFileName().toString());
                    PresetPack pack = PresetPackCodec.decode(raw, baseName);
                    if (pack != null) {
                        String key = sanitizePackId(pack.getName());
                        if (key.isEmpty()) key = sanitizePackId(baseName);
                        pack.setName(key);
                        pack.setSourceFile(p.getFileName().toString());
                        migrateMasks(pack);
                        migratePatterns(pack);
                        packs.put(key, pack);
                    }
                } catch (Exception e) {
                    LOG.warn("Failed to load preset pack from {}", p, e);
                }
            }
        } catch (IOException e) {
            LOG.warn("Failed to scan preset packs directory {}", dir, e);
        }
    }

    public synchronized Path getPresetsDir() {
        return presetsDir;
    }

    public synchronized List<PresetPack> listPacks() {
        return new ArrayList<>(packs.values());
    }

    public synchronized PresetPack getPack(String name) {
        if (name == null) return null;
        return packs.get(sanitizePackId(name));
    }

    public synchronized boolean isEnabled(String name) {
        if (name == null) return false;
        String id = sanitizePackId(name);
        return packs.containsKey(id) && !disabledPacks.contains(id);
    }

    public synchronized boolean setEnabled(String name, boolean enabled) {
        String id = sanitizePackId(name);
        if (!packs.containsKey(id)) return false;
        if (enabled) {
            disabledPacks.remove(id);
        } else {
            disabledPacks.add(id);
        }
        saveDisabledState();
        return true;
    }

    public synchronized ImportResult importPack(PresetPack pack, boolean overwrite) {
        if (pack == null) {
            return new ImportResult(false, false, Collections.<String>emptyList(), 0, null);
        }
        String id = sanitizePackId(pack.getName());
        if (id.isEmpty()) id = "imported";
        if (STATE_FILE.equals(id + ".json")) {
            return new ImportResult(false, false, Collections.<String>emptyList(), 0, null);
        }
        pack.setName(id);
        migrateMasks(pack);
        migratePatterns(pack);

        List<String> conflicts = detectConflicts(pack, id);
        if (!conflicts.isEmpty() && !overwrite) {
            return new ImportResult(false, true, conflicts, 0, null);
        }

        String fileName = id + ".json";
        pack.setSourceFile(fileName);
        if (presetsDir != null) {
            try {
                if (!Files.exists(presetsDir)) Files.createDirectories(presetsDir);
                Path outFile = presetsDir.resolve(fileName);
                writeAtomic(outFile, PresetPackCodec.encode(pack));
            } catch (IOException e) {
                LOG.warn("Failed to write preset pack {}", fileName, e);
                return new ImportResult(false, false, Collections.<String>emptyList(), 0, null);
            }
        }
        packs.put(id, pack);
        disabledPacks.remove(id);
        saveDisabledState();
        return new ImportResult(true, false, Collections.<String>emptyList(), pack.totalEntries(), fileName);
    }

    /** Converts legacy mask entries in memory on load/import without overwriting the source file on disk. */
    private static void migrateMasks(PresetPack pack) {
        if (pack == null || pack.getMasks().isEmpty()) return;
        for (Map.Entry<String, String> entry : pack.getMasks().entrySet()) {
            String raw = entry.getValue();
            String migrated = WorldEditMasks.migrate(raw);
            if (migrated != null && !migrated.equals(raw)) {
                entry.setValue(migrated);
                LOG.info("Migrated legacy mask '{}' in preset pack '{}': '{}' -> '{}'",
                    entry.getKey(), pack.getName(), raw, migrated);
            }
        }
    }

    /** Converts legacy pattern entries in memory on load/import without overwriting the source file on disk. */
    private static void migratePatterns(PresetPack pack) {
        if (pack == null || pack.getPatterns().isEmpty()) return;
        for (Map.Entry<String, String> entry : pack.getPatterns().entrySet()) {
            String raw = entry.getValue();
            String migrated = WorldEditPatterns.migrate(raw);
            if (migrated != null && !migrated.equals(raw)) {
                entry.setValue(migrated);
                LOG.info("Migrated legacy pattern '{}' in preset pack '{}': '{}' -> '{}'",
                    entry.getKey(), pack.getName(), raw, migrated);
            }
        }
    }

    public synchronized boolean removePack(String name) {
        String id = sanitizePackId(name);
        PresetPack removed = packs.remove(id);
        if (removed == null) return false;
        disabledPacks.remove(id);
        saveDisabledState();
        if (presetsDir != null && removed.getSourceFile() != null && !removed.getSourceFile().isEmpty()) {
            try {
                Files.deleteIfExists(presetsDir.resolve(removed.getSourceFile()));
            } catch (IOException e) {
                LOG.warn("Failed to delete preset pack file {}", removed.getSourceFile(), e);
            }
        }
        return true;
    }

    public synchronized String resolvePatternOrMask(String name) {
        if (name == null || name.isEmpty()) return null;
        String key = name.toLowerCase(Locale.ROOT);
        String mask = allEnabledMasks().get(key);
        return mask != null ? mask : allEnabledPatterns().get(key);
    }

    public synchronized Map<String, String> allEnabledPatterns() {
        Map<String, String> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName())) {
                for (Map.Entry<String, String> e : pack.getPatterns().entrySet()) {
                    out.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
                }
            }
        }
        return out;
    }

    public synchronized Map<String, String> allEnabledMasks() {
        Map<String, String> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName())) {
                for (Map.Entry<String, String> e : pack.getMasks().entrySet()) {
                    out.put(e.getKey().toLowerCase(Locale.ROOT), e.getValue());
                }
            }
        }
        return out;
    }

    public synchronized Map<String, String> allEnabledAliases() {
        Map<String, String> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName())) {
                out.putAll(pack.getAliases());
            }
        }
        return out;
    }

    public synchronized Map<String, List<String>> allEnabledMacros() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName())) {
                for (Map.Entry<String, List<String>> e : pack.getMacros().entrySet()) {
                    out.put(e.getKey(), new ArrayList<>(e.getValue()));
                }
            }
        }
        return out;
    }

    public synchronized Map<String, Map<String, String>> allEnabledDeform() {
        Map<String, Map<String, String>> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName())) {
                out.putAll(pack.getDeform());
            }
        }
        return out;
    }

    private List<String> detectConflicts(PresetPack incoming, String id) {
        List<String> conflicts = new ArrayList<>();
        if (packs.containsKey(id)) {
            conflicts.add("pack:" + id);
        }
        for (PresetPack existing : packs.values()) {
            if (existing.getName().equals(id) || !isEnabled(existing.getName())) continue;
            collectOverlap(conflicts, "pattern", existing.getPatterns().keySet(), incoming.getPatterns().keySet());
            collectOverlap(conflicts, "mask", existing.getMasks().keySet(), incoming.getMasks().keySet());
            collectOverlap(conflicts, "alias", existing.getAliases().keySet(), incoming.getAliases().keySet());
        }
        return conflicts;
    }

    private static void collectOverlap(List<String> out, String kind, Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return;
        Map<String, String> lowerA = new TreeMap<>();
        for (String k : a) lowerA.put(k.toLowerCase(Locale.ROOT), k);
        for (String k : b) {
            if (lowerA.containsKey(k.toLowerCase(Locale.ROOT))) {
                out.add(kind + ":" + k);
            }
        }
    }

    private void loadDisabledState() {
        if (presetsDir == null) return;
        Path state = presetsDir.resolve(STATE_FILE);
        if (!Files.isRegularFile(state)) return;
        try {
            String raw = new String(Files.readAllBytes(state), StandardCharsets.UTF_8);
            List<String> list = GSON.fromJson(raw, SET_TYPE);
            if (list != null) {
                for (String s : list) {
                    if (s != null && !s.trim().isEmpty()) disabledPacks.add(sanitizePackId(s));
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not read preset_state.json", e);
        }
    }

    private void saveDisabledState() {
        if (presetsDir == null) return;
        try {
            if (!Files.exists(presetsDir)) Files.createDirectories(presetsDir);
            List<String> sorted = new ArrayList<>(disabledPacks);
            Collections.sort(sorted);
            writeAtomic(presetsDir.resolve(STATE_FILE), GSON.toJson(sorted));
        } catch (IOException e) {
            LOG.warn("Could not save preset_state.json", e);
        }
    }

    private static void writeAtomic(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.write(tmp, content.getBytes(StandardCharsets.UTF_8));
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public static String sanitizePackId(String raw) {
        if (raw == null) return "";
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(c);
            } else if (c == ' ' || c == '.') {
                sb.append('_');
            }
        }
        return sb.toString();
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }
}
