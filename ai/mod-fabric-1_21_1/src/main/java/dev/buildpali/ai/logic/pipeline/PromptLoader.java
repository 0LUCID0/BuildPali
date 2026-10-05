package dev.buildpali.ai.logic.pipeline;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;


import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Runtime prompt loader fallback for Fabric AI module startup.
 *
 * <p>Kept in mod-fabric source set so PromptLoader is always resolvable in Loom dev runtime.
 */
public final class PromptLoader {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> OVERRIDES = new HashMap<>();
    private static volatile Path overrideDir = null;

    private PromptLoader() {
    }

    public static synchronized void overridePrompt(String moduleId, String text) {
        if (moduleId == null) {
            return;
        }
        if (text == null) {
            OVERRIDES.remove(moduleId);
        } else {
            OVERRIDES.put(moduleId, text);
        }
        CACHE.remove(moduleId);
    }

    public static synchronized void setOverrideDir(Path dir) {
        overrideDir = dir;
        CACHE.clear();
    }

    public static Path getOverrideDir() {
        return overrideDir;
    }

    public static synchronized void reload() {
        CACHE.clear();
    }

    public static String load(String moduleId, String defaultPrompt) {
        if (moduleId == null || moduleId.isEmpty()) {
            return defaultPrompt == null ? "" : defaultPrompt;
        }

        String overridden = OVERRIDES.get(moduleId);
        if (overridden != null) {
            return overridden;
        }

        String cached = CACHE.get(moduleId);
        if (cached != null) {
            return cached;
        }

        Path dir = overrideDir;
        if (dir != null) {
            try {
                Path file = dir.resolve(moduleId + ".md");
                if (Files.isRegularFile(file)) {
                    String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
                    CACHE.put(moduleId, text);
                    return text;
                }
            } catch (Exception failure) {
                LOG.debug("Prompt override not read", failure);
            }
        }

        String resourcePath = "/ai/prompts/" + moduleId + ".md";
        try (InputStream in = PromptLoader.class.getResourceAsStream(resourcePath)) {
            if (in != null) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line).append('\n');
                    }
                }
                String text = sb.toString();
                CACHE.put(moduleId, text);
                return text;
            }
        } catch (Exception failure) {
            LOG.debug("Bundled prompt not read", failure);
        }

        String fallback = defaultPrompt == null ? "" : defaultPrompt;
        CACHE.put(moduleId, fallback);
        return fallback;
    }

    public static List<String> listOverrides() {
        List<String> ids = new ArrayList<>();
        Path dir = overrideDir;
        if (dir == null || !Files.isDirectory(dir)) {
            return ids;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            stream.forEach(p -> {
                String name = p.getFileName().toString();
                if (name.endsWith(".md")) {
                    ids.add(name.substring(0, name.length() - 3));
                }
            });
        } catch (Exception failure) {
            LOG.debug("Prompt list not read", failure);
        }
        Collections.sort(ids);
        return ids;
    }
}

