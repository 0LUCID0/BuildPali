package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * Whole-selection edit operations. The editor GUI is AXIOM-style: these apply to
 * the player's current selection via the {@code editor_action} C2S packet
 * ({@link GuiEditorPackets#op}), not chat commands. Mask/mode/target-block
 * helpers below stay as commands (they set editor state or hit one block).
 */
public final class EditCommandHelper {

    private EditCommandHelper() {}

    public static void sendFillCommand(String block) {
        GuiEditorPackets.op("set", block);
        EditorState.get().pushJob("Fill: " + block);
        EditorState.get().showToast("§fFill: §b" + block, false);
    }

    public static void sendReplaceCommand(String from, String to) {
        GuiEditorPackets.op("replace", to, 1, "", from);
    }

    public static void sendOverlayCommand(String block) {
        GuiEditorPackets.op("overlay", block);
    }

    public static void sendNaturalizeCommand() {
        GuiEditorPackets.op("naturalize");
    }

    public static void sendHollowCommand(int thickness) {
        GuiEditorPackets.op("hollow", Math.max(1, thickness));
    }

    public static void sendWallsCommand(String block) {
        GuiEditorPackets.op("walls", block);
    }

    public static void sendFacesCommand(String block) {
        GuiEditorPackets.op("faces", block);
    }

    public static void sendStackCommand(int count, String direction) {
        GuiEditorPackets.op("stack", Math.max(1, count), direction);
    }

    public static void sendMoveCommand(int amount, String direction) {
        GuiEditorPackets.op("move", Math.max(1, amount), direction);
    }

    public static void sendSmoothCommand(int iterations) {
        GuiEditorPackets.op("smooth", Math.max(1, iterations));
    }

    public static void sendDeformCommand(String expr) {
        GuiEditorPackets.op("deform", expr);
    }

    public static void sendSetCommand(String pattern) {
        GuiEditorPackets.op("set", pattern);
    }

    // masks live under /bp util (there is no /bp edit mask, unmask or gmask); no argument clears
    public static void sendMaskCommand(String expr) {
        String e = expr == null ? "" : expr.trim();
        CommandContextHelper.sendCommand(e.isEmpty() || e.equals("none") ? "util mask" : "util mask " + e);
    }

    public static void sendMaskClearCommand() {
        CommandContextHelper.sendCommand("util mask");
    }

    public static void sendGlobalMaskCommand(String expr) {
        String e = expr == null ? "" : expr.trim();
        CommandContextHelper.sendCommand(e.isEmpty() || e.equals("none") ? "util gmask" : "util gmask " + e);
    }

    public static void sendPatternSetCommand(String pattern) {
        GuiEditorPackets.op("set", pattern);
    }

    public static void sendRegionCountCommand(String block) {
        GuiEditorPackets.op("count", block);
    }

    public static void sendRegionDistrCommand() {
        GuiEditorPackets.op("distr");
    }

    public static void sendRegionDistrDetailedCommand() {
        CommandContextHelper.sendCommand("util distr -d");   // one line per block state
    }

    // flip_state and sign were /bp edit subcommands that never existed: packets now, and
    // the server writes through an edit session, so both undo
    public static void sendQuickStateFlipCommand(String property) {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            GuiEditorPackets.stateFlip(target, property);
            EditorState.get().showToast(Text.translatable("gui.toast.edit.flip_state", property).getString(), false);
        } else {
            EditorState.get().showToast(Text.translatable("gui.toast.edit.no_target_block").getString(), true);
        }
    }

    public static void sendSignTextUpdateCommand(String l1, String l2, String l3, String l4) {
        BlockPos target = CommandContextHelper.getCrosshairTarget();
        if (target != null) {
            StringBuilder lines = new StringBuilder();
            for (String l : new String[]{l1, l2, l3, l4}) {
                String t = l == null ? "" : l.replace('\n', ' ');
                if (lines.length() > 0) lines.append('\n');
                lines.append(t.length() > 60 ? t.substring(0, 60) : t);   // four fit the 256-char field
            }
            GuiEditorPackets.signText(target, lines.toString());
            EditorState.get().showToast(Text.translatable("gui.toast.edit.sign_synced").getString(), false);
        } else {
            EditorState.get().showToast(Text.translatable("gui.toast.edit.no_target_sign").getString(), true);
        }
    }
}
