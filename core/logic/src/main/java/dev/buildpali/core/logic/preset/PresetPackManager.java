package dev.buildpali.core.logic.preset;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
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
import java.util.function.Predicate;

/**
 * Disk-backed unified preset pack repository reading/writing {@code config/buildpali/presets/*.json}
 * and tracking per-pack enable/disable state cleanly in {@code preset_state.json} (Java 8 compatible).
 */
public final class PresetPackManager {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-presets");
    private static final String STATE_FILE = "preset_state.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** {@code preset_state.json}: the packs someone switched off, and those switched on though they start off. */
    private static final class State {
        List<String> on = new ArrayList<>();
        List<String> off = new ArrayList<>();
    }

    private Path presetsDir;
    private final Map<String, PresetPack> packs = new LinkedHashMap<>();
    private final Set<String> disabledPacks = new LinkedHashSet<>();
    /** Packs switched on by hand: they stay on beside the mod they would start off with. */
    private final Set<String> chosenPacks = new LinkedHashSet<>();
    private Predicate<String> modLoaded = id -> false;
    /** Packs that come inside the mod; a file of the same name in the folder replaces one. */
    private final Map<String, PresetPack> builtIns = new LinkedHashMap<>();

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
        this.chosenPacks.clear();
        this.packs.putAll(builtIns);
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

    /** How to tell which mods are installed: a pack may start off beside one ({@link PresetPack#getOffWithMod}). */
    public synchronized void setModLoaded(Predicate<String> modLoaded) {
        this.modLoaded = modLoaded;
    }

    /** The installed mod that keeps this pack off because nobody has switched it on by hand; empty when none does. */
    public synchronized String offBecauseOf(String name) {
        PresetPack pack = getPack(name);
        if (pack == null || pack.getOffWithMod().isEmpty() || chosenPacks.contains(pack.getName())
                || disabledPacks.contains(pack.getName())) return "";
        return modLoaded.test(pack.getOffWithMod()) ? pack.getOffWithMod() : "";
    }

    /** Adds a pack that comes inside the mod, read from {@code resource} on the class path; false when it is missing. */
    public synchronized boolean addBuiltIn(ClassLoader loader, String resource) {
        try (java.io.InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) return false;
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            for (int n; (n = in.read(chunk)) > 0; ) buf.write(chunk, 0, n);
            String base = stripExtension(resource.substring(resource.lastIndexOf('/') + 1));
            PresetPack pack = PresetPackCodec.decode(new String(buf.toByteArray(), StandardCharsets.UTF_8), base);
            if (pack == null) return false;
            String id = sanitizePackId(pack.getName().isEmpty() ? base : pack.getName());
            pack.setName(id);
            pack.setSourceFile("");
            builtIns.put(id, pack);
            if (!packs.containsKey(id)) packs.put(id, pack);
            return true;
        } catch (IOException e) {
            LOG.warn("Failed to read built-in preset pack {}", resource, e);
            return false;
        }
    }

    /** True when {@code name} is the pack that comes inside the mod (no folder file replaces it): it can be disabled, not removed. */
    public synchronized boolean isBuiltIn(String name) {
        if (name == null) return false;
        String id = sanitizePackId(name);
        return builtIns.containsKey(id) && packs.get(id) == builtIns.get(id);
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
        return packs.containsKey(id) && !disabledPacks.contains(id) && offBecauseOf(id).isEmpty();
    }

    public synchronized boolean setEnabled(String name, boolean enabled) {
        String id = sanitizePackId(name);
        if (!packs.containsKey(id)) return false;
        if (enabled) {
            disabledPacks.remove(id);
            if (!packs.get(id).getOffWithMod().isEmpty()) chosenPacks.add(id);
        } else {
            disabledPacks.add(id);
            chosenPacks.remove(id);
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

    /** Converts legacy pattern entries in memory on load/import without overwriting the source file on disk. */
    public synchronized boolean removePack(String name) {
        String id = sanitizePackId(name);
        if (isBuiltIn(id)) return false;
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

    /** The enabled packs' aliases that also become top-level commands ({@code rootCommands}) or work only under /bp. */
    public synchronized Map<String, String> allEnabledAliases(boolean rootCommands) {
        Map<String, String> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName()) && pack.isRootCommands() == rootCommands) {
                out.putAll(pack.getAliases());
            }
        }
        return out;
    }

    /** The enabled packs' word aliases (word to the canonical word it stands for); a later pack wins a clash. */
    public synchronized Map<String, String> allEnabledWords() {
        Map<String, String> out = new LinkedHashMap<>();
        for (PresetPack pack : packs.values()) {
            if (isEnabled(pack.getName())) out.putAll(pack.getWords());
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
            State read = GSON.fromJson(raw, State.class);
            if (read != null) {
                addIds(disabledPacks, read.off);
                addIds(chosenPacks, read.on);
            }
        } catch (Exception e) {
            LOG.warn("Could not read preset_state.json", e);
        }
    }

    private static void addIds(Set<String> to, List<String> names) {
        if (names == null) return;
        for (String s : names) {
            if (s != null && !s.trim().isEmpty()) to.add(sanitizePackId(s));
        }
    }

    private void saveDisabledState() {
        if (presetsDir == null) return;
        try {
            if (!Files.exists(presetsDir)) Files.createDirectories(presetsDir);
            State state = new State();
            state.off.addAll(disabledPacks);
            state.on.addAll(chosenPacks);
            Collections.sort(state.off);
            Collections.sort(state.on);
            writeAtomic(presetsDir.resolve(STATE_FILE), GSON.toJson(state));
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
