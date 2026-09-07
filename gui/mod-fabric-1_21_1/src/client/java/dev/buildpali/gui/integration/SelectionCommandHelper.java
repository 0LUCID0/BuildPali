package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/**
 * Handles selection manipulation, coordinates, and boolean selection operations.
 */
public final class SelectionCommandHelper {

    private SelectionCommandHelper() {}

    public static void sendWandCommand() {
        CommandContextHelper.sendCommand("sel wand");
        EditorState.get().showToast("§f마법 지팡이 활성화", false);
        EditorState.get().activeTool = "wand";
    }

    public static void sendExpandCommand(int amount) {
        CommandContextHelper.sendCommand(String.format("sel expand %d", amount));
        EditorState.get().showToast("§f선택 영역 +§b" + amount + "§f 확대", false);
    }

    public static void sendContractCommand(int amount) {
        CommandContextHelper.sendCommand(String.format("sel contract %d", amount));
        EditorState.get().showToast("§f선택 영역 -§b" + amount + "§f 축소", false);
    }

    public static void sendClearSelectionCommand() {
        CommandContextHelper.sendCommand("sel clear");
        EditorState.get().clearSelection();
        EditorState.get().showToast("§f선택 영역 초기화", false);
    }

    public static void sendSelHPos1Command() {
        CommandContextHelper.sendCommand("sel hpos1");
        EditorState.get().showToast("§fHPos1 설정 (바라보는 블록)", false);
    }

    public static void sendSelHPos2Command() {
        CommandContextHelper.sendCommand("sel hpos2");
        EditorState.get().showToast("§fHPos2 설정 (바라보는 블록)", false);
    }

    public static void sendRegionSizeCommand() {
        CommandContextHelper.sendCommand("sel info");
    }

    public static void sendRegionCenterCommand() {
        CommandContextHelper.sendCommand("sel info");
    }

    public static void sendRegionPos1Command() {
        CommandContextHelper.sendCommand("sel pos1");
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            BlockPos pos = client.player.getBlockPos();
            EditorState.get().updatePos1(pos);
            EditorState.get().showToast("§fPos1 → " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), false);
        }
    }

    public static void sendRegionPos2Command() {
        CommandContextHelper.sendCommand("sel pos2");
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            BlockPos pos = client.player.getBlockPos();
            EditorState.get().updatePos2(pos);
            EditorState.get().showToast("§fPos2 → " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), false);
        }
    }

    public static void sendSelModeCommand(String mode) {
        CommandContextHelper.sendCommand("sel mode " + mode);
        EditorState.get().selectionMode = mode;
        EditorState.get().showToast("§b선택 모드: " + mode, false);
    }

    public static void sendSelUnionCommand() {
        CommandContextHelper.sendCommand("sel union");
        EditorState.get().showToast("§b선택 합집합 완료", false);
    }

    public static void sendSelIntersectCommand() {
        CommandContextHelper.sendCommand("sel intersect");
        EditorState.get().showToast("§b선택 교집합 완료", false);
    }

    public static void sendSelSubtractCommand() {
        CommandContextHelper.sendCommand("sel subtract");
        EditorState.get().showToast("§b선택 차집합 완료", false);
    }

    public static void sendSelChunkExpandCommand() {
        CommandContextHelper.sendCommand("sel chunk -s");
        EditorState.get().showToast("§b청크 경계로 선택 확장", false);
    }
}
