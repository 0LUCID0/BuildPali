package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.core.logic.generator.tree.TreeWoods;
import dev.buildpali.gui.integration.GenCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazePreview;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.MazeSettings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerLimits;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import imgui.type.ImString;
import net.minecraft.registry.Registries;

import java.util.List;
import java.util.Locale;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.editableIntBox;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.iconDragInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Renders tool options for procedural generators: features/trees, structures, and mazes.
 */
final class ImGuiGeneratorToolOptions {

    private final ImString featureFilterInput = new ImString("", 64);
    private final ImString structureFilterInput = new ImString("", 64);
    private boolean requestedFeatureList = false;
    private boolean requestedStructureList = false;

    void drawFeatureOptions(EditorState st, String active, boolean horizontal, boolean showAdv, Runnable drawSymmetry) {
        if (!requestedFeatureList && !RegistryIdStore.has("feature")) {
            requestedFeatureList = true;
            RegistryIdStore.request("feature");
        }
        boolean isPaint = "left_brush".equals(active) && "feature".equals(st.brushType);
        boolean isTree = "tree_plant".equals(active);
        // minecraft woods only: paint mode names the vanilla tree feature after the wood
        String[] trees = TreeWoods.from(Registries.BLOCK.getIds().stream().map(Object::toString).toList()).stream()
            .filter(w -> w.indexOf(':') < 0).toArray(String[]::new);
        if (trees.length == 0) trees = new String[]{"oak"};

        if (horizontal) {
            String curTree = st.treePlantType == null ? "oak" : st.treePlantType;
            int curIdx = 0;
            for (int i = 0; i < trees.length; i++) {
                if (trees[i].equals(curTree)) { curIdx = i; break; }
            }
            if (smallButton(tr(treeKindKey(trees[curIdx])) + "##ft_cy_h")) {
                String next = trees[(curIdx + 1) % trees.length];
                st.treePlantType = next;
                st.featureId = "minecraft:" + next;
                if (isPaint) BrushToolLogic.reconfigureBrush(st);
                else st.activateTreePlantTool(next);
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##ft_stamp_h", GuiIconResources.icon16("place"), 20f, tr("gui.feature.mode.place"), null, !isPaint)) {
                if (isPaint) st.activateTreePlantTool(st.treePlantType == null ? "oak" : st.treePlantType);
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##ft_paint_h", GuiIconResources.icon16("brush"), 20f, tr("gui.feature.mode.paint"), null, isPaint)) {
                st.brushType = "feature";
                BrushToolLogic.armBrushPaint(st);
            }
            ImGui.sameLine(0, 4f);
            ImGui.beginDisabled(!isPaint);
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("ft_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 46f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.endDisabled();
            return;
        }

        // Basic 1: Kind selector
        ImGuiWidgets.note(tr("gui.feature.kind_header"));
        for (int i = 0; i < trees.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            String t = trees[i];
            boolean sel = (isTree && t.equals(st.treePlantType))
                || (!isTree && ("minecraft:" + t).equals(st.featureId));
            if (sel) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(tr(treeKindKey(t)) + "##tr_" + t)) {
                st.treePlantType = t;
                st.featureId = "minecraft:" + t;
                if (isPaint) BrushToolLogic.reconfigureBrush(st);
                else st.activateTreePlantTool(t);
            }
            if (sel) ImGui.popStyleColor();
        }

        // Basic 2: Mode (Stamp / Paint)
        if (actionTile("##ft_stamp", GuiIconResources.icon16("place"), tr("gui.feature.mode.place"), null, !isPaint)) {
            if (isPaint) st.activateTreePlantTool(st.treePlantType == null ? "oak" : st.treePlantType);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##ft_paint", GuiIconResources.icon16("brush"), tr("gui.feature.mode.paint"), null, isPaint)) {
            st.brushType = "feature";
            BrushToolLogic.armBrushPaint(st);
        }

        // Basic 3: Radius (disabled when Stamp)
        ImGui.beginDisabled(!isPaint);
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("ft_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImGui.endDisabled();

        if (!showAdv) return;
        ImGui.separator();
        List<String> serverFeatures = RegistryIdStore.get("feature");
        if (!serverFeatures.isEmpty()) {
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            ImGui.inputTextWithHint("##ft_flt", tr("gui.feature.search_hint"), featureFilterInput);
            String q = featureFilterInput.get().toLowerCase(Locale.ROOT);
            if (ImGui.beginChild("##ft_list", 0f, 84f, true)) {
                int shown = 0;
                for (String fid : serverFeatures) {
                    if (!q.isEmpty() && !fid.toLowerCase(Locale.ROOT).contains(q)) continue;
                    boolean sel = !isTree && fid.equals(st.featureId);
                    if (ImGui.selectable(txt(fid), sel)) {
                        st.featureId = fid;
                        if (isPaint) BrushToolLogic.reconfigureBrush(st);
                        else st.activateFeaturePlaceTool(fid);
                    }
                    if (++shown >= 40) break;
                }
            }
            ImGuiFit.endChild();
        }
        if (!isPaint) {
            ImString ftSeed = new ImString(st.treePlantSalt == 0L ? "" : String.valueOf(st.treePlantSalt), 24);
            if (ImGuiNumberInputs.seedPicker("ft_seed", tr("gui.seed.label"), ftSeed,
                tr("gui.seed.auto_hint"), tr("gui.seed.reroll_tip"), tr("gui.seed.clear_tip"))) {
                String raw = ftSeed.get().trim();
                if (raw.isEmpty()) {
                    st.treePlantSalt = 0L;
                } else {
                    try { st.treePlantSalt = Long.parseLong(raw); } catch (NumberFormatException ignored) {}
                }
            }
        }
        ImInt dens = new ImInt(Math.max(1, st.brushAmount));
        if (stepperSliderInt("ft_dens", tr("gui.feature.density"), dens, 1, 64)) {
            st.brushAmount = dens.get();
            if (isPaint) BrushToolLogic.reconfigureBrush(st);
        }
        if (smallButton(tr("gui.feature.plant_aim") + "##ft_go")) {
            GenCommandHelper.sendGenTreeCommand(st.treePlantType == null ? "oak" : st.treePlantType, st.treePlantSalt);
        }
        drawSymmetry.run();
    }

    void drawStructureOptions(EditorState st, String active, boolean horizontal, boolean showAdv, Runnable drawSymmetry) {
        if (!requestedStructureList && !RegistryIdStore.has("structure")) {
            requestedStructureList = true;
            RegistryIdStore.request("structure");
        }
        boolean isPaint = "left_brush".equals(active) && "structure".equals(st.brushType);
        List<String> structs = RegistryIdStore.get("structure");

        if (horizontal) {
            String curLabel = (st.structureId == null || st.structureId.isBlank()) ? "-" : st.structureId;
            if (smallButton(txt(curLabel) + "##st_cy_h")) {
                if (!structs.isEmpty()) {
                    int idx = structs.indexOf(st.structureId);
                    String next = structs.get((idx + 1) % structs.size());
                    st.structureId = next;
                    if (isPaint) BrushToolLogic.reconfigureBrush(st);
                    else st.activateStructurePlaceTool(next);
                } else {
                    RegistryIdStore.request("structure");
                }
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##st_stamp_h", GuiIconResources.icon16("place"), 20f, tr("gui.feature.mode.place"), null, !isPaint)) {
                st.activateStructurePlaceTool(st.structureId);
            }
            ImGui.sameLine(0, 4f);
            if (iconTile("##st_paint_h", GuiIconResources.icon16("brush"), 20f, tr("gui.feature.mode.paint"), null, isPaint)) {
                st.brushType = "structure";
                BrushToolLogic.armBrushPaint(st);
            }
            ImGui.sameLine(0, 4f);
            ImGui.beginDisabled(!isPaint);
            ImInt rad = new ImInt(Math.max(1, st.brushRadius));
            if (iconDragInt("st_rad_h", GuiIconResources.icon16(ToolIcons.RADIUS), tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()), 46f)) {
                st.brushRadius = rad.get();
                BrushToolLogic.reconfigureBrush(st);
            }
            ImGui.endDisabled();
            return;
        }

        // Basic 1: Structure selector
        if (smallButton(tr("gui.structure.label", st.structureId == null || st.structureId.isBlank() ? "-" : st.structureId) + "##st_cy_v")) {
            if (!structs.isEmpty()) {
                int idx = structs.indexOf(st.structureId);
                String next = structs.get((idx + 1) % structs.size());
                st.structureId = next;
                if (isPaint) BrushToolLogic.reconfigureBrush(st);
                else st.activateStructurePlaceTool(next);
            } else {
                RegistryIdStore.request("structure");
            }
        }

        // Basic 2: Mode (Stamp / Paint)
        if (actionTile("##st_stamp", GuiIconResources.icon16("place"), tr("gui.feature.mode.place"), null, !isPaint)) {
            st.activateStructurePlaceTool(st.structureId);
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##st_paint", GuiIconResources.icon16("brush"), tr("gui.feature.mode.paint"), null, isPaint)) {
            st.brushType = "structure";
            BrushToolLogic.armBrushPaint(st);
        }

        // Basic 3: Radius (disabled when Stamp)
        ImGui.beginDisabled(!isPaint);
        ImInt rad = new ImInt(Math.max(1, st.brushRadius));
        if (stepperSliderInt("st_rad_v", tr("gui.panel.brush.radius"), rad, 1, Math.max(1, ServerLimits.brushRadius()))) {
            st.brushRadius = rad.get();
            BrushToolLogic.reconfigureBrush(st);
        }
        ImGui.endDisabled();

        if (!showAdv) return;
        ImGui.separator();
        if (!structs.isEmpty()) {
            ImGui.setNextItemWidth(Math.max(100f, ImGui.getContentRegionAvail().x));
            ImGui.inputTextWithHint("##st_flt", tr("gui.structure.search_hint"), structureFilterInput);
            String q = structureFilterInput.get().toLowerCase(Locale.ROOT);
            if (ImGui.beginChild("##st_list", 0f, 92f, true)) {
                int shown = 0;
                for (String sid : structs) {
                    if (!q.isEmpty() && !sid.toLowerCase(Locale.ROOT).contains(q)) continue;
                    if (ImGui.selectable(txt(sid), sid.equals(st.structureId))) {
                        st.structureId = sid;
                        if (isPaint) BrushToolLogic.reconfigureBrush(st);
                        else st.activateStructurePlaceTool(sid);
                    }
                    if (++shown >= 40) break;
                }
            }
            ImGuiFit.endChild();
        } else if (smallButton(tr("gui.structure.load_list") + "##st_ref")) {
            RegistryIdStore.request("structure");
        }
        drawSymmetry.run();
    }

