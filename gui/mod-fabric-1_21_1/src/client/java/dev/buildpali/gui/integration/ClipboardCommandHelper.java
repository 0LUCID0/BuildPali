package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.GhostBlockRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PastePreview;
import java.util.Locale;

/**
 * Helper for clipboard, history snapshot, and rollback/rerun operations.
 */
public final class ClipboardCommandHelper {

    private ClipboardCommandHelper() {}

    /** The left dock's choices of what a copy or a cut takes, as the command's options ("" with none). */
    public static String copyOptions(boolean cut) {
        EditorState state = EditorState.get();
        String entities = state.effectiveEntityMode();
        String mask = CommandContextHelper.patternToken(state.copyMask);
        String fill = cut ? CommandContextHelper.patternToken(state.cutFill) : "";
        return ("off".equals(entities) ? "" : " entities=" + entities)
            + (mask.isEmpty() ? "" : " mask=" + mask) + (fill.isEmpty() ? "" : " fill=" + fill);
    }

    private static void send(String op) {
        String options = copyOptions("cut".equals(op));
        if (options.isEmpty()) GuiEditorPackets.op(op);
        else GuiEditorPackets.bpCommand("clipboard " + op + options);
    }

    /** The copy every button and key sends. */
    public static void sendCopyCommandWithTracking() {
        EditorState f = EditorState.get();
        send("copy");
        if (f.selectionPos1 != null && f.selectionPos2 != null) {
            int w = Math.abs(f.selectionPos2.getX() - f.selectionPos1.getX()) + 1;
            int h = Math.abs(f.selectionPos2.getY() - f.selectionPos1.getY()) + 1;
            int d = Math.abs(f.selectionPos2.getZ() - f.selectionPos1.getZ()) + 1;
            f.setClipboard(w, h, d);
            f.showToast(Text.translatable("gui.toast.clip_copy_dim", w, h, d).getString(), false);
        } else {
            f.showToast(Text.translatable("gui.toast.clip_copy").getString(), false);
        }
    }

    /** The cut every button and key sends; it takes what a copy takes. */
    public static void sendCutCommand() {
        send("cut");
    }

    /** The server places the full copy, even when the ghost cannot show its landing. */
    public static boolean sendPasteCommand() {
        EditorState state = EditorState.get();
        BlockPos aim = state.clipboardPreviewActive ? GhostBlockRenderer.pasteAim() : null;
        if (aim == null) {
            state.showToast(Text.translatable(!state.clipboardPreviewActive ? "gui.toast.paste_empty"
                : "gui.toast.paste_no_target").getString(), true);
            return false;
        }
        GuiEditorPackets.pasteAt(aim, PastePreview.nextStamp(state));
        if (state.stampRandomRotate || state.stampRandomFlip)
            state.stampIndex++;
        state.showToast(Text.translatable("gui.toast.clip_paste").getString(), false);
        return true;
    }

    public static void sendRotateCommand(int degrees) {
        GuiEditorPackets.op("rotate", degrees);
        EditorState.get().showToast(Text.translatable("gui.toast.rotate", degrees).getString(), false);
    }

    public static void sendFlipCommand(String axis) {
        GuiEditorPackets.op("flip", "", 1, axis, "");
        EditorState.get().showToast(Text.translatable("gui.toast.flip", axis.toUpperCase(Locale.ROOT)).getString(), false);
    }

    public static void sendUndoCommand() {
        GuiEditorPackets.op("undo");
    }

    public static void sendRedoCommand() {
        GuiEditorPackets.op("redo");
    }

    public static void sendHistoryFindCommand(int radius, int minutes, BlockPos at) {
        CommandContextHelper.sendCommand("history find " + Math.max(1, minutes) + " " + Math.max(0, radius)
            + (at == null ? "" : " at=" + at.getX() + "," + at.getY() + "," + at.getZ()));
    }

    public static void sendHistoryRestoreCommand(boolean rerun, int minutes, int radius, BlockPos at) {
        var player = MinecraftClient.getInstance().player;
        if (player == null) return;
        String who = player.getGameProfile().getName();
        CommandContextHelper.sendCommand("history " + (rerun ? "rerun " : "rollback ") + who + " " + Math.max(1, minutes)
            + (at == null ? " inselection=true" : " " + Math.max(0, radius) + " at=" + at.getX() + "," + at.getY() + "," + at.getZ()));
    }

    public static void sendSnapshotCommand(String name) {
        String cmd = name == null || name.isBlank()
            ? "history snapshot save" : "history snapshot save " + CommandContextHelper.sanitizeCommandToken(name);
        CommandContextHelper.sendCommand(cmd);
        EditorState.get().showToast(Text.translatable("gui.toast.snap_save", name == null ? "default" : name).getString(), false);
    }

    public static void sendRestoreCommand(String name) {
        String cmd = name == null || name.isBlank()
            ? "history snapshot restore" : "history snapshot restore " + CommandContextHelper.sanitizeCommandToken(name);
        CommandContextHelper.sendCommand(cmd);
        EditorState.get().showToast(Text.translatable("gui.toast.snap_restore", name == null ? "latest" : name).getString(), false);
    }
}
