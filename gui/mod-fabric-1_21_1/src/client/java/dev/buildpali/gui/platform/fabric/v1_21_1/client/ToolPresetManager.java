package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * : 도구 프리셋 관리자.
 *
 * <p>현재 도구 설정(브러시 타입/반경, 선택 타입 등)을 저장하고
 * 나중에 한 번에 불러올 수 있다. 1~9 숫자 키로 빠르게 전환 가능.</p>
 *
 * <h3>내장 프리셋</h3>
 * <ul>
 *   <li>1 — 부드럽게 브러시 (smooth r=5)</li>
 *   <li>2 — 침식 브러시 (erode r=4)</li>
 *   <li>3 — 도형 구 (sphere r=10)</li>
 *   <li>4 — 빠른 채우기 (fill stone)</li>
 *   <li>5 — 지우기 (fill air)</li>
 * </ul>
 */
public final class ToolPresetManager {

    public record Preset(String name, String description, List<String> commands) {}

    private static final Map<String, Preset> presets = new LinkedHashMap<>();
    private static int lastUsedSlot = -1;

    static {
        // 내장 프리셋 5개
        addPreset("1", "부드럽게",
            List.of("brush sphere stone 5", "brush smooth 5 0.5"),
            "구형 부드럽게 브러시 r=5");
        addPreset("2", "침식",
            List.of("brush erosion 4"),
            "침식 브러시 r=4");
        addPreset("3", "구체 도형",
            List.of("shape sphere stone 10"),
            "돌 구체 r=10 생성");
        addPreset("4", "채우기 (돌)",
            List.of("edit fill stone"),
            "선택 영역을 돌로 채우기");
        addPreset("5", "지우기",
            List.of("edit fill air"),
            "선택 영역 비우기");
    }

    private ToolPresetManager() {}

    private static void addPreset(String slot, String name, List<String> cmds, String desc) {
        presets.put(slot, new Preset(name, desc, new ArrayList<>(cmds)));
    }

    /**
     * 슬롯 번호의 프리셋을 실행한다.
     * @param slot "1"~"9" 또는 프리셋 이름
     */
    public static void activatePreset(String slot) {
        Preset p = presets.get(slot);
        if (p == null) {
            notify("§c프리셋 없음: " + slot);
            return;
        }
        lastUsedSlot = parseSlot(slot);

        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        notify("§b⚡ §f프리셋 §b" + slot + ": §f" + p.name());
        for (String cmd : p.commands()) {
            String normalized = cmd.startsWith("bp ") ? cmd : "bp " + cmd;
            client.player.networkHandler.sendChatCommand(normalized);
            EditorState.get().pushJob("프리셋: " + cmd);
        }
    }

    /** 현재 브러시/도형 설정을 새 프리셋으로 저장 */
    public static void saveCurrentTool(String slot, String name) {
        EditorState f = EditorState.get();
        List<String> cmds = new ArrayList<>();
        if (f.brushActive) {
            cmds.add("brush " + f.brushType + " " + f.shapePreviewMaterial + " " + f.brushRadius);
        } else if (f.shapePreviewActive) {
            cmds.add("shape " + f.shapePreviewType + " " + f.shapePreviewMaterial + " " + f.shapePreviewRadius);
        }
        if (!cmds.isEmpty()) {
            presets.put(slot, new Preset(name, "사용자 저장 프리셋", cmds));
            notify("§a프리셋 §b" + slot + " §a저장됨: §f" + name);
        }
    }

    public static List<Preset> getAllPresets() { return new ArrayList<>(presets.values()); }
    public static Preset getPreset(String slot) { return presets.get(slot); }
    public static int getLastUsedSlot() { return lastUsedSlot; }

    private static int parseSlot(String slot) {
        try { return Integer.parseInt(slot); } catch (NumberFormatException e) { return -1; }
    }

    private static void notify(String msg) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(net.minecraft.text.Text.literal(msg), true);
    }
}

