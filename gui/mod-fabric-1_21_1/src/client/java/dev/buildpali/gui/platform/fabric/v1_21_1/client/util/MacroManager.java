package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 명령 매크로 시스템.
 *
 * <h3>기능</h3>
 * <ul>
 *   <li>명령 시퀀스 녹화 (record/stop)</li>
 *   <li>녹화된 매크로 재생 (play)</li>
 *   <li>매크로 저장/불러오기 (이름 기반)</li>
 *   <li>내장 매크로 (build_prep, terrain_quick 등)</li>
 * </ul>
 *
 * <h3>OwoMacroScreen에서 사용</h3>
 * <pre>{@code
 * MacroManager.startRecording("my_macro");
 * // 명령들 실행...
 * MacroManager.stopRecording();
 * MacroManager.playMacro("my_macro");
 * }</pre>
 */
public final class MacroManager {

    public record MacroEntry(String name, List<String> commands, String description) {}

    private static final Map<String, MacroEntry> macros = new LinkedHashMap<>();
    private static boolean recording = false;
    private static String recordingName = "";
    private static final List<String> currentRecording = new ArrayList<>();

    static {
        // ── 내장 매크로 ────────────────────────────────
        addBuiltin("지형_준비",
            List.of("sel wand", "edit smooth 2", "edit naturalize"),
            "선택 영역 지형 준비 (smooth + naturalize)");
        addBuiltin("건물_기초",
            List.of("edit set stone", "edit walls stone_bricks", "edit hollow 1"),
            "빈 석재 건물 틀 만들기");
        addBuiltin("브러시_빠른",
            List.of("brush sphere stone 5", "brush apply"),
            "구형 브러시 즉시 적용");
        addBuiltin("AI_건물",
            List.of("ai status", "ai plan start build a medieval tower", "ai plan next"),
            "AI 중세 탑 건축 시작");
        addBuiltin("선택_초기화",
            List.of("sel clear", "edit unmask"),
            "선택 + 마스크 초기화");
    }

    private MacroManager() {}

    private static void addBuiltin(String name, List<String> cmds, String desc) {
        macros.put(name, new MacroEntry(name, new ArrayList<>(cmds), desc));
    }

    // ── 녹화 ────────────────────────────────────────────

    public static void startRecording(String name) {
        recording = true;
        recordingName = name;
        currentRecording.clear();
        notify("§c● §f녹화 시작: " + name + " §8(명령 실행 후 stopRecording())");
    }

    public static void stopRecording() {
        if (!recording) return;
        recording = false;
        if (!currentRecording.isEmpty()) {
            macros.put(recordingName,
                new MacroEntry(recordingName, new ArrayList<>(currentRecording),
                    "녹화됨 (" + currentRecording.size() + "개 명령)"));
            notify("§a■ §f녹화 완료: §b" + recordingName +
                " §8(" + currentRecording.size() + "개)");
        }
        currentRecording.clear();
    }

    /** 명령 전송 시 녹화 중이면 기록 */
    public static void onCommandSent(String command) {
        if (recording && command != null && !command.isBlank()) {
            currentRecording.add(command.trim());
        }
    }

    // ── 재생 ────────────────────────────────────────────

    public static void playMacro(String name) {
        MacroEntry macro = macros.get(name);
        if (macro == null) {
            notify("§c매크로를 찾을 수 없음: " + name);
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        notify("§a▶ §f매크로 재생: §b" + name +
            " §8(" + macro.commands().size() + "개 명령)");

        // 각 명령 전송 (비동기 큐로 전송하면 더 좋지만 동기로 처리)
        for (String cmd : macro.commands()) {
            String normalized = cmd.startsWith("bp ") ? cmd : "bp " + cmd;
            try {
                client.player.networkHandler.sendChatCommand(normalized);
                EditorState.get().pushJob("매크로: " + cmd);
            } catch (Exception e) {
                notify("§c명령 실패: " + cmd);
            }
        }
    }

    // ── 상태 조회 ────────────────────────────────────────

    public static boolean isRecording() { return recording; }
    public static String getRecordingName() { return recordingName; }

    public static List<MacroEntry> getAllMacros() {
        return new ArrayList<>(macros.values());
    }

    public static boolean deleteMacro(String name) {
        // 내장 매크로는 삭제 불가
        if (List.of("지형_준비","건물_기초","브러시_빠른","AI_건물","선택_초기화").contains(name))
            return false;
        return macros.remove(name) != null;
    }

    private static void notify(String msg) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(net.minecraft.text.Text.literal(msg), true);
    }
}


