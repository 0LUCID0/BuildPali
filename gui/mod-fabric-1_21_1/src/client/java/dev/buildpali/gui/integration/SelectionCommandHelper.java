package dev.buildpali.gui.integration;

import dev.buildpali.core.logic.command.EditorOpLine;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostPreviewRenderer;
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

    /**
     * The gizmo's {@code move}, {@code stack} or {@code clone} of the selection's blocks; the entities go too when
     * "include entities" is on, as with a cut.
     */
    public static void sendCarry(String op, int amount, String dir) {
        String mode = EditorState.get().effectiveEntityMode();
        if (!"off".equals(mode)) {
            GuiEditorPackets.bpCommand(EditorOpLine.of(op, "", dir, "", amount, 1, null) + " entities=" + mode);
        } else {
            GuiEditorPackets.op(op, amount, dir);
        }
    }

    public static void sendWandCommand() {
        CommandContextHelper.sendCommand("tool give selection");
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
        SelectionGrabHandler.resetAllState();
        GhostPreviewRenderer.invalidateCache();
        EditorState.get().showToast(Text.translatable("gui.toast.sel.cleared").getString(), false);
    }

    public static void sendRegionSizeCommand() {
        CommandContextHelper.sendCommand("selection info");
    }

    public static void sendRegionCenterCommand() {
        sendRegionSizeCommand();
    }

    public static void sendSelModeCommand(String mode) {
        // chunk is the editor's box select snapping to chunks: the server's wand mode stays the box for it
        GuiEditorPackets.op("sel_mode", "", 1, "chunk".equals(mode) ? "cuboid" : mode, "");
        EditorState.get().selectionMode = mode;
        EditorState.get().showToast(Text.translatable("gui.toast.sel.mode", Text.translatable("gui.sel.mode." + mode)).getString(), false);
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
        CommandContextHelper.sendCommand("selection chunk tochunks=true");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.chunk").getString(), false);
    }

    public static void sendSelExpandVertCommand() {
        GuiEditorPackets.bpCommand("selection expand max");
        EditorState.get().showToast(Text.translatable("gui.toast.sel.expandvert").getString(), false);
    }

    public static void sendSelInsetCommand(int amount) {
        GuiEditorPackets.bpCommand("selection inset " + Math.max(1, amount));
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.inset", amount).getString(), false);
    }

    public static void sendSelOutsetCommand(int amount) {
        GuiEditorPackets.bpCommand("selection outset " + Math.max(1, amount));
        EditorState.get().showToast(GuiText.tr("gui.toast.sel.outset", amount).getString(), false);
    }

    public static void sendSelTrimCommand(String mask) {
        String m = mask == null || mask.isBlank() ? "existing()" : mask.trim();
        GuiEditorPackets.bpCommand("selection trim " + m);
        EditorState.get().showToast(Text.translatable("gui.toast.sel.trim").getString(), false);
    }

    public static void sendSelResizeCommand(boolean grow, String direction) {
        CommandContextHelper.sendCommand("selection " + (grow ? "expand" : "contract") + " 1 " + direction);
    }
}
