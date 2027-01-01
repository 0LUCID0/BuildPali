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
 * 모듈 프롬프트 로딩.
 *
 * <p>우선순위(높→낮):
 * <ol>
 *   <li>런타임 in-memory override ({@link #overridePrompt(String, String)})</li>
 *   <li>외부 디렉토리(보통 {@code <world>/buildpali/ai/prompts/&lt;id&gt;.md})</li>
 *   <li>클래스패스 리소스 {@code /ai/prompts/&lt;id&gt;.md}</li>
 *   <li>모듈이 제공한 기본 프롬프트</li>
 * </ol>
 */
public final class PromptLoader {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("buildpali-ai");

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> OVERRIDES = new ConcurrentHashMap<>();
    private static volatile Path overrideDir = null;

    private PromptLoader() {}

    /** 사용자/관리자가 런타임에 프롬프트를 덮어쓸 때 사용. */
    public static synchronized void overridePrompt(String moduleId, String text) {
        if (moduleId == null) return;
        if (text == null) {
            OVERRIDES.remove(moduleId);
        } else {
            OVERRIDES.put(moduleId, text);
        }
        CACHE.remove(moduleId);
    }

    /**
     * 사용자 오버라이드 디렉토리 설정. 보통 {@code <world>/buildpali/ai/prompts/}.
     * null/존재하지 않으면 무시.
     */
    public static synchronized void setOverrideDir(Path dir) {
        overrideDir = dir;
        CACHE.clear();
    }

    public static Path getOverrideDir() {
        return overrideDir;
    }

    /** 캐시 비우기(핫리로드). */
    public static synchronized void reload() {
        CACHE.clear();
    }

    /**
     * @param moduleId        파일명 (확장자 제외)
     * @param defaultPrompt   리소스/외부 파일이 모두 없을 때 fallback
     */
    public static String load(String moduleId, String defaultPrompt) {
        if (moduleId == null || moduleId.isEmpty()) return defaultPrompt == null ? "" : defaultPrompt;
        String overridden = OVERRIDES.get(moduleId);
        if (overridden != null) return overridden;
        String cached = CACHE.get(moduleId);
        if (cached != null) return cached;

        // 1) 외부 디렉토리 우선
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

        // 2) 클래스패스 리소스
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

        // 3) 인라인 fallback
        String fallback = defaultPrompt == null ? "" : defaultPrompt;
        CACHE.put(moduleId, fallback);
        return fallback;
    }

    /** 외부 오버라이드 파일이 존재하는 모듈 ID 집합 반환(있는 것만). */
    public static List<String> listOverrides() {
        List<String> ids = new ArrayList<>();
        Path dir = overrideDir;
        if (dir == null || !Files.isDirectory(dir)) return ids;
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


