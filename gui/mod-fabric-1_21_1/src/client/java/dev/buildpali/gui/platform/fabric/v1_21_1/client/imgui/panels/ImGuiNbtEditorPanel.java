package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.EntityGizmoController;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import imgui.ImGui;
import imgui.type.ImString;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Renders the Entity NBT and Block Entity (sign lines + pretty-printed SNBT) editor windows.
 */
final class ImGuiNbtEditorPanel {

    private ImString nbtEditInput = new ImString("", 1024);
    private BlockPos blockEntityPos;
    private String signShown;
    private NbtViewStore.View nbtShown;
    /** The target whose NBT was asked for and has not come yet. */
    private String nbtAsked;

    private ImString signLine1 = new ImString("", 60);
    private ImString signLine2 = new ImString("", 60);
    private ImString signLine3 = new ImString("", 60);
    private ImString signLine4 = new ImString("", 60);
    private boolean blockEntitySnbtOpen = false;

    private void ensureFields() {
        if (signLine1 == null) signLine1 = new ImString("", 60);
        if (signLine2 == null) signLine2 = new ImString("", 60);
        if (signLine3 == null) signLine3 = new ImString("", 60);
        if (signLine4 == null) signLine4 = new ImString("", 60);
    }

    String signLine1Text() {
        ensureFields();
        return signLine1.get();
    }

    String nbtText() {
        return nbtEditInput.get();
    }

    /** The window edits the block it was opened on, wherever the pointer goes after that. */
    void openBlockEntity(BlockHitResult hit) {
        blockEntityPos = hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos().toImmutable() : null;
        signShown = null;
        nbtAsked = null;
    }

    /** The picked entity's data as text; everything with a box of its own is in the entity panel. */
    void drawEntityEditor() {
        var selected = EntityGizmoController.getSelectedEntity();
        drawNbtEditor(selected == null ? null : "entity:" + selected.getUuid());
    }

    void drawBlockEntityEditor(EditorState st) {
        ensureFields();
        var world = MinecraftClient.getInstance().world;
        var be = world == null || blockEntityPos == null ? null : world.getBlockEntity(blockEntityPos);
        if (be == null) {
            ImGuiWidgets.note(tr("gui.block_entity.none"));
            return;
        }
        String target = "block:" + blockEntityPos.getX() + "," + blockEntityPos.getY() + "," + blockEntityPos.getZ();
        if (!(be instanceof SignBlockEntity sign)) {
            drawNbtEditor(target);
            return;
        }
        ImString[] boxes = {signLine1, signLine2, signLine3, signLine4};
        StringBuilder now = new StringBuilder();
        for (int i = 0; i < 4; i++) now.append(sign.getFrontText().getMessage(i, false).getString()).append('\n');
        if (!now.toString().equals(signShown)) {
            signShown = now.toString();
            String[] lines = signShown.split("\n", -1);
            for (int i = 0; i < 4; i++) boxes[i].set(lines[i]);
        }
        sectionAccentHeader(tr("gui.block_entity.sign_title"));
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg1", tr("gui.block_entity.sign_line", 1), signLine1);
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg2", tr("gui.block_entity.sign_line", 2), signLine2);
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg3", tr("gui.block_entity.sign_line", 3), signLine3);
        ImGui.setNextItemWidth(Math.max(150f, ImGui.getContentRegionAvail().x));
        ImGui.inputTextWithHint("##sg4", tr("gui.block_entity.sign_line", 4), signLine4);
        if (ImGuiWidgets.primaryButton(tr("gui.block_entity.sign_apply") + "##sg_apply")) {
            EditCommandHelper.sendSignTextUpdateCommand(blockEntityPos, signLine1.get(), signLine2.get(), signLine3.get(), signLine4.get());
        }

        ImGui.separator();
        boolean showAdv = (st != null && st.alwaysShowAllOptions) || blockEntitySnbtOpen;
        if (st == null || !st.alwaysShowAllOptions) {
            if (ImGuiWidgets.disclosure("##be_snbt_tog", tr("gui.block_entity.snbt_toggle"), blockEntitySnbtOpen)) {
                blockEntitySnbtOpen = !blockEntitySnbtOpen;
                showAdv = blockEntitySnbtOpen;
            }
        }
        if (showAdv) {
            drawNbtEditor(target);
        }
    }

