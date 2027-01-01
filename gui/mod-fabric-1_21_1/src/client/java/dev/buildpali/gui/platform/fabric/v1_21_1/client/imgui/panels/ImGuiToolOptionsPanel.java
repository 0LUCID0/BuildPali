package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import imgui.flag.ImGuiHoveredFlags;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LastToolEdit;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.flag.ImGuiCol;
import imgui.type.ImInt;
import net.minecraft.util.math.BlockPos;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.actionTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.activeToolBanner;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.iconTile;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.sectionAccentHeader;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.smallButton;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiNumberInputs.stepperSliderInt;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.toggleSwitchRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;

/**
 * Dispatches active tool options with remembered Basic/Advanced disclosure, Symmetry switches, and Selection More actions.
 */
public final class ImGuiToolOptionsPanel {

    private final ImGuiSelectionToolOptions selectionOptions = new ImGuiSelectionToolOptions();
    private final ImGuiGeneratorToolOptions generatorOptions = new ImGuiGeneratorToolOptions();
    private final ImGuiBrushOptions brushOptions = new ImGuiBrushOptions();
    private final ImGuiBiomeTextOptions biomeTextOptions = new ImGuiBiomeTextOptions();

    // Lazy maps keep SulfurFrame hotswap safe for live screen instances.
    private Map<String, Boolean> advancedByTool = new HashMap<>();
    private boolean symmetryExpanded = true;

    private boolean isAdvancedOpen(EditorState st, String toolKey) {
        if (st != null && st.alwaysShowAllOptions) return true;
        if (advancedByTool == null) advancedByTool = new HashMap<>();
        return Boolean.TRUE.equals(advancedByTool.get(toolKey));
    }

    private void toggleAdvanced(String toolKey) {
        if (advancedByTool == null) advancedByTool = new HashMap<>();
        advancedByTool.put(toolKey, !Boolean.TRUE.equals(advancedByTool.get(toolKey)));
    }

