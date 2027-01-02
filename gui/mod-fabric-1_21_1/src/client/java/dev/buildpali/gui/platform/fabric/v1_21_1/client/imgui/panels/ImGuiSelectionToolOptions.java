package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.core.logic.edit.paint.BlockPicture;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ShapedBoxSelect;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders tool options for selection tools (box, magic, freehand, lasso, ruler) and image/heightmap brushes.
 */
final class ImGuiSelectionToolOptions {

    private final ImString heightmapImgInput = new ImString("", 96);
    private final ImString imagePaletteInput = new ImString("", 96);

    void drawSelectOptions(EditorState st, String active, boolean horizontal, boolean showAdv) {
        boolean isRuler = "ruler".equals(active);
        if (horizontal) {
            if (!isRuler) {
                drawCombineButtons(st, true);
                ImGuiWidgets.barDivider();
            }
            if ("region_select".equals(active)) {
                drawSelectionShapes(st, true);
                ImGuiWidgets.barDivider();
            }
            if (isRuler) {
                if (smallButton(tr("gui.panel.ruler.reset") + "##rul_clr_h")) {
                    st.rulerA = null;
                    st.rulerB = null;
                }
                ImGui.sameLine(0, 4f);
            }
            if (iconTile("##sel_clr_h", GuiIconResources.icon16("deselect"), 20f,
                tr("gui.panel.actions.clear"), "/bp selection clear", false)) {
                SelectionCommandHelper.sendClearSelectionCommand();
            }
            return;
        }

        if (!isRuler) {
            ImGuiWidgets.note(tr("gui.sel.combine.title"));
            drawCombineButtons(st, false);
        }
        if ("region_select".equals(active)) {
            ImGuiWidgets.note(tr("gui.sel.shape.title"));
            drawSelectionShapes(st, false);
        }

        if ("magic_select".equals(active)) {
            ImInt range = new ImInt(Math.max(1, st.magicRange));
            if (stepperSliderInt("mg_rng", tr("gui.sel.magic.range"), range, 1, 8)) st.magicRange = range.get();
            ImInt lim = new ImInt(Math.max(1, st.magicLimitK));
            if (stepperSliderInt("mg_lim", tr("gui.sel.magic.limit"), lim, 1, 100)) st.magicLimitK = lim.get();
            if (toggleSwitchRow("##mg_any", tr("gui.sel.magic.any_block"), st.magicAnyBlock)) {
                st.magicAnyBlock = !st.magicAnyBlock;
            }
            if (toggleSwitchRow("##mg_edge", tr("gui.sel.magic.edges"), st.magicEdges)) {
                st.magicEdges = !st.magicEdges;
            }
            if (toggleSwitchRow("##mg_surf", tr("gui.sel.magic.surface"), st.magicSurface)) {
                st.magicSurface = !st.magicSurface;
            }
        } else if ("freehand_select".equals(active)) {
            ImInt fr = new ImInt(Math.max(1, st.freehandRadius));
            if (stepperSliderInt("fh_rad", tr("gui.sel.free.radius"), fr, 1, 20)) st.freehandRadius = fr.get();
        } else if ("lasso_select".equals(active)) {
            ImInt lh = new ImInt(Math.max(1, st.lassoHeight));
            if (stepperSliderInt("ls_h", tr("gui.sel.lasso.height"), lh, 1, 64)) st.lassoHeight = lh.get();
            if (smallButton(tr("gui.sel.lasso.finish", st.lassoPoints.size()) + "##ls_fin") && st.lassoPoints.size() >= 3) {
                int minY = st.lassoPoints.stream().mapToInt(BlockPos::getY).min().orElse(0);
                GuiEditorPackets.lasso(new ArrayList<>(st.lassoPoints), minY, minY + st.lassoHeight - 1);
            }
        } else if (isRuler) {
            if (smallButton(tr("gui.panel.ruler.reset") + "##rul_clr")) {
                st.rulerA = null;
                st.rulerB = null;
            }
        }

        ImGui.separator();
        if (actionTile("##sel_clr_v", GuiIconResources.icon16("deselect"),
            tr("gui.panel.actions.clear"), "/bp selection clear", false)) {
            SelectionCommandHelper.sendClearSelectionCommand();
        }
        ClipboardToolOptions.drawCopy(st);

        if (!showAdv) return;

        ImGui.separator();
        ImGuiWidgets.note(tr("gui.sel.bool_ops"));
        if (actionTile("##sel_u", GuiIconResources.icon16("union"), tr("gui.sel.combine.union"), "/bp selection union", false)) {
            SelectionCommandHelper.sendSelUnionCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##sel_i", GuiIconResources.icon16("intersect"), tr("gui.sel.combine.intersect"), "/bp selection intersect", false)) {
            SelectionCommandHelper.sendSelIntersectCommand();
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##sel_s", GuiIconResources.icon16("subtract"), tr("gui.sel.combine.subtract"), "/bp selection subtract", false)) {
            SelectionCommandHelper.sendSelSubtractCommand();
        }
    }