    /** The target's NBT as text. The box shows only what the server sent for this target, so it cannot write another's. */
    private void drawNbtEditor(String target) {
        NbtViewStore.View v = NbtViewStore.last();
        if (target == null || !target.equals(v.target())) {
            ImGuiWidgets.note(tr("gui.nbt.target_default"));
            if (target != null && !target.equals(nbtAsked)) {
                nbtAsked = target;
                GuiEditorPackets.nbtEdit(target, "");
            }
            return;
        }
        if (v != nbtShown) {
            nbtShown = v;
            nbtAsked = null;
            String formatted = prettySnbt(v.snbt());
            nbtEditInput = new ImString(formatted, Math.max(1024, formatted.length() * 4 + 1024));
        }
        ImGuiWidgets.note(tr("gui.nbt.target_fmt", v.target()));
        float editorH = Math.max(220f, Math.min(420f, ImGui.getContentRegionAvail().y - 34f));
        ImGui.inputTextMultiline("##nbt_snbt", nbtEditInput, Math.max(180f, ImGui.getContentRegionAvail().x), editorH);
        if (ImGuiWidgets.secondaryButton(tr("gui.nbt.apply") + "##nbt_apply")) {
            GuiEditorPackets.nbtEdit(target, nbtEditInput.get());
        }
    }

    /** Formats single-line SNBT with 2-space indentation outside quotes; keeps empty brackets and scalar lists compact. */
    private static String prettySnbt(String snbt) {
        if (snbt == null || snbt.isEmpty()) return "";
        StringBuilder out = new StringBuilder(snbt.length() + 128);
        int indent = 0;
        char quote = 0;
        boolean escaped = false;
        boolean[] inlineBracket = new boolean[64];
        int depth = 0;
        for (int i = 0; i < snbt.length(); i++) {
            char c = snbt.charAt(i);
            if (quote != 0) {
                out.append(c);
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            if (c == '"' || c == '\'') {
                quote = c;
                out.append(c);
                continue;
            }
            if (c == '{' || c == '[') {
                char close = c == '{' ? '}' : ']';
                boolean compact = isSimpleBracket(snbt, i, close);
                out.append(c);
                if (depth < inlineBracket.length) inlineBracket[depth] = compact;
                depth++;
                if (!compact) {
                    indent++;
                    appendNewlineIndent(out, indent);
                }
            } else if (c == '}' || c == ']') {
                depth = Math.max(0, depth - 1);
                boolean compact = depth < inlineBracket.length && inlineBracket[depth];
                if (!compact) {
                    indent = Math.max(0, indent - 1);
                    appendNewlineIndent(out, indent);
                }
                out.append(c);
            } else if (c == ',') {
                out.append(c);
                boolean compact = depth > 0 && depth - 1 < inlineBracket.length && inlineBracket[depth - 1];
                if (compact) {
                    out.append(' ');
                } else {
                    appendNewlineIndent(out, indent);
                }
            } else if (c == ':') {
                out.append(": ");
            } else if (!Character.isWhitespace(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** True for empty brackets or short scalar lists (e.g. {@code [0.0f,1.0f,0.0f]} or {@code [I;1,2]}). */
    private static boolean isSimpleBracket(String s, int openIdx, char close) {
        int j = openIdx + 1;
        while (j < s.length() && Character.isWhitespace(s.charAt(j))) j++;
        if (j < s.length() && s.charAt(j) == close) return true;
        if (s.charAt(openIdx) != '[') return false;
        int len = 0;
        char q = 0;
        boolean esc = false;
        for (int i = openIdx + 1; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (++len > 80) return false;
            if (q != 0) {
                if (esc) esc = false;
                else if (ch == '\\') esc = true;
                else if (ch == q) q = 0;
                continue;
            }
            if (ch == '"' || ch == '\'') q = ch;
            else if (ch == '{' || ch == '[') return false;
            else if (ch == close) return true;
        }
        return false;
    }

    private static void appendNewlineIndent(StringBuilder out, int indent) {
        out.append('\n');
        for (int k = 0; k < indent; k++) out.append("  ");
    }
}