    public void drawActiveToolOptions(
        EditorState st,
        boolean horizontal,
        Set<String> visibleControlIds,
        Consumer<String> openScreen,
        Predicate<String> invokeAction,
        Map<String, String> controlTexts
    ) {
        if (st == null) return;
        String active = st.activeTool == null ? "" : st.activeTool;
        if (active.isBlank()) {
            if (!horizontal) {
                sectionAccentHeader(tr("gui.panel.tool_options_header"));
                ImGuiWidgets.paragraph(tr("gui.tools.no_tool_hint"));
            } else {
                ImGuiWidgets.note(tr("gui.tools.none_short"));
            }
            return;
        }

        String toolKey = canonicalToolKey(active, st);
        boolean advOpen = isAdvancedOpen(st, toolKey);
        if (!horizontal) {
            activeToolBanner(GuiIconResources.icon16(ToolIcons.active(active, st.brushType, st.shapePreviewType, st.selectionMode)), activeDisplayName(active, st));
            float optAvail = Math.max(80f, ImGui.getContentRegionAvail().x);
            ImVec2 secPos = ImGui.getCursorScreenPos();
            sectionAccentHeader(tr("gui.panel.tool_options_header"));
            if (!st.alwaysShowAllOptions) {
                float secH = Math.max(15f, ImGui.getTextLineHeight() + 3f);
                String more = tr("gui.tools.advanced_short");
                ImGui.setCursorScreenPos(secPos.x + optAvail - ImGui.calcTextSize(more).x - 9f, secPos.y);
                if (ImGuiWidgets.disclosure("##adv_" + toolKey, more, advOpen)) {
                    toggleAdvanced(toolKey);
                    advOpen = isAdvancedOpen(st, toolKey);
                }
                if (ImGui.isItemHovered()) {
                    ImGuiWidgets.tooltip(tr("gui.tools.advanced_toggle"), null);
                }
                ImGui.setCursorScreenPos(secPos.x, secPos.y + secH + 2f);
                ImGui.dummy(optAvail, 0f);
            }
        } else if (!st.alwaysShowAllOptions) {
            if (iconTile("##adv_toggle_" + toolKey,
                GuiIconResources.icon16(advOpen ? "minus" : "plus"), 18f,
                tr("gui.tools.advanced_toggle"), null, advOpen)) {
                toggleAdvanced(toolKey);
                advOpen = isAdvancedOpen(st, toolKey);
            }
            ImGui.sameLine(0, 4f);
        }

        if (!horizontal) drawLastEdit(st, visibleControlIds, controlTexts);

        Runnable symmetry = () -> drawSymmetrySection(st);
        switch (toolKey) {
            case "select" -> selectionOptions.drawSelectOptions(st, active, horizontal, advOpen);
            case "shape" -> ImGuiShapeLineOptions.drawShape(st, horizontal, advOpen, symmetry);
            case "line" -> ImGuiShapeLineOptions.drawLine(st, active, horizontal, advOpen, openScreen, invokeAction, symmetry);
            case "brush.sculpt" -> brushOptions.drawSculpt(st, horizontal, advOpen, openScreen, symmetry);
            case "brush.terrain" -> brushOptions.drawTerrain(st, horizontal, advOpen, selectionOptions, openScreen, symmetry);
            case "brush.paint" -> brushOptions.drawPaint(st, horizontal, advOpen, openScreen, symmetry);
            case "brush.scatter" -> brushOptions.drawScatter(st, horizontal, advOpen, openScreen, symmetry);
            case "biome" -> biomeTextOptions.drawBiome(st, active, horizontal, advOpen, invokeAction, symmetry);
            case "text" -> biomeTextOptions.drawText(st, horizontal, advOpen, symmetry);
            case "feature" -> generatorOptions.drawFeatureOptions(st, active, horizontal, advOpen, symmetry);
            case "structure" -> generatorOptions.drawStructureOptions(st, active, horizontal, advOpen, symmetry);
            case "maze" -> generatorOptions.drawMazeOptions(horizontal, advOpen, symmetry);
            default -> brushOptions.drawGenericFallback(st, horizontal, advOpen, openScreen, symmetry);
        }
    }

    /** The last edit of this tool takes the values below: shown once there is one, usable once a value differs. */
    private static void drawLastEdit(EditorState st, Set<String> visibleControlIds, Map<String, String> controlTexts) {
        if (!LastToolEdit.ofToolInHand(st)) return;
        boolean on = LastToolEdit.canApply(st);
        String name = tr("gui.tools.last_edit.apply") + "##last_edit_apply";
        if (!on) ImGui.beginDisabled();
        boolean pressed = on ? ImGuiWidgets.primaryButton(name) : ImGuiWidgets.secondaryButton(name);
        if (!on) ImGui.endDisabled();
        visibleControlIds.add(LAST_EDIT);
        controlTexts.put(LAST_EDIT, (on ? "on " : "off ") + (ImGui.getItemRectMinX() + ImGui.getItemRectMaxX()) / 2f + " "
            + (ImGui.getItemRectMinY() + ImGui.getItemRectMaxY()) / 2f);
        if (ImGui.isItemHovered(ImGuiHoveredFlags.AllowWhenDisabled)) {
            ImGuiWidgets.tooltip(tr(on ? "gui.tools.last_edit.hint" : "gui.tools.last_edit.off"), null);
        }
        if (pressed) LastToolEdit.apply(st);
    }

    /** The button's id for the harness: whether it can be pressed, and where it is. */
    private static final String LAST_EDIT = "tool.last_edit";

    private void drawSymmetrySection(EditorState st) {
        String name = tr("gui.symmetry.header") + (st.anyMirror() ? " (" + st.mirrorSummary() + ")" : "");
        if (ImGuiWidgets.disclosure("##sym_hdr", name, symmetryExpanded)) {
            symmetryExpanded = !symmetryExpanded;
        }
        if (symmetryExpanded) drawSymmetry(st);
    }

