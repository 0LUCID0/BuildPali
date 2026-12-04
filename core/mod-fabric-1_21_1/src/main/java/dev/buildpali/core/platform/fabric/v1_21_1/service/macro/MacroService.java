package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.nio.file.Path;

/**
 * 매크로 녹화/재생 서비스
 * 플레이어가 입력한 명령어를 녹화하고 재생할 수 있습니다.
 */
public class MacroService {
    private static final MacroService INSTANCE = new MacroService();

    // playerId -> macroName -> List<command>
    private final Map<String, Map<String, List<String>>> playerMacros = new ConcurrentHashMap<>();

    // 현재 녹화 중인 플레이어 (playerId -> macroName)
    private final Map<String, String> recordingSessions = new ConcurrentHashMap<>();

    // 녹화 중인 명령어 버퍼 (playerId -> commands)
    private final Map<String, List<String>> recordingBuffers = new ConcurrentHashMap<>();

    // 전역 매크로 (admin 전용)
    private final Map<String, List<String>> globalMacros = new ConcurrentHashMap<>();
    private volatile Map<String, List<String>> presetMacros = Map.of();

    void setPresetMacros(Map<String, List<String>> macros) {
        presetMacros = Map.copyOf(macros);
    }

    private Path storagePath = null;

    private MacroService() {}

    public static MacroService getInstance() {
        return INSTANCE;
    }

    public void initStorage(Path file) {
        this.storagePath = file;
        MacroStorage.load(this.storagePath, this);
    }

    public void save() {
        if (this.storagePath != null) {
            MacroStorage.save(this.storagePath, this);
        }
    }

    /**
     * 매크로 녹화 시작
     */
    public boolean startRecording(String playerId, String macroName) {
        if (recordingSessions.containsKey(playerId)) {
            return false; // 이미 녹화 중
        }
        recordingSessions.put(playerId, macroName);
        recordingBuffers.put(playerId, new ArrayList<>());
        return true;
    }

    /**
     * 녹화 중인지 확인
     */
    public boolean isRecording(String playerId) {
        return recordingSessions.containsKey(playerId);
    }

    /**
     * 현재 녹화 중인 매크로 이름
     */
    public String getRecordingName(String playerId) {
        return recordingSessions.get(playerId);
    }

    /**
     * 명령어를 녹화 버퍼에 추가
     */
    public void recordCommand(String playerId, String command) {
        List<String> buffer = recordingBuffers.get(playerId);
        if (buffer != null) {
            String lower = command.toLowerCase(Locale.ROOT).trim();
            // Do not record macro management commands
            if (!lower.contains("macro stop") && !lower.contains("macro cancel") &&
                !lower.contains("macro record") && !lower.contains("macro play")) {
                buffer.add(command);
            }
        }
    }

    /**
     * 녹화 중지 및 저장
     * @return 저장된 명령어 수
     */
    public int stopRecording(String playerId) {
        String macroName = recordingSessions.remove(playerId);
        List<String> commands = recordingBuffers.remove(playerId);

        if (macroName == null || commands == null) {
            return -1;
        }

        playerMacros.computeIfAbsent(playerId, k -> new ConcurrentHashMap<>())
            .put(macroName, new ArrayList<>(commands));

        save();
        return commands.size();
    }

    /**
     * 녹화 취소
     */
    public void cancelRecording(String playerId) {
        recordingSessions.remove(playerId);
        recordingBuffers.remove(playerId);
    }

    /**
     * 매크로 가져오기
     */
    public List<String> getMacro(String playerId, String macroName) {
        // 플레이어 매크로 먼저 확인
        Map<String, List<String>> playerMacro = playerMacros.get(playerId);
        if (playerMacro != null && playerMacro.containsKey(macroName)) {
            return new ArrayList<>(playerMacro.get(macroName));
        }
        // 전역 매크로 확인
        List<String> global = globalMacros.get(macroName);
        if (global == null) global = presetMacros.get(macroName);
        if (global != null) {
            return new ArrayList<>(global);
        }
        return null;
    }

    /**
     * 매크로 목록 가져오기
     */
    public Set<String> listMacros(String playerId) {
        Set<String> result = new LinkedHashSet<>();
        Map<String, List<String>> playerMacro = playerMacros.get(playerId);
        if (playerMacro != null) {
            result.addAll(playerMacro.keySet());
        }
        // 전역 매크로도 표시 (접두사로 구분)
        for (String name : globalMacros.keySet()) {
            result.add("[G] " + name);
        }
        for (String name : presetMacros.keySet()) {
            result.add("[G] " + name);
        }
        return result;
    }

    /**
     * 매크로 삭제
     */
    public boolean deleteMacro(String playerId, String macroName) {
        Map<String, List<String>> playerMacro = playerMacros.get(playerId);
        if (playerMacro != null) {
            boolean removed = playerMacro.remove(macroName) != null;
            if (removed) save();
            return removed;
        }
        return false;
    }

    /**
     * 매크로 정보
     */
    public MacroInfo getMacroInfo(String playerId, String macroName) {
        List<String> commands = getMacro(playerId, macroName);
        if (commands == null) return null;

        boolean isGlobal = globalMacros.containsKey(macroName) || presetMacros.containsKey(macroName);
        return new MacroInfo(macroName, commands.size(), isGlobal, commands);
    }

    /**
     * 전역 매크로로 등록 (admin)
     */
    public void setGlobal(String macroName, List<String> commands) {
        globalMacros.put(macroName, new ArrayList<>(commands));
        save();
    }

    /**
     * 전역 매크로 해제
     */
    public boolean removeGlobal(String macroName) {
        boolean removed = globalMacros.remove(macroName) != null;
        if (removed) save();
        return removed;
    }

    public Map<String, Map<String, List<String>>> getAllPlayerMacros() {
        return Collections.unmodifiableMap(playerMacros);
    }

    public Map<String, List<String>> getAllGlobalMacros() {
        return Collections.unmodifiableMap(globalMacros);
    }

    public void loadPlayerMacros(Map<String, Map<String, List<String>>> loaded) {
        if (loaded == null) return;
        loaded.forEach((pid, map) -> {
            var inner = playerMacros.computeIfAbsent(pid, k -> new ConcurrentHashMap<>());
            map.forEach((name, cmds) -> inner.put(name, new ArrayList<>(cmds)));
        });
    }

    public void loadGlobalMacros(Map<String, List<String>> loaded) {
        if (loaded == null) return;
        loaded.forEach((name, cmds) -> globalMacros.put(name, new ArrayList<>(cmds)));
    }

    public record MacroInfo(String name, int commandCount, boolean isGlobal, List<String> commands) {}
}

