package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.color;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.MinecraftClient;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 커맨드 팔레트 MRU(Most Recently Used) 히스토리 저장소.
 *
 * <p>로컬 디스크({@code config/buildpali/palette_history.json})에 최대 8개의 최근 실행 명령을 영속화한다.
 * 동일 명령이 재실행되면 기존 항목을 제거하고 최상단에 재삽입한다 (LRU 방식).</p>
 */
public final class PaletteHistoryStore {

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-gui");

    private static final int MAX_SIZE = 8;
    private static final int MAX_PINNED = 10;
    private static final String FILE_NAME = "palette_history.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static class StoreData {
        List<String> recent = new ArrayList<>();
        List<String> pinned = new ArrayList<>();
    }

    /** 인덱스 0 = 가장 최근 */
    private static final List<String> history = new ArrayList<>();
    private static final List<String> pinned = new ArrayList<>();
    private static boolean loaded = false;

    private PaletteHistoryStore() {}

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        loadFromDisk();
    }

    /** 명령어를 MRU 히스토리에 추가한다. null/blank 입력은 무시. */
    public static synchronized void push(String command) {
        ensureLoaded();
        if (command == null || command.isBlank()) return;
        String trimmed = command.trim();
        history.remove(trimmed);
        history.add(0, trimmed);
        if (history.size() > MAX_SIZE) history.subList(MAX_SIZE, history.size()).clear();
        saveToDisk();
    }

    /** 즐겨찾기 핀 토글 (추가/제거). */
    public static synchronized boolean togglePin(String command) {
        ensureLoaded();
        if (command == null || command.isBlank()) return false;
        String trimmed = command.trim();
        if (pinned.contains(trimmed)) {
            pinned.remove(trimmed);
            saveToDisk();
            return false;
        } else {
            pinned.add(0, trimmed);
            if (pinned.size() > MAX_PINNED) pinned.subList(MAX_PINNED, pinned.size()).clear();
            saveToDisk();
            return true;
        }
    }

    /** 해당 명령어가 핀에 고정되어 있는지 확인. */
    public static synchronized boolean isPinned(String command) {
        ensureLoaded();
        if (command == null) return false;
        return pinned.contains(command.trim());
    }

    /** 고정된 즐겨찾기 목록 (읽기 전용). */
    public static synchronized List<String> getPinned() {
        ensureLoaded();
        return Collections.unmodifiableList(new ArrayList<>(pinned));
    }

    /** 최근 실행 명령 목록 (읽기 전용, 최신 순). */
    public static synchronized List<String> getRecent() {
        ensureLoaded();
        return Collections.unmodifiableList(new ArrayList<>(history));
    }

    /** 히스토리 전체 초기화. */
    public static synchronized void clear() {
        ensureLoaded();
        history.clear();
        saveToDisk();
    }

    // ── 디스크 입출력 ──────────────────────────────────────────────────────────

    private static Path getFilePath() {
        MinecraftClient client = MinecraftClient.getInstance();
        Path runDir = client != null && client.runDirectory != null
                ? client.runDirectory.toPath()
                : Path.of(".");
        return runDir.resolve("config").resolve("buildpali").resolve(FILE_NAME);
    }

    private static void loadFromDisk() {
        Path path = getFilePath();
        if (!Files.exists(path)) return;
        try (Reader reader = Files.newBufferedReader(path)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (element.isJsonObject()) {
                StoreData data = GSON.fromJson(element, StoreData.class);
                if (data != null) {
                    history.clear();
                    if (data.recent != null) {
                        for (String item : data.recent) {
                            if (item != null && !item.isBlank() && !history.contains(item.trim())) {
                                history.add(item.trim());
                                if (history.size() >= MAX_SIZE) break;
                            }
                        }
                    }
                    pinned.clear();
                    if (data.pinned != null) {
                        for (String item : data.pinned) {
                            if (item != null && !item.isBlank() && !pinned.contains(item.trim())) {
                                pinned.add(item.trim());
                                if (pinned.size() >= MAX_PINNED) break;
                            }
                        }
                    }
                }
            } else if (element.isJsonArray()) {
                Type listType = new TypeToken<ArrayList<String>>() {}.getType();
                List<String> loadedList = GSON.fromJson(element, listType);
                if (loadedList != null) {
                    history.clear();
                    for (String item : loadedList) {
                        if (item != null && !item.isBlank() && !history.contains(item.trim())) {
                            history.add(item.trim());
                            if (history.size() >= MAX_SIZE) break;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // non-fatal: memory fallback
        }
    }

    private static void saveToDisk() {
        Path path = getFilePath();
        try {
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            StoreData data = new StoreData();
            data.recent = history;
            data.pinned = pinned;
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(data, writer);
            }
        } catch (IOException failure) {
            LOG.warn("Could not save the palette history to {}", path, failure);
        }
    }

}
