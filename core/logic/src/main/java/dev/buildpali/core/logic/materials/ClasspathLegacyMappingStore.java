package dev.buildpali.core.logic.materials;

import dev.buildpali.api.materials.LegacyMappingStore;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads legacy mappings from classpath resources under `legacy-mappings/`.
 *
 * It reads `legacy-mappings/index.txt` (one filename per line) and loads each
 * listed JSON (maps of "id:meta" -> "namespace:name"). If the index file is
 * missing, it falls back to `legacy-mappings/legacy_1_7.json` if present.
 */
public class ClasspathLegacyMappingStore implements LegacyMappingStore {
    @Override
    public Map<String, String> loadLegacyMappings() throws IOException {
        Map<String, String> out = new HashMap<>();
        // Try to read index file listing all mapping JSON files
        java.io.InputStream idxStream = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream("legacy-mappings/index.txt");
        if (idxStream != null) {
            try (InputStreamReader ir = new InputStreamReader(idxStream)) {
                java.io.BufferedReader br = new java.io.BufferedReader(ir);
                String line;
                while ((line = br.readLine()) != null) {
                    String name = line.trim();
                    if (name.isEmpty() || name.startsWith("#")) continue;
                    String resourcePath = "legacy-mappings/" + name;
                    try {
                        java.io.InputStream is = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream(resourcePath);
                        if (is == null) continue;
                        try (InputStreamReader r = new InputStreamReader(is)) {
                            com.google.gson.Gson g = new com.google.gson.Gson();
                            java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<String,String>>(){}.getType();
                            Map<String,String> loaded = g.fromJson(r, type);
                            if (loaded != null) out.putAll(loaded);
                        } finally {
                            try { if (is != null) is.close(); } catch (Throwable ignored) {}
                        }
                    } catch (Throwable ignored) {}
                }
            } finally {
                try { idxStream.close(); } catch (Throwable ignored) {}
            }
        } else {
            // Fallback: try single legacy_1_7.json
            java.io.InputStream is = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream("legacy-mappings/legacy_1_7.json");
            if (is != null) {
                try (InputStreamReader r = new InputStreamReader(is)) {
                    com.google.gson.Gson g = new com.google.gson.Gson();
                    java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<String,String>>(){}.getType();
                    Map<String,String> loaded = g.fromJson(r, type);
                    if (loaded != null) out.putAll(loaded);
                } finally {
                    try { if (is != null) is.close(); } catch (Throwable ignored) {}
                }
            }
        }

        if (out.isEmpty()) return Collections.emptyMap();
        return java.util.Collections.unmodifiableMap(out);
    }
}
