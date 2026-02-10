package dev.buildpali.core.logic.materials;

import dev.buildpali.api.materials.LegacyMappingStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads legacy mappings from classpath resources under `legacy-mappings/`.
 */
public class ClasspathLegacyMappingStore implements LegacyMappingStore {
    @Override
    public Map<String, String> loadLegacyMappings() throws IOException {
        Map<String, String> out = new HashMap<>();
        InputStream indexStream = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream("legacy-mappings/index.txt");

        if (indexStream != null) {
            try (java.io.BufferedReader reader = new java.io.BufferedReader(new InputStreamReader(indexStream))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String name = line.trim();
                    if (name.isEmpty() || name.startsWith("#")) continue;
                    String resourcePath = "legacy-mappings/" + name;

                    java.io.InputStream is = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream(resourcePath);
                    if (is == null) {
                        System.err.println("Resource not found: " + resourcePath);
                        continue;
                    }

                    try (InputStreamReader r = new InputStreamReader(is)) {
                        com.google.gson.Gson g = new com.google.gson.Gson();
                        java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<String, String>>() {}.getType();
                        Map<String, String> loaded = g.fromJson(r, type);
                        if (loaded != null) out.putAll(loaded);
                    } catch (Exception e) {
                        System.err.println("Failed to load resource: " + resourcePath);
                        e.printStackTrace();
                    }
                }
            }
        } else {
            // Fallback: try single legacy_1_7.json
            java.io.InputStream is = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream("legacy-mappings/legacy_1_7.json");
            if (is != null) {
                try (InputStreamReader r = new InputStreamReader(is)) {
                    com.google.gson.Gson g = new com.google.gson.Gson();
                    java.lang.reflect.Type type = new com.google.gson.reflect.TypeToken<java.util.Map<String, String>>() {}.getType();
                    Map<String, String> loaded = g.fromJson(r, type);
                    if (loaded != null) out.putAll(loaded);
                } catch (Exception e) {
                    System.err.println("Failed to load fallback resource: legacy-mappings/legacy_1_7.json");
                    e.printStackTrace();
                }
            } else {
                System.err.println("Fallback resource not found: legacy-mappings/legacy_1_7.json");
            }
        }

        if (out.isEmpty()) return Collections.emptyMap();
        return java.util.Collections.unmodifiableMap(out);
    }
}
