package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import imgui.ImGui;
import imgui.type.ImString;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.activeToolBanner;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/** The left dock's clipboard options: what goes with a copy or cut while an area is selected, and how a paste is placed. */
final class ClipboardToolOptions {

    private static final ImString MASK = new ImString(256), FILL = new ImString(256);

    private ClipboardToolOptions() {}

    /** What the next copy and cut take, however they are started; nothing without a selected area. */
    static void drawCopy(EditorState st) {
        if (st.selectionPos1 == null || st.selectionPos2 == null) return;
        ImGui.separator();
        sectionAccentHeader(tr("gui.panel.clip.copy_options"));
        ImGuiWidgets.note(tr("gui.panel.clip.include_entities"));
        String mode = ImGuiWidgets.choice("cp_ent_mode", new String[]{"off", "decor", "all"},
            st.effectiveEntityMode(), m -> tr("gui.panel.clip.entities_mode." + m));
        if (mode != null) st.setEntityMode(mode);
        st.copyMask = blocks("cp_mask", "gui.panel.clip.only_blocks", "gui.panel.clip.only_blocks.empty", MASK, st.copyMask, "|");
        st.cutFill = blocks("cp_fill", "gui.panel.clip.cut_fill", "gui.panel.clip.cut_fill.empty", FILL, st.cutFill, ",");
    }

    /** A named field of blocks; its text, {@code now} when nothing was typed. */
    private static String blocks(String id, String label, String empty, ImString text, String now, String more) {
        if (!text.get().equals(now)) text.set(now);
        ImGuiWidgets.note(tr(label));
        return BlockField.draw(id, tr(empty), text, ImGui.getContentRegionAvail().x, more) ? text.get() : now;
    }

    /** How the next paste lies, while its preview is up. */
    static void drawPaste(EditorState st, boolean horizontal) {
        if (horizontal) {
            if (iconTile("##ps_rot_h", GuiIconResources.icon16("rotate"), 20f, tr("gui.panel.clip.rotate"),
                "/bp clipboard rotate 90", false)) {
                ClipboardCommandHelper.sendRotateCommand(90);
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##ps_flip_h", GuiIconResources.icon16("flip"), 20f, tr("gui.panel.clip.flip"),
                "/bp clipboard flip", false)) {
                ClipboardCommandHelper.sendFlipCommand("look");
            }
            return;
        }
        activeToolBanner(GuiIconResources.icon16("paste"), tr("gui.panel.actions.paste"));
        sectionAccentHeader(tr("gui.panel.tool_options_header"));
        ImGuiWidgets.paragraph(tr(st.clipboardPreviewActive ? "gui.panel.clip.paste_hint" : "gui.toast.paste_empty"));
        if (actionTile("##ps_rot", GuiIconResources.icon16("rotate"), tr("gui.panel.clip.rotate"), "/bp clipboard rotate 90", false)) {
            ClipboardCommandHelper.sendRotateCommand(90);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##ps_flip", GuiIconResources.icon16("flip"), tr("gui.panel.clip.flip"), "/bp clipboard flip", false)) {
            ClipboardCommandHelper.sendFlipCommand("look");
        }
        if (toggleSwitchRow("##ps_ground", tr("gui.panel.clip.ground"), st.stampGround)) {
            st.stampGround = !st.stampGround;
        }
        if (st.stampGround && toggleSwitchRow("##ps_gap", tr("gui.panel.clip.fill_gap"), st.stampFillGap)) {
            st.stampFillGap = !st.stampFillGap;
        }
        if (toggleSwitchRow("##ps_rnd_rot", tr("gui.panel.clip.random_rotate"), st.stampRandomRotate)) {
            st.stampRandomRotate = !st.stampRandomRotate;
        }
        if (toggleSwitchRow("##ps_rnd_flip", tr("gui.panel.clip.random_flip"), st.stampRandomFlip)) {
            st.stampRandomFlip = !st.stampRandomFlip;
        }
    }
}
