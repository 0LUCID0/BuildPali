package dev.buildpali.core.logic.materials;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.lang.reflect.Type;


import dev.buildpali.api.materials.LegacyMappingStore;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Loads legacy mappings from classpath resources under `legacy-mappings/`.
 */
public class ClasspathLegacyMappingStore implements LegacyMappingStore {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-materials");
    @Override
    public Map<String, String> loadLegacyMappings() throws IOException {
        Map<String, String> out = new HashMap<>();
        InputStream indexStream = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream("legacy-mappings/index.txt");

        if (indexStream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(indexStream))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String name = line.trim();
                    if (name.isEmpty() || name.startsWith("#")) continue;
                    String resourcePath = "legacy-mappings/" + name;

                    InputStream is = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream(resourcePath);
                    if (is == null) {
                        LOG.warn("Legacy mapping resource not found: {}", resourcePath);
                        continue;
                    }

                    try (InputStreamReader r = new InputStreamReader(is)) {
                        Gson g = new Gson();
                        Type type = new TypeToken<Map<String, String>>() {}.getType();
                        Map<String, String> loaded = g.fromJson(r, type);
                        if (loaded != null) out.putAll(loaded);
                    } catch (Exception e) {
                        LOG.error("Failed to load legacy mapping resource {}", resourcePath, e);
                    }
                }
            }
        } else {
            // Fallback: try single legacy_1_7.json
            InputStream is = ClasspathLegacyMappingStore.class.getClassLoader().getResourceAsStream("legacy-mappings/legacy_1_7.json");
            if (is != null) {
                try (InputStreamReader r = new InputStreamReader(is)) {
                    Gson g = new Gson();
                    Type type = new TypeToken<Map<String, String>>() {}.getType();
                    Map<String, String> loaded = g.fromJson(r, type);
                    if (loaded != null) out.putAll(loaded);
                } catch (Exception e) {
                    LOG.error("Failed to load the fallback legacy mappings (legacy-mappings/legacy_1_7.json)", e);
                }
            } else {
                LOG.warn("No legacy mappings found (legacy-mappings/index.txt nor legacy_1_7.json)");
            }
        }

        if (out.isEmpty()) return Collections.emptyMap();
        return Collections.unmodifiableMap(out);
    }
}
