package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Handles selection manipulation, coordinates, and boolean selection operations.
 */
public final class SelectionCommandHelper {

    private SelectionCommandHelper() {}

    public static void sendWandCommand() {
        CommandContextHelper.sendCommand("sel wand");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.wand").getString(), false);
        EditorState.get().activeTool = "wand";
    }

    public static void sendExpandCommand(int amount) {
        CommandContextHelper.sendCommand(String.format("sel expand %d", amount));
        EditorState.get().showToast(Text.translatable("gui.toast.sel.expand", amount).getString(), false);
    }

    public static void sendContractCommand(int amount) {
        CommandContextHelper.sendCommand(String.format("sel contract %d", amount));
        EditorState.get().showToast(Text.translatable("gui.toast.sel.contract", amount).getString(), false);
    }

    public static void sendClearSelectionCommand() {
        CommandContextHelper.sendCommand("sel clear");
        EditorState.get().clearSelection();
        EditorState.get().showToast(Text.translatable("gui.toast.sel.cleared").getString(), false);
    }

    public static void sendSelHPos1Command() {
        CommandContextHelper.sendCommand("sel hpos1");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.hpos1").getString(), false);
    }

    public static void sendSelHPos2Command() {
        CommandContextHelper.sendCommand("sel hpos2");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.hpos2").getString(), false);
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
            EditorState.get().showToast(Text.translatable("gui.toast.sel.pos1", pos.getX(), pos.getY(), pos.getZ()).getString(), false);
        }
    }

    public static void sendRegionPos2Command() {
        CommandContextHelper.sendCommand("sel pos2");
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            BlockPos pos = client.player.getBlockPos();
            EditorState.get().updatePos2(pos);
            EditorState.get().showToast(Text.translatable("gui.toast.sel.pos2", pos.getX(), pos.getY(), pos.getZ()).getString(), false);
        }
    }

    public static void sendSelModeCommand(String mode) {
        CommandContextHelper.sendCommand("sel mode " + mode);
        EditorState.get().selectionMode = mode;
        EditorState.get().showToast(Text.translatable("gui.toast.sel.mode", mode).getString(), false);
    }

    public static void sendSelUnionCommand() {
        CommandContextHelper.sendCommand("sel union");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.union").getString(), false);
    }

    public static void sendSelIntersectCommand() {
        CommandContextHelper.sendCommand("sel intersect");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.intersect").getString(), false);
    }

    public static void sendSelSubtractCommand() {
        CommandContextHelper.sendCommand("sel subtract");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.subtract").getString(), false);
    }

    public static void sendSelChunkExpandCommand() {
        CommandContextHelper.sendCommand("sel chunk -s");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.chunk").getString(), false);
    }
}
