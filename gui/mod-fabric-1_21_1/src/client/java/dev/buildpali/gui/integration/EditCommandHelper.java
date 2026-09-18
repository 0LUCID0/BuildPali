package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;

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

    public static void sendOutlineCommand(String block) {
        GuiEditorPackets.bpCommand("edit outline " + CommandContextHelper.sanitizeCommandToken(block));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.outline", block).getString(), false);
    }

    public static void sendCenterCommand(String block) {
        GuiEditorPackets.bpCommand("edit center " + CommandContextHelper.sanitizeCommandToken(block));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.center", block).getString(), false);
    }

    public static void sendSwapCommand(String b1, String b2) {
        GuiEditorPackets.bpCommand("edit swap " + CommandContextHelper.sanitizeCommandToken(b1) + " " + CommandContextHelper.sanitizeCommandToken(b2));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.swap", b1, b2).getString(), false);
    }

    public static void sendRemapCommand(String from, String to) {
        if (from != null && from.contains(">")) {
            GuiEditorPackets.bpCommand("edit remap " + CommandContextHelper.sanitizeCommandToken(from));
            EditorState.get().showToast(Text.translatable("gui.toast.edit.remap", from.trim(), "").getString(), false);
            return;
        }
        GuiEditorPackets.bpCommand("edit remap " + CommandContextHelper.sanitizeCommandToken(from) + " " + CommandContextHelper.sanitizeCommandToken(to));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.remap", from, to).getString(), false);
    }

    public static void sendFloraCommand(double density) {
        GuiEditorPackets.bpCommand("edit flora " + density);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.flora", density).getString(), false);
    }

    public static void sendForestCommand(String treeType, double density) {
        GuiEditorPackets.bpCommand("edit forest " + CommandContextHelper.sanitizeCommandToken(treeType) + " " + density);
        EditorState.get().showToast(Text.translatable("gui.toast.edit.forest", treeType).getString(), false);
    }

    public static void sendGreenCommand() {
        GuiEditorPackets.bpCommand("edit green");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.green").getString(), false);
    }

    public static void sendSnowCommand() {
        GuiEditorPackets.bpCommand("edit snow");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.snow").getString(), false);
    }

    public static void sendThawCommand() {
        GuiEditorPackets.bpCommand("edit thaw");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.thaw").getString(), false);
    }

    public static void sendLayCommand(String pattern) {
        GuiEditorPackets.bpCommand("edit lay " + CommandContextHelper.sanitizeCommandToken(pattern));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.lay", pattern).getString(), false);
    }

    public static void sendFallCommand() {
        GuiEditorPackets.bpCommand("edit fall");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.fall").getString(), false);
    }

    public static void sendRegenCommand() {
        GuiEditorPackets.bpCommand("edit regen");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.regen").getString(), false);
    }

    public static void sendFixBlocksCommand() {
        GuiEditorPackets.bpCommand("edit fixblocks");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.fixblocks").getString(), false);
    }

    public static void sendRelightCommand() {
        GuiEditorPackets.bpCommand("edit light");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.light").getString(), false);
    }

    public static void sendSetLightCommand(String type, int level) {
        GuiEditorPackets.bpCommand("util set" + type + "light " + Math.clamp(level, 0, 15));
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.setlight", type, level).getString(), false);
    }

    public static void sendRemoveLightingCommand() {
        GuiEditorPackets.bpCommand("util removelighting");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.removelight").getString(), false);
    }

    public static void sendButcherCommand(int radius) {
        GuiEditorPackets.bpCommand("util butcher " + radius);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.butcher", radius).getString(), false);
    }

    public static void sendRemoveNearCommand(String block, int radius) {
        GuiEditorPackets.bpCommand("util removenear " + CommandContextHelper.sanitizeCommandToken(block) + " " + radius);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.removenear", block, radius).getString(), false);
    }

    public static void sendReplaceNearCommand(int radius, String from, String to) {
        GuiEditorPackets.bpCommand("util replacenear " + radius + " " + CommandContextHelper.sanitizeCommandToken(from) + " " + CommandContextHelper.sanitizeCommandToken(to));
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.replacenear", from, to, radius).getString(), false);
    }
}
