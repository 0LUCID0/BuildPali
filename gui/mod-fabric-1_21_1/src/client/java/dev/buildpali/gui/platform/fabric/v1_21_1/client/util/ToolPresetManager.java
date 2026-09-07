package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.CommandPresetStore;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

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

    public record Preset(
        String slot,
        String name,
        String description,
        String command,
        String block,
        int radius,
        String biome
    ) {}

    private static int lastUsedSlot = -1;

    private ToolPresetManager() {}

    /**
     * 슬롯 번호의 프리셋을 실행한다.
     * @param slot "1"~"9" 또는 프리셋 이름
     */
    public static void activatePreset(String slot) {
        int index = parseSlot(slot) - 1;
        MinecraftClient client = MinecraftClient.getInstance();
        CommandPresetStore.PresetData data = CommandPresetStore.load(client);
        if (index < 0 || index >= data.slotCount()) {
            notify("§c프리셋 슬롯 오류: " + slot);
            return;
        }
        String command = data.getSlotCommand(index);
        if (command == null || command.trim().isEmpty()) {
            notify("§c프리셋 명령이 비어있음: " + slot);
            return;
        }

        lastUsedSlot = index + 1;

        if (client == null || client.player == null
                || client.player.networkHandler == null) return;

        String normalized = command.startsWith("bp ") ? command : "bp " + command;
        client.player.networkHandler.sendChatCommand(normalized);
        EditorState.get().pushJob("프리셋: " + command);
        notify("§b⚡ §f프리셋 §b" + (index + 1) + ": §f" + data.getSlotName(index));

        data.setSelectedForm(data.getSlotBlock(index), data.getSlotRadius(index), data.getSlotBiome(index));
        CommandPresetStore.save(client, data.copy());
    }

    /** 현재 브러시/도형 설정을 새 프리셋으로 저장 */
    public static void saveCurrentTool(String slot, String name) {
        int index = parseSlot(slot) - 1;
        MinecraftClient client = MinecraftClient.getInstance();
        CommandPresetStore.PresetData data = CommandPresetStore.load(client);
        if (index < 0 || index >= data.slotCount()) {
            notify("§c프리셋 슬롯 오류: " + slot);
            return;
        }

        EditorState f = EditorState.get();
        String command = null;
        String block = data.getSelectedBlock();
        int radius = Math.max(1, data.getSelectedRadius());

        if (f.brushActive) {
            block = f.shapePreviewMaterial == null || f.shapePreviewMaterial.isBlank() ? block : f.shapePreviewMaterial;
            radius = Math.max(1, f.brushRadius);
            command = "brush " + f.brushType + " " + block + " " + radius;
        } else if (f.shapePreviewActive) {
            block = f.shapePreviewMaterial == null || f.shapePreviewMaterial.isBlank() ? block : f.shapePreviewMaterial;
            radius = Math.max(1, f.shapePreviewRadius);
            command = "shape " + f.shapePreviewType + " " + block + " " + radius;
        }

        if (command == null || command.isBlank()) {
            command = data.getSlotCommand(index);
        }
        if (command == null || command.isBlank()) {
            notify("§c저장할 명령이 없습니다");
            return;
        }

        String presetName = (name == null || name.isBlank()) ? "preset " + (index + 1) : name.trim();
        data.setSlot(index, presetName, command, block, radius, data.getSelectedBiome());
        CommandPresetStore.save(client, data.copy());
        notify("§a프리셋 §b" + (index + 1) + " §a저장됨: §f" + presetName);
    }

    public static List<Preset> getAllPresets() {
        List<Preset> all = new ArrayList<>();
        CommandPresetStore.PresetData data = CommandPresetStore.load(MinecraftClient.getInstance());
        for (int i = 0; i < data.slotCount(); i++) {
            all.add(new Preset(
                String.valueOf(i + 1),
                data.getSlotName(i),
                "명령: " + data.getSlotCommand(i),
                data.getSlotCommand(i),
                data.getSlotBlock(i),
                data.getSlotRadius(i),
                data.getSlotBiome(i)
            ));
        }
        return all;
    }

    public static Preset getPreset(String slot) {
        int index = parseSlot(slot) - 1;
        CommandPresetStore.PresetData data = CommandPresetStore.load(MinecraftClient.getInstance());
        if (index < 0 || index >= data.slotCount()) {
            return null;
        }
        return new Preset(
            String.valueOf(index + 1),
            data.getSlotName(index),
            "명령: " + data.getSlotCommand(index),
            data.getSlotCommand(index),
            data.getSlotBlock(index),
            data.getSlotRadius(index),
            data.getSlotBiome(index)
        );
    }

    public static int getLastUsedSlot() { return lastUsedSlot; }

    private static int parseSlot(String slot) {
        try { return Integer.parseInt(slot); } catch (NumberFormatException e) { return -1; }
    }

    private static void notify(String msg) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(Text.literal(msg), true);
    }
}