    /** The mirror and rotation switches of the next edits. */
    public void drawSymmetry(EditorState st) {
        if (toggleSwitchRow("##sym_x", "X", st.mirrorX)) {
            st.toggleMirrorX();
            GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
        }
        if (toggleSwitchRow("##sym_y", "Y", st.mirrorY)) {
            st.toggleMirrorY();
            GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
        }
        if (toggleSwitchRow("##sym_z", "Z", st.mirrorZ)) {
            st.toggleMirrorZ();
            GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
        }
        int[] rots = {1, 2, 4};
        String[] rotLabels = {"X", "x2", "x4"};
        for (int i = 0; i < rots.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            boolean active = st.symmetryRotation == rots[i];
            if (active) ImGui.pushStyleColor(ImGuiCol.Button, ImGui.getColorU32(ImGuiCol.ButtonActive));
            if (smallButton(rotLabels[i] + "##rot_" + rots[i])) {
                st.symmetryRotation = rots[i];
                GuiEditorPackets.symmetry(st.mirrorX, st.mirrorY, st.mirrorZ, st.symmetryRotation, BlockPos.ORIGIN);
            }
            if (active) ImGui.popStyleColor();
        }
    }

    /** Content of the selection bar's "more" popup: rarer actions on the current selection (GS-AREA-04). */
    public void drawSelectionMore(EditorState st) {
        if (st == null || st.selectionPos1 == null || st.selectionPos2 == null) return;
        sectionAccentHeader(tr("gui.panel.rebuild.header"));
        ImInt speed = new ImInt(Math.max(1, Math.min(200, AnimatedRebuild.speed)));
        if (stepperSliderInt("reb_speed", tr("gui.panel.rebuild.speed"), speed, 1, 200)) {
            AnimatedRebuild.speed = speed.get();
        }
        String[] orderIcons = {"arrow_up", "center", "noise"};
        String[] orderKeys = {
            "gui.panel.rebuild.order.bottom_up",
            "gui.panel.rebuild.order.center_out",
            "gui.panel.rebuild.order.random"
        };
        for (int i = 0; i < orderKeys.length; i++) {
            if (i > 0) ImGui.sameLine(0, 4f);
            int idx = i;
            if (actionTile("##reb_" + i, GuiIconResources.icon16(orderIcons[i]),
                tr(orderKeys[i]), null, false)) {
                var order = AnimatedRebuild.Order.values()[Math.min(idx, AnimatedRebuild.Order.values().length - 1)];
                int n = AnimatedRebuild.start(st.selectionPos1, st.selectionPos2, order, AnimatedRebuild.speed);
                EditorState.get().showToast(n < 0 ? tr("gui.panel.rebuild.too_big") : tr("gui.panel.rebuild.started", n), n < 0);
            }
        }
        ImGui.sameLine(0, 4f);
        if (actionTile("##reb_stop", GuiIconResources.icon16("stop"),
            tr("gui.panel.rebuild.stop"), null, false)) {
            AnimatedRebuild.stop();
        }

        sectionAccentHeader(tr("gui.sel.entities_header"));
        // the clipboard panel's check: copies, cuts, saved selections and the gizmo's moves follow it
        if (toggleSwitchRow("##sel_ent_along", tr("gui.panel.clip.include_entities"), st.includesEntities())) {
            st.setIncludeEntities(!st.includesEntities());
        }
        if (smallButton(tr("gui.sel.entities_remove") + "##sel_ent_rm")) {
            GuiEditorPackets.entityRemove("all", 0, BlockPos.ORIGIN, true);
        }
        ImGui.sameLine(0, 4f);
        if (smallButton(tr("gui.sel.entities_remove_items") + "##sel_ent_rmi")) {
            GuiEditorPackets.entityRemove("items", 0, BlockPos.ORIGIN, true);
        }
    }

