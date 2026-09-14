package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.Text;import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import dev.buildpali.gui.integration.GuiEditorPackets;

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
        // No hardcoded default macros; users freely record and manage their own macros.
    }

    private MacroManager() {}

    // ── 녹화 ────────────────────────────────────────────

    public static void startRecording(String name) {
        recording = true;
        recordingName = name;
        currentRecording.clear();
        notify(Text.translatable("gui.macro.start", name).getString());
    }

    public static void stopRecording() {
        if (!recording) return;
        recording = false;
        if (!currentRecording.isEmpty()) {
            macros.put(recordingName,
                new MacroEntry(recordingName, new ArrayList<>(currentRecording),
                    Text.translatable("gui.macro.recorded_desc", currentRecording.size()).getString()));
            notify(Text.translatable("gui.macro.complete", recordingName, currentRecording.size()).getString());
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
            notify(Text.translatable("gui.macro.not_found", name).getString());
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        notify(Text.translatable("gui.macro.playing", name, macro.commands().size()).getString());

        // 각 명령 전송 (비동기 큐로 전송하면 더 좋지만 동기로 처리)
        for (String cmd : macro.commands()) {
            // straight to the packet, not CommandContextHelper.sendCommand: a replay mustn't record itself
            String bare = cmd.startsWith("bp ") ? cmd.substring(3) : cmd;
            try {
                GuiEditorPackets.bpCommand(bare);
                EditorState.get().pushJob(Text.translatable("gui.macro.job_prefix", cmd).getString());
            } catch (Exception e) {
                notify(Text.translatable("gui.macro.failed", cmd).getString());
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
        return macros.remove(name) != null;
    }

    private static void notify(String msg) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(Text.literal(msg), true);
    }
}


