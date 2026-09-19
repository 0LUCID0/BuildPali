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
        EditorState.get().pushJob(net.minecraft.text.Text.translatable("gui.job.fill", block).getString());
        EditorState.get().showToast(net.minecraft.text.Text.translatable("gui.toast.fill", block).getString(), false);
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

    /** The #gradient pattern for {@code stops} along {@code axis} (x|y|z|radial, - to reverse). */
    public static String gradientPattern(String axis, java.util.List<String> stops, boolean dither) {
        StringBuilder list = new StringBuilder();
        for (String s : stops) {
            String id = CommandContextHelper.patternToken(s);
            if (id.isEmpty()) continue;
            if (list.length() > 0) list.append(',');
            list.append(id.startsWith("minecraft:") ? id.substring(10) : id);
        }
        String a = axis == null || axis.isBlank() ? "y" : axis.trim();
        return "#gradient[" + a + "][" + list + "]" + (dither ? "[dither]" : "");
    }

    /**
     * A gradient over the selection (Axiom's Gradient Painter): {@code fill} sets every block of
     * the box, otherwise only the blocks already there are repainted.
     */
    public static void sendGradientCommand(String axis, java.util.List<String> stops, boolean dither, boolean fill) {
        if (stops == null || stops.size() < 2) {
            EditorState.get().showToast(Text.translatable("gui.toast.gradient_too_few").getString(), true);
            return;
        }
        String pattern = gradientPattern(axis, stops, dither);
        if (pattern.length() > 256) {
            EditorState.get().showToast(Text.translatable("gui.toast.gradient_too_long").getString(), true);
            return;
        }
        if (fill) GuiEditorPackets.op("set", pattern);
        else GuiEditorPackets.op("replace", pattern, 1, "", "#existing");
        EditorState.get().showToast(GuiText.tr(fill ? "gui.toast.gradient_filled" : "gui.toast.gradient_painted",
            stops.size()).getString(), false);
    }

    /**
     * Scatter: {@code blocks} (weighted) laid on the selection's surface, only where the block
     * beneath is one of {@code surface} (blank: anywhere). The surface goes into the pattern
     * ({@code #mask[>surface][list]}), so no mask is left set for later edits.
     */
    public static void sendScatterCommand(java.util.List<String> blocks, java.util.List<Integer> weights, String surface) {
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < blocks.size(); i++) {
            String id = CommandContextHelper.patternToken(blocks.get(i));
            if (id.isEmpty()) continue;
            if (list.length() > 0) list.append(',');
            int w = weights != null && i < weights.size() ? Math.max(1, weights.get(i)) : 1;
            list.append(w).append('%').append(id.startsWith("minecraft:") ? id.substring(10) : id);
        }
        if (list.length() == 0) return;
        String under = CommandContextHelper.patternToken(surface);
        String pattern = under.isEmpty() ? list.toString() : "#mask[>" + under + "][" + list + "]";
        if (pattern.length() > 256) {
            EditorState.get().showToast(Text.translatable("gui.toast.pattern_too_long").getString(), true);
            return;
        }
        GuiEditorPackets.op("overlay", pattern);
        EditorState.get().showToast(GuiText.tr("gui.scatter_modal.status.applied", blocks.size()).getString(), false);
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
        GuiEditorPackets.bpCommand("edit outline " + CommandContextHelper.patternToken(block));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.outline", block).getString(), false);
    }

    public static void sendCenterCommand(String block) {
        GuiEditorPackets.bpCommand("edit center " + CommandContextHelper.patternToken(block));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.center", block).getString(), false);
    }

    public static void sendSwapCommand(String b1, String b2) {
        GuiEditorPackets.bpCommand("edit swap " + CommandContextHelper.patternToken(b1) + " " + CommandContextHelper.patternToken(b2));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.swap", b1, b2).getString(), false);
    }

    public static void sendRemapCommand(String from, String to) {
        if (from != null && from.contains(">")) {
            GuiEditorPackets.bpCommand("edit remap " + CommandContextHelper.patternToken(from));
            EditorState.get().showToast(Text.translatable("gui.toast.edit.remap", from.trim(), "").getString(), false);
            return;
        }
        GuiEditorPackets.bpCommand("edit remap " + CommandContextHelper.patternToken(from) + " " + CommandContextHelper.patternToken(to));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.remap", from, to).getString(), false);
    }

    /** Flora over the selection; {@code percent} of the surface (1-100, whole). */
    public static void sendFloraCommand(double percent) {
        int pct = (int) Math.max(1, Math.min(100, Math.round(percent)));
        GuiEditorPackets.bpCommand("edit flora " + pct);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.flora", pct).getString(), false);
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
        GuiEditorPackets.bpCommand("edit lay " + CommandContextHelper.patternToken(pattern));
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
        GuiEditorPackets.bpCommand("util removenear " + CommandContextHelper.patternToken(block) + " " + radius);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.removenear", block, radius).getString(), false);
    }

    public static void sendReplaceNearCommand(int radius, String from, String to) {
        sendReplaceNearCommand(radius, from, to, null);
    }

    /** WorldEdit's //replacenear: within {@code radius} of {@code center} (null: of the player). */
    public static void sendReplaceNearCommand(int radius, String from, String to, BlockPos center) {
        String at = center == null ? "" : " " + center.getX() + " " + center.getY() + " " + center.getZ();
        GuiEditorPackets.bpCommand("util replacenear " + radius + " " + CommandContextHelper.patternToken(from) + " " + CommandContextHelper.patternToken(to) + at);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.replacenear", from, to, radius).getString(), false);
    }
}