    private static String selModeKey(String m) {
        return switch (m) {
            case "magic" -> "gui.sel.mode.magic";
            case "free" -> "gui.sel.mode.free";
            case "lasso" -> "gui.sel.mode.lasso";
            case "ruler" -> "gui.sel.mode.ruler";
            case "sphere", "cylinder", "ellipsoid", "chunk" -> "gui.sel.mode." + m;
            default -> "gui.sel.mode.box";
        };
    }

    private static String lineModeKey(String m) {
        return switch (m) {
            case "catenary" -> "gui.line.mode.catenary";
            case "gradient" -> "gui.line.mode.gradient";
            case "sweep" -> "gui.line.mode.sweep";
            case "path" -> "gui.line.mode.path";
            case "slope" -> "gui.line.mode.slope";
            default -> "gui.line.mode.line";
        };
    }

    static String brushModeKey(String b) {
        return b == null || b.isBlank() ? "gui.tools.brush.sculpt" : "gui.panel.brush.mode." + b;
    }

    private static String canonicalToolKey(String active, EditorState st) {
        if (QuickToolRegistry.isSelectionTool(active)) return "select";
        if ("shape".equals(active)) return "shape";
        if ("line".equals(active) || "catenary".equals(active) || "gradient".equals(active)
            || "path".equals(active) || "slope".equals(active) || ("left_brush".equals(active) && "sweep".equals(st.brushType))) {
            return "line";
        }
        if ("biome_paint".equals(active) || "clentaminator".equals(active)) return "biome";
        if ("text_place".equals(active)) return "text";
        if ("tree_plant".equals(active) || "feature_place".equals(active)
            || ("left_brush".equals(active) && "feature".equals(st.brushType))) {
            return "feature";
        }
        if ("structure_place".equals(active)
            || ("left_brush".equals(active) && "structure".equals(st.brushType))) {
            return "structure";
        }
        if ("maze".equals(active)) return "maze";
        if ("left_brush".equals(active)) {
            String fam = BrushToolLogic.familyOf(st.brushType);
            if ("terrain".equals(fam)) return "brush.terrain";
            if ("paint".equals(fam)) return "brush.paint";
            if ("scatter".equals(fam)) return "brush.scatter";
            return "brush.sculpt";
        }
        return active;
    }

    private static String activeDisplayName(String active, EditorState st) {
        return switch (canonicalToolKey(active, st)) {
            case "select" -> tr(selModeKey(switch (active) {
                case "magic_select" -> "magic";
                case "freehand_select" -> "free";
                case "lasso_select" -> "lasso";
                case "ruler" -> "ruler";
                default -> st.selectionMode;
            }));
            case "shape" -> {
                String raw = st.shapePreviewType == null || st.shapePreviewType.isBlank() ? "sphere" : st.shapePreviewType;
                String base = (raw.startsWith("h") && raw.length() > 1) ? raw.substring(1) : raw;
                yield switch (base) {
                    case "sphere", "dome", "cylinder", "cuboid", "torus" -> tr("gui.panel.shape." + base);
                    default -> tr("gui.banner.shape", st.shapePreviewType);
                };
            }
            case "line" -> tr(lineModeKey(("left_brush".equals(active) && "sweep".equals(st.brushType)) ? "sweep" : active));
            case "brush.sculpt", "brush.terrain", "brush.paint", "brush.scatter" -> tr(brushModeKey(st.brushType));
            case "biome" -> tr("clentaminator".equals(active) ? "gui.tools.clent" : "gui.tools.biome");
            case "text" -> tr("gui.panel.display.text");
            case "feature" -> tr("gui.panel.tools.tree");
            case "structure" -> tr("gui.panel.brush.mode.structure");
            case "maze" -> tr("gui.panel.tools.maze");
            default -> active;
        };
    }
}
