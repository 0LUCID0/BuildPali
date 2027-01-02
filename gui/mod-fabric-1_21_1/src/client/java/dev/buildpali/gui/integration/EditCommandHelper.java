package dev.buildpali.gui.integration;

import dev.buildpali.core.logic.edit.mask.MaskParser;
import dev.buildpali.core.logic.edit.mask.WorldEditMasks;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import java.util.List;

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
        EditorState.get().pushJob(Text.translatable("gui.job.fill", block).getString());
        EditorState.get().showToast(Text.translatable("gui.toast.fill", block).getString(), false);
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

    public static void sendSmoothCommand(int iterations) {
        GuiEditorPackets.op("smooth", Math.max(1, iterations));
    }

    public static void sendDeformCommand(String expr) {
        GuiEditorPackets.op("deform", expr);
    }

    /** The native {@code gradient(...)} pattern for {@code stops} along {@code axis} (x|y|z|radial, - to reverse). */
    public static String gradientPattern(String axis, List<String> stops, boolean dither) {
        StringBuilder list = new StringBuilder();
        for (String s : stops) {
            String id = CommandContextHelper.patternToken(s);
            if (id.isEmpty()) continue;
            if (list.length() > 0) list.append(',');
            list.append(id.startsWith("minecraft:") ? id.substring(10) : id);
        }
        String a = axis == null || axis.isBlank() ? "y" : axis.trim();
        return "gradient(" + a + "," + list + (dither ? ",dither=blue" : "") + ")";
    }

    /**
     * A gradient over the selection (Axiom's Gradient Painter): {@code fill} sets every block of
     * the box, otherwise only the blocks already there are repainted.
     */
    public static boolean sendGradientCommand(String axis, List<String> stops, boolean dither, boolean fill) {
        if (stops == null || stops.size() < 2) {
            EditorState.get().showToast(Text.translatable("gui.toast.gradient_too_few").getString(), true);
            return false;
        }
        String pattern = gradientPattern(axis, stops, dither);
        if (pattern.length() > 256) {
            EditorState.get().showToast(Text.translatable("gui.toast.gradient_too_long").getString(), true);
            return false;
        }
        if (fill) GuiEditorPackets.op("set", pattern);
        else GuiEditorPackets.op("replace", pattern, 1, "", "notair()");
        EditorState.get().showToast(GuiText.tr(fill ? "gui.toast.gradient_filled" : "gui.toast.gradient_painted",
            stops.size()).getString(), false);
        return true;
    }

    /** {@code blocks} as one pattern, each with its share: {@code weight(3,poppy),dandelion}; blank ones are left out. */
    public static String weightedPattern(List<String> blocks, List<Integer> weights) {
        StringBuilder list = new StringBuilder();
        for (int i = 0; i < blocks.size(); i++) {
            String id = CommandContextHelper.patternToken(blocks.get(i));
            if (id.isEmpty()) continue;
            if (list.length() > 0) list.append(',');
            String shortId = id.startsWith("minecraft:") ? id.substring(10) : id;
            int w = weights != null && i < weights.size() ? Math.max(1, weights.get(i)) : 1;
            if (w == 1) list.append(shortId);
            else list.append("weight(").append(w).append(',').append(shortId).append(')');
        }
        return list.toString();
    }

    /**
     * Scatter: {@code blocks} (weighted) laid on the selection's surface, only where the block
     * beneath is one of {@code surface} (blank: anywhere). The surface goes into the pattern
     * ({@code if(above(surface),list)}), so no mask is left set for later edits.
     */
    public static boolean sendScatterCommand(List<String> blocks, List<Integer> weights, String surface) {
        String list = weightedPattern(blocks, weights);
        if (list.isEmpty()) return false;
        String under = CommandContextHelper.patternToken(surface);
        String wrapped = MaskParser.splitTop(list, ',', false).size() > 1 ? "(" + list + ")" : list;
        String pattern = under.isEmpty() ? list : "if(above(" + WorldEditMasks.convert(under) + ")," + wrapped + ")";
        if (pattern.length() > 256) {
            EditorState.get().showToast(Text.translatable("gui.toast.pattern_too_long").getString(), true);
            return false;
        }
        GuiEditorPackets.op("overlay", pattern);
        EditorState.get().showToast(GuiText.tr("gui.scatter_modal.status.applied", blocks.size()).getString(), false);
        return true;
    }

    public static void sendSetCommand(String pattern) {
        GuiEditorPackets.op("set", pattern);
    }

    // both send /bp mask set: the one mask every edit of yours goes through; none clears it
    public static void sendMaskCommand(String expr) {
        String e = expr == null ? "" : expr.trim();
        CommandContextHelper.sendCommand(e.isEmpty() || e.equals("none") ? "mask set none" : "mask set " + e);
    }

    public static void sendMaskClearCommand() {
        CommandContextHelper.sendCommand("mask set none");
    }

    public static void sendGlobalMaskCommand(String expr) {
        String e = expr == null ? "" : expr.trim();
        CommandContextHelper.sendCommand(e.isEmpty() || e.equals("none") ? "mask set none" : "mask set " + e);
    }

    public static void sendRegionCountCommand(String block) {
        GuiEditorPackets.op("count", block);
    }

    public static void sendRegionDistrCommand() {
        GuiEditorPackets.op("distr");
    }

    public static void sendRegionDistrDetailedCommand() {
        CommandContextHelper.sendCommand("selection distribution -d");   // one line per block state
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

    /** Writes the front of the sign at {@code target} (null: refused with a message). */
    public static void sendSignTextUpdateCommand(BlockPos target, String l1, String l2, String l3, String l4) {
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
        GuiEditorPackets.bpCommand("edit faces " + CommandContextHelper.patternToken(block));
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
            GuiEditorPackets.bpCommand("edit remap material " + CommandContextHelper.patternToken(from));
            EditorState.get().showToast(Text.translatable("gui.toast.edit.remap", from.trim(), "").getString(), false);
            return;
        }
        GuiEditorPackets.bpCommand("edit remap material " + CommandContextHelper.patternToken(from) + " " + CommandContextHelper.patternToken(to));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.remap", from, to).getString(), false);
    }

    /** Flora over the selection; {@code percent} of the surface (1-100, whole). */
    public static void sendFloraCommand(double percent) {
        int pct = (int) Math.max(1, Math.min(100, Math.round(percent)));
        GuiEditorPackets.bpCommand("edit flora " + CommandContextHelper.ratio(pct));
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.flora", pct).getString(), false);
    }

    /** Trees over the selection's ground, tried on {@code percent} of its columns. */
    public static void sendForestCommand(String treeType, double percent) {
        GuiEditorPackets.bpCommand("edit forest " + CommandContextHelper.sanitizeCommandToken(treeType) + " " + CommandContextHelper.ratio(percent));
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
        GuiEditorPackets.bpCommand("edit surface " + CommandContextHelper.patternToken(pattern));
        EditorState.get().showToast(Text.translatable("gui.toast.edit.surface", pattern).getString(), false);
    }

    public static void sendFallCommand() {
        GuiEditorPackets.bpCommand("edit fall");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.fall").getString(), false);
    }

    public static void sendRegenCommand() {
        GuiEditorPackets.bpCommand("edit regenerate");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.regen").getString(), false);
    }

    public static void sendFixBlocksCommand() {
        GuiEditorPackets.bpCommand("edit update");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.fixblocks").getString(), false);
    }

    public static void sendRelightCommand() {
        GuiEditorPackets.bpCommand("edit light relight");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.light").getString(), false);
    }

    public static void sendSetLightCommand(String type, int level) {
        String sub = "sky".equalsIgnoreCase(type) ? "sky" : "block";
        GuiEditorPackets.bpCommand("edit light " + sub + " " + Math.clamp(level, 0, 15));
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.setlight", type, level).getString(), false);
    }

    public static void sendRemoveLightingCommand() {
        GuiEditorPackets.bpCommand("edit light clear");
        EditorState.get().showToast(Text.translatable("gui.toast.edit.removelight").getString(), false);
    }

    public static void sendRemoveMobsCommand(int radius) {
        GuiEditorPackets.bpCommand("near remove mobs " + radius);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.removemobs", radius).getString(), false);
    }

    public static void sendRemoveNearCommand(String block, int radius) {
        GuiEditorPackets.bpCommand("near remove block " + CommandContextHelper.patternToken(block) + " " + radius);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.removenear", block, radius).getString(), false);
    }

    public static void sendReplaceNearCommand(int radius, String from, String to) {
        sendReplaceNearCommand(radius, from, to, null);
    }

    /** WorldEdit's //replacenear: within {@code radius} of {@code center} (null: of the player). */
    public static void sendReplaceNearCommand(int radius, String from, String to, BlockPos center) {
        String at = center == null ? "" : " at=" + center.getX() + "," + center.getY() + "," + center.getZ();
        GuiEditorPackets.bpCommand("near replace " + CommandContextHelper.patternToken(from) + " " + CommandContextHelper.patternToken(to) + " " + radius + at);
        EditorState.get().showToast(GuiText.tr("gui.toast.edit.replacenear", from, to, radius).getString(), false);
    }
}