    /** The shape a drag with the box select makes; the tool's own picture and name follow it. */
    private static void drawSelectionShapes(EditorState st, boolean compact) {
        boolean first = true;
        for (String mode : ShapedBoxSelect.MODES) {
            if (!first) ImGui.sameLine(0, 2f);
            first = false;
            String command = "chunk".equals(mode) ? null : "/bp selection wand mode " + mode;
            String id = "##sel_shape_" + mode;
            var icon = GuiIconResources.icon16(ToolIcons.selectionShape(mode));
            boolean active = mode.equals(st.selectionMode);
            if (compact ? iconTile(id, icon, 20f, tr("gui.sel.mode." + mode), command, active)
                : actionTile(id, icon, tr("gui.sel.mode." + mode), command, active)) {
                SelectionCommandHelper.sendSelModeCommand(mode);
            }
        }
    }

    private static void drawCombineButtons(EditorState st, boolean compact) {
        String[][] ops = {
            {"new", tr("gui.sel.combine.new")},
            {"union", tr("gui.sel.combine.union")},
            {"subtract", tr("gui.sel.combine.subtract")},
            {"intersect", tr("gui.sel.combine.intersect")}
        };
        for (int i = 0; i < ops.length; i++) {
            if (i > 0) ImGui.sameLine(0, 2f);
            boolean active = ops[i][0].equals(st.selToolMode);
            var icon = GuiIconResources.icon16(ToolIcons.combine(ops[i][0]));
            if (compact ? iconTile("##cmb_" + ops[i][0], icon, 20f, ops[i][1], null, active)
                : actionTile("##cmbv_" + ops[i][0], icon, ops[i][1], null, active)) {
                st.selToolMode = ops[i][0];
            }
        }
    }

    /** The picture file the image and heightmap brushes read. */
    void drawPictureFile(EditorState st) {
        String curImg = st.heightmapImage == null ? "" : st.heightmapImage;
        if (!heightmapImgInput.get().equals(curImg)) heightmapImgInput.set(curImg);
        ImGuiWidgets.note(tr("gui.brush.heightmap.img"));
        ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
        if (ImGui.inputTextWithHint("##hm_img", txt("height.png"), heightmapImgInput)) {
            st.heightmapImage = heightmapImgInput.get();
            BrushToolLogic.reconfigureBrush(st);
        }
    }

    void drawImageOptions(EditorState st) {
        drawPictureFile(st);
        ImGuiWidgets.note(tr("gui.brush.image.dither"));
        for (BlockPicture.Mixing mixing : BlockPicture.Mixing.values()) {
            String word = mixing.word(), label = tr("gui.brush.image.dither." + word);
            if (mixing.ordinal() > 0) ImGui.sameLine(0, 4f);
            boolean act = word.equals(st.imageDither);
            if (act) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(label + "##img_d_" + word)) {
                st.imageDither = word;
                BrushToolLogic.reconfigureBrush(st);
            }
            if (act) ImGui.popStyleColor();
        }
        ImGuiWidgets.note(tr("gui.brush.image.palette"));
        if (st.imagePalette.isBlank()) ImGuiWidgets.note(tr("gui.brush.image.palette_empty"));
        if (!imagePaletteInput.get().equals(st.imagePalette)) imagePaletteInput.set(st.imagePalette);
        ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
        if (ImGui.inputTextWithHint("##img_pal", tr("gui.brush.image.palette_hint"), imagePaletteInput)) {
            st.imagePalette = imagePaletteInput.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        drawImagePreview();
    }

    /** The block colours a dab of the image brush leaves, as the server worked them out; north is up. */
    private static void drawImagePreview() {
        if (!RegistryIdStore.has("image_brush")) return;
        List<String> rows = RegistryIdStore.get("image_brush");
        if (rows.isEmpty()) {
            ImGuiWidgets.note(tr("gui.brush.image.nothing"));
            return;
        }
        ImGuiWidgets.note(tr("gui.brush.image.result"));
        int n = rows.size();
        float cell = Math.max(1f, (float) Math.floor(Math.min(160f, ImGui.getContentRegionAvail().x) / n));
        ImVec2 at = ImGui.getCursorScreenPos();
        for (int z = 0; z < n; z++) {
            String row = rows.get(z);
            for (int x = 0, end; x < n; x = end) {   // one rectangle for a run of equal cells
                String colour = row.substring(6 * x, 6 * x + 6);
                end = x + 1;
                while (end < n && row.startsWith(colour, 6 * end)) end++;
                if (colour.charAt(0) == '-') continue;
                ImGui.getWindowDrawList().addRectFilled(at.x + x * cell, at.y + z * cell, at.x + end * cell, at.y + (z + 1) * cell,
                    ImGuiThemeBridge.abgr(0xFF000000 | Integer.parseInt(colour, 16)));
            }
        }
        ImGui.dummy(n * cell, n * cell);
    }
}