    void drawMazeOptions(boolean horizontal, boolean showAdv, Runnable drawSymmetry) {
        MazeSettings ms = MazePreview.settings;
        String cells = ImGuiWidgets.choice("mz_sh", new String[]{"rect", "hex", "circ", "tri"}, ms.shape, v -> tr("gui.maze.cells." + v));
        if (cells != null) ms.shape = cells;
        if (horizontal) {
            ImGui.sameLine(0, 4f);
            ImInt cols = new ImInt(ms.cols);
            if (editableIntBox("mz_c_h", cols, 2, 40, 36f)) ms.cols = cols.get();
            ImGui.sameLine(0, 2f);
            ImGuiWidgets.note("x");
            ImGui.sameLine(0, 2f);
            ImInt rows = new ImInt(ms.rows);
            if (editableIntBox("mz_r_h", rows, 2, 40, 36f)) ms.rows = rows.get();
            ImGui.sameLine(0, 4f);
            ImInt lv = new ImInt(ms.levels);
            if (iconDragInt("mz_l_h", GuiIconResources.icon16("layers"), tr("gui.maze.levels_short"), lv, 1, 8, 36f)) ms.levels = lv.get();
            ImGui.sameLine(0, 4f);
            if (iconTile("##mz_go_h", GuiIconResources.icon16("play"), 20f, tr("gui.maze.generate"), "/bp edit maze", false)) {
                GenCommandHelper.sendGenMazeCommand(MazePreview.material(), ms.room, ms.wall, ms.options());
            }
            return;
        }

        // Basic 2: Width x Depth combined on one row
        ImGuiWidgets.note(tr("gui.maze.size_wx_d"));
        float boxW = Math.max(40f, (ImGui.getContentRegionAvail().x - 20f) * 0.5f);
        ImInt cols = new ImInt(ms.cols);
        if (editableIntBox("mz_cols", cols, 2, 40, boxW)) ms.cols = cols.get();
        ImGui.sameLine(0, 4f);
        ImGuiWidgets.note("x");
        ImGui.sameLine(0, 4f);
        ImInt rows = new ImInt(ms.rows);
        if (editableIntBox("mz_rows", rows, 2, 40, boxW)) ms.rows = rows.get();

        // Basic 3: Levels
        ImInt lv = new ImInt(ms.levels);
        if (stepperSliderInt("mz_lvl", tr("gui.maze.levels_short"), lv, 1, 8)) ms.levels = lv.get();

        ImGui.separator();
        if (ImGuiWidgets.primaryButton(tr("gui.maze.generate") + "##mz_go_v")) {
            GenCommandHelper.sendGenMazeCommand(MazePreview.material(), ms.room, ms.wall, ms.options());
        }

        if (!showAdv) return;
        ImGui.separator();
        ImInt rm = new ImInt(ms.room);
        if (stepperSliderInt("mz_rm", tr("gui.panel.gen.maze_corridor"), rm, 1, 12)) ms.room = rm.get();
        ImInt wl = new ImInt(ms.wall);
        if (stepperSliderInt("mz_wl", tr("gui.maze.wall_thickness"), wl, 1, 6)) ms.wall = wl.get();
        ImInt wh = new ImInt(ms.height);
        if (stepperSliderInt("mz_wh", tr("gui.panel.gen.maze_height"), wh, 2, 16)) ms.height = wh.get();
        ImInt dr = new ImInt(ms.door);
        if (stepperSliderInt("mz_dr", tr("gui.panel.gen.maze_door"), dr, 1, 6)) ms.door = dr.get();
        ImInt br = new ImInt(ms.braid);
        if (stepperSliderInt("mz_br", tr("gui.panel.gen.maze_braid"), br, 0, 100)) ms.braid = br.get();
        ImInt up = new ImInt(ms.up);
        if (stepperSliderInt("mz_up", tr("gui.maze.up_mode"), up, 0, 8)) ms.up = up.get();
        ImString mzSeed = new ImString(ms.seed == null ? "" : ms.seed, 24);
        if (ImGuiNumberInputs.seedPicker("mz_seed", tr("gui.seed.label"), mzSeed,
            tr("gui.seed.auto_hint"), tr("gui.seed.reroll_tip"), tr("gui.seed.clear_tip"))) {
            String nextSeed = mzSeed.get().trim();
            ms.seed = nextSeed;
            if (!nextSeed.isEmpty()) {
                MazePreview.seedTyped();
            }
        }
        drawSymmetry.run();
    }

    /** The label key of a wood: {@code gui.feature.tree.<wood>}. */
    private static String treeKindKey(String t) {
        return "gui.feature.tree." + t;
    }
}
