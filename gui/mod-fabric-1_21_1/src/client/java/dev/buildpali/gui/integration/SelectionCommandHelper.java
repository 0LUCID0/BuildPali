package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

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
        GuiEditorPackets.op("expand", Math.max(1, amount));
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.expand", amount).getString(), false);
    }

    public static void sendContractCommand(int amount) {
        GuiEditorPackets.op("contract", Math.max(1, amount));
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.contract", amount).getString(), false);
    }

    public static void sendClearSelectionCommand() {
        GuiEditorPackets.op("sel_clear");
        EditorState.get().clearSelection();
        EditorState.get().showToast(Text.translatable("gui.toast.sel.cleared").getString(), false);
    }

    public static void sendSelHPos1Command() {
        GuiEditorPackets.op("hpos1");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.hpos1").getString(), false);
    }

    public static void sendSelHPos2Command() {
        GuiEditorPackets.op("hpos2");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.hpos2").getString(), false);
    }

    public static void sendRegionSizeCommand() {
        CommandContextHelper.sendCommand("sel info");
    }

    public static void sendRegionCenterCommand() {
        CommandContextHelper.sendCommand("sel info");
    }

    public static void sendRegionPos1Command() {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            CommandContextHelper.sendCommand("sel pos1 " + target.getX() + " " + target.getY() + " " + target.getZ());
            EditorState.get().updatePos1(target);
            EditorState.get().showToast(GuiText.tr("gui.toast.sel.pos1", target.getX(), target.getY(), target.getZ()).getString(), false);
        } else {
            EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
        }
    }

    public static void sendRegionPos2Command() {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            CommandContextHelper.sendCommand("sel pos2 " + target.getX() + " " + target.getY() + " " + target.getZ());
            EditorState.get().updatePos2(target);
            EditorState.get().showToast(GuiText.tr("gui.toast.sel.pos2", target.getX(), target.getY(), target.getZ()).getString(), false);
        } else {
            EditorState.get().showToast(Text.translatable("gui.toast.sel.no_viewport_target").getString(), true);
        }
    }

    public static void sendSelModeCommand(String mode) {
        GuiEditorPackets.op("sel_mode", "", 1, mode, "");
        EditorState.get().selectionMode = mode;
        EditorState.get().showToast(Text.translatable("gui.toast.sel.mode", mode).getString(), false);
    }

    public static void sendSelUnionCommand() {
        GuiEditorPackets.op("sel_union");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.union").getString(), false);
    }

    public static void sendSelIntersectCommand() {
        GuiEditorPackets.op("sel_intersect");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.intersect").getString(), false);
    }

    public static void sendSelSubtractCommand() {
        GuiEditorPackets.op("sel_subtract");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.subtract").getString(), false);
    }

    public static void sendSelChunkExpandCommand() {
        CommandContextHelper.sendCommand("sel chunk -s");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.chunk").getString(), false);
    }

    public static void sendSelExpandVertCommand() {
        GuiEditorPackets.bpCommand("sel expandvert");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.expandvert").getString(), false);
    }

    public static void sendSelInsetCommand(int amount) {
        GuiEditorPackets.bpCommand("sel inset " + Math.max(1, amount));
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.inset", amount).getString(), false);
    }

    public static void sendSelOutsetCommand(int amount) {
        GuiEditorPackets.bpCommand("sel outset " + Math.max(1, amount));
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.outset", amount).getString(), false);
    }

    public static void sendSelShiftCommand(int amount, String direction) {
        GuiEditorPackets.op("sel_shift", "", amount, direction, "");
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.shift", amount, direction).getString(), false);
    }

    public static void sendSelTrimCommand(String mask) {
        String m = mask == null || mask.isBlank() ? "#existing" : mask.trim();
        GuiEditorPackets.bpCommand("sel trim " + m);
        EditorState.get().showToast(Text.translatable("gui.toast.sel.trim").getString(), false);
    }

    public static void sendSelResizeCommand(boolean grow, String direction) {
        CommandContextHelper.sendCommand("sel " + (grow ? "expand" : "contract") + " 1 " + direction);
    }
}
