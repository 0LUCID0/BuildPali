package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternDistributionBarComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.MicroIconButton;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RulerLabelRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import net.minecraft.util.Identifier;

public class SelectionPanelView {

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        buildSelectionToolOptions(content, onRebuild);
        content.child(buildClearSettingsRow("panel.sel"));
    }

    /**
     * Unified selection work view (used by {@link dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.SectionModal}
     * on compact viewports or command palette): includes selection tool modes and region operations.
     */
    public static void buildSelectionWork(FlowLayout content, Runnable onRebuild) {
        EditorState est = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.work.selection").getString()));
        sizeLine(content, est);
        selectionModeBar(content, est, onRebuild);
        buildSelectionAreaOperations(content, "work.sel");
    }

    private static void buildSelectionAreaOperations(FlowLayout content, String clearPrefix) {
        booleanRow(content);
        modeSection(content);
        FlowLayout clearRow = iconRow(3);
        clearRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, clearPrefix + ".clear",
            Text.translatable("gui.panel.sel.clear"), b -> SelectionCommandHelper.sendClearSelectionCommand())));
        content.child(clearRow);
        filterSection(content);
    }

    private static FlowLayout buildClearSettingsRow(String prefix) {
        FlowLayout row = iconRow(3);
        row.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, prefix + ".clear",
            Text.translatable("gui.panel.sel.clear"), b -> SelectionCommandHelper.sendClearSelectionCommand())));
        row.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, prefix + ".settings",
            Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_GIZMO))));
        return row;
    }

    private static void booleanRow(FlowLayout content) {
        content.child(infoLabel(Text.translatable("gui.panel.sel.boolean_header").getString()));
        FlowLayout boolRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        boolRow.gap(2);
        boolRow.padding(Insets.of(1, 0, 1, 0));
        boolRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("union"), Text.translatable("gui.panel.sel.union").getString(), Text.translatable("gui.panel.sel.union.tip").getString(), false, b -> SelectionCommandHelper.sendSelUnionCommand())));
        boolRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("intersect"), Text.translatable("gui.panel.sel.intersect").getString(), Text.translatable("gui.panel.sel.intersect.tip").getString(), false, b -> SelectionCommandHelper.sendSelIntersectCommand())));
        boolRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("subtract"), Text.translatable("gui.panel.sel.subtract").getString(), Text.translatable("gui.panel.sel.subtract.tip").getString(), false, b -> SelectionCommandHelper.sendSelSubtractCommand())));
        boolRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("chunk"), Text.translatable("gui.panel.sel.chunk").getString(), Text.translatable("gui.panel.sel.chunk.tip").getString(), false, b -> SelectionCommandHelper.sendSelChunkExpandCommand())));
        content.child(boolRow);
    }

    private static void modeSection(FlowLayout content) {
        content.child(infoLabel(Text.translatable("gui.panel.sel.mode").getString()));
        String[][] selModeSpecs = {
            {"cuboid", "gui.panel.sel.mode.cuboid"},
            {"sphere", "gui.panel.shape.sphere"},
            {"cylinder", "gui.panel.shape.cylinder"},
            {"ellipsoid", "gui.panel.shape.ellipsoid"}
        };
        Identifier[] modeIcons = {
            GuiIconResources.CUBE, GuiIconResources.SPHERE, GuiIconResources.CYLINDER, GuiIconResources.ELLIPSOID
        };
        FlowLayout modeRow = iconRow(3);
        for (int i = 0; i < selModeSpecs.length; i++) {
            final String md = selModeSpecs[i][0];
            modeRow.child(w(squareIconBtn(modeIcons[i], 22, "panel.sel.mode." + md,
                Text.translatable(selModeSpecs[i][1]), b -> SelectionCommandHelper.sendSelModeCommand(md))));
        }
        content.child(modeRow);
    }

    private static void filterSection(FlowLayout content) {
        content.child(sectionHeader(Text.translatable("gui.panel.sel.filter").getString()));
        var filterBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(filterBox));
        FlowLayout filterOps = iconRow(3);
        filterOps.child(w(squareIconBtn(GuiIconResources.FILTER, 22, "panel.sel.filter.apply",
            Text.translatable("gui.panel.sel.filter.apply"), b -> GuiEditorPackets.selFilter(filterBox.getText()))));
        filterOps.child(w(squareIconBtn(GuiIconResources.CUT, 22, "panel.sel.trim",
            Text.translatable("gui.panel.sel.trim"),
            b -> GuiEditorPackets.bpCommand("sel trim " + (filterBox.getText().isBlank() ? "#existing" : filterBox.getText().trim())))));
        filterOps.child(w(squareIconBtn(GuiIconResources.SHAPE, 22, "panel.sel.update.shapes",
            Text.translatable("gui.panel.sel.update.shapes"), b -> GuiEditorPackets.bpCommand("edit update shapes"))));
        filterOps.child(w(squareIconBtn(GuiIconResources.FALL, 22, "panel.sel.update.physics",
            Text.translatable("gui.panel.sel.update.physics"), b -> GuiEditorPackets.bpCommand("edit update physics"))));
        filterOps.child(w(squareIconBtn(GuiIconResources.SNOW_DRIFT, 22, "panel.sel.snowsmooth",
            Text.translatable("gui.panel.sel.snowsmooth"), b -> GuiEditorPackets.bpCommand("edit snowsmooth 1"))));
        content.child(filterOps);
    }

    /** The viewport tools whose options are the selection's: box, magic, freehand, lasso, the ruler. */
    public static boolean isSelectionTool(String tool) {
        return "box_select".equals(tool) || "magic_select".equals(tool) || "freehand_select".equals(tool)
            || "lasso_select".equals(tool) || "ruler".equals(tool);
    }

    public static void buildSelectionToolOptions(FlowLayout content, Runnable onRebuild) {
        EditorState est = EditorState.get();
        LeftToolGlobalActionsView.rememberSelectionTool(est.activeTool);
        if (!"ruler".equals(est.activeTool)) sizeLine(content, est);
        selectionModeBar(content, est, onRebuild);
        String tool = est.activeTool == null ? "" : est.activeTool;
        String builder = est.builderTool == null ? "" : est.builderTool;
        if ("ruler".equals(tool)) {
            rulerSection(content, est, onRebuild);
            return;
        }
        if (!builder.isEmpty()) {
            content.child(infoLabel(Text.translatable("gui.panel.sel.builder_hint").getString()));
            return;
        }
        switch (tool) {
            case "box_select" -> content.child(infoLabel(Text.translatable("gui.sel_tool.hint.box").getString()));
            case "magic_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.magic").getString()));
                content.child(infoLabel(Text.translatable("gui.sel_tool.magic.match").getString()));
                FlowLayout matchRow = iconRow(3);
                matchRow.child(w(squareToggleBtn(GuiIconResources.TAG, 22, "panel.sel.magic.same",
                    Text.translatable("gui.sel_tool.magic.same"), () -> !est.magicAnyBlock, b -> {
                        est.magicAnyBlock = false;
                        if (onRebuild != null) onRebuild.run();
                    })));
                matchRow.child(w(squareToggleBtn(GuiIconResources.GRID, 22, "panel.sel.magic.any",
                    Text.translatable("gui.sel_tool.magic.any"), () -> est.magicAnyBlock, b -> {
                        est.magicAnyBlock = true;
                        if (onRebuild != null) onRebuild.run();
                    })));
                content.child(matchRow);
                content.child(infoLabel(Text.translatable("gui.sel_tool.magic.joined").getString()));
                FlowLayout joinRow = iconRow(3);
                joinRow.child(w(squareToggleBtn(GuiIconResources.FACES, 22, "panel.sel.magic.faces",
                    Text.translatable("gui.sel_tool.magic.faces"), () -> !est.magicEdges, b -> {
                        est.magicEdges = false;
                        if (onRebuild != null) onRebuild.run();
                    })));
                joinRow.child(w(squareToggleBtn(GuiIconResources.OUTLINE, 22, "panel.sel.magic.edges",
                    Text.translatable("gui.sel_tool.magic.edges"), () -> est.magicEdges, b -> {
                        est.magicEdges = true;
                        if (onRebuild != null) onRebuild.run();
                    })));
                content.child(joinRow);
                content.child(buildSliderRow(Text.translatable("gui.sel_tool.magic.limit").getString(), 1, 500,
                    Math.clamp(est.magicLimitK, 1, 500), v -> est.magicLimitK = v));
                modeChips(content, est, onRebuild);
            }
            case "freehand_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.freehand").getString()));
                freehandSection(content, est);
                modeChips(content, est, onRebuild);
            }
            case "lasso_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.lasso").getString()));
                modeChips(content, est, onRebuild);
            }
            default -> { }
        }
        // Unified selection area operations directly inside the active Selection Tool panel
        content.child(sectionHeader(Text.translatable("gui.work.selection").getString()));
        buildSelectionAreaOperations(content, "panel.sel");
    }

    private static void selectionModeBar(FlowLayout content, EditorState est, Runnable onRebuild) {
        FlowLayout modeBar = iconRow(3);
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("selection"), 20, "panel.sel.mode.box",
            Text.translatable("gui.panel.tools.box"), () -> "box_select".equals(est.activeTool), b -> {
                est.activateBoxSelectTool();
                LeftToolGlobalActionsView.rememberSelectionTool("box_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("magic"), 20, "panel.sel.mode.magic",
            Text.translatable("gui.panel.tools.magic"), () -> "magic_select".equals(est.activeTool), b -> {
                est.activateMagicSelectTool();
                LeftToolGlobalActionsView.rememberSelectionTool("magic_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("freehand"), 20, "panel.sel.mode.free",
            Text.translatable("gui.panel.tools.free"), () -> "freehand_select".equals(est.activeTool), b -> {
                est.activateFreehandSelectTool();
                LeftToolGlobalActionsView.rememberSelectionTool("freehand_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("lasso"), 20, "panel.sel.mode.lasso",
            Text.translatable("gui.panel.quick.lasso"), () -> "lasso_select".equals(est.activeTool), b -> {
                est.activateLassoTool();
                LeftToolGlobalActionsView.rememberSelectionTool("lasso_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("ruler"), 20, "panel.sel.mode.ruler",
            Text.translatable("gui.panel.tools.ruler"), () -> "ruler".equals(est.activeTool), b -> {
                est.activateRulerTool();
                LeftToolGlobalActionsView.rememberSelectionTool("ruler");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareIconBtn(GuiIconResources.SEARCH, 20, "panel.sel.mode.object_scan",
            Text.translatable("gui.panel.object.scan"), b -> {
                GuiEditorPackets.bpCommand("object scan 32");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareIconBtn(GuiIconResources.CENTER, 20, "panel.sel.mode.object_target",
            Text.translatable("gui.panel.object.target"), b -> {
                GuiEditorPackets.bpCommand("object target");
                if (onRebuild != null) onRebuild.run();
            })));
        content.child(modeBar);
    }

    /** New / add / subtract: what the tool's result does to the selection there is. */
    private static void modeChips(FlowLayout content, EditorState est, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.sel_tool.mode").getString()));
        String[][] mSpecs = {
            {"new", "gui.sel_tool.mode.new"},
            {"add", "gui.sel_tool.mode.add"},
            {"sub", "gui.sel_tool.mode.sub"}
        };
        Identifier[] mIcons = {GuiIconResources.CUBE, GuiIconResources.UNION, GuiIconResources.SUBTRACT};
        String cur = ("add".equals(est.selToolMode) || "sub".equals(est.selToolMode)) ? est.selToolMode : "new";
        FlowLayout mRow = iconRow(3);
        for (int i = 0; i < mSpecs.length; i++) {
            final String md = mSpecs[i][0];
            mRow.child(w(squareToggleBtn(mIcons[i], 22, "panel.sel.tool_mode." + md,
                Text.translatable(mSpecs[i][1]), () -> md.equals(cur), b -> {
                    est.selToolMode = md;
                    if (onRebuild != null) onRebuild.run();
                })));
        }
        content.child(mRow);
    }

    private static void rulerSection(FlowLayout content, EditorState est, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.ruler.header").getString()));
        content.child(liveInfoLabel(() -> {
            if (est.rulerA == null) return Text.translatable("gui.panel.ruler.hint").getString();
            var b = RulerLabelRenderer.otherEnd(est);
            return b == null ? Text.translatable("gui.panel.ruler.hint").getString() : EditorState.rulerReadout(est.rulerA, b);
        }));
        if (est.rulerA != null || est.rulerB != null) {
            FlowLayout resetRow = iconRow(3);
            resetRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 20, "panel.ruler.reset",
                Text.translatable("gui.panel.ruler.reset"), b -> {
                    est.activateRulerTool();
                    if (onRebuild != null) onRebuild.run();
                })));
            content.child(resetRow);
        }
    }

    /** "W x H x D (N blocks)" of the selection, read as it is drawn (it follows a box being dragged). */
    private static void sizeLine(FlowLayout content, EditorState est) {
        content.child(liveInfoLabel(() -> sizeText(est)));
    }

    public static String sizeText(EditorState est) {
        if (est.selectionPos1 == null || est.selectionPos2 == null) return Text.translatable("gui.work.no_selection").getString();
        int w = Math.abs(est.selectionPos2.getX() - est.selectionPos1.getX()) + 1;
        int h = Math.abs(est.selectionPos2.getY() - est.selectionPos1.getY()) + 1;
        int d = Math.abs(est.selectionPos2.getZ() - est.selectionPos1.getZ()) + 1;
        long vol = (long) w * h * d;
        String s = GuiText.tr("gui.panel.sel.vol_format", w, h, d, vol).getString();
        int n = SelectionShapeStore.size();
        return n > 0 ? s + "  ·  " + GuiText.tr("gui.panel.sel.set_count", n).getString() : s;
    }

    private static void freehandSection(FlowLayout content, EditorState est) {
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.freehand_radius").getString(), 1, 16,
            Math.clamp(est.freehandRadius, 1, 16), v -> est.freehandRadius = v));
    }

    public static void buildPatternView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.pattern.panel_header").getString()));

        var model = new BlockPatternModel();
        var state = WorldEditorPanelState.get();
        if (state != null) {
            String expr = state.buildPatternExpr();
            if (expr != null && !expr.isBlank()) {
                model.loadFromPatternString(expr);
            }
        }

        content.child(PatternDistributionBarComponent.create(model, 14));

        var patBox = Components.textBox(Sizing.fill(100), model.toPatternString());
        content.child(w(patBox));

        FlowLayout patRow = iconRow(3);
        patRow.child(w(squareIconBtn(GuiIconResources.PALETTE, 22, "panel.pattern.open_editor",
            Text.translatable("gui.pattern.btn.open_editor"), b -> {
                if (mainScreen != null) mainScreen.modals().openPatternModal();
            })));
        patRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.pattern.set",
            Text.translatable("gui.pattern.btn.set_pattern"), b -> EditCommandHelper.sendSetCommand(patBox.getText()))));
        patRow.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "panel.pattern.settings",
            Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_GIZMO))));
        content.child(patRow);
    }

    public static void buildMaskView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.panel.mask.expr").getString()));
        var maskBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(maskBox));
        FlowLayout maskRow = iconRow(3);
        maskRow.child(w(squareIconBtn(GuiIconResources.FILTER, 22, "panel.mask.set",
            Text.translatable("gui.panel.mask.btn_set"), b -> EditCommandHelper.sendGlobalMaskCommand(maskBox.getText()))));
        maskRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.mask.clear",
            Text.translatable("gui.panel.mask.btn_clear"), b -> EditCommandHelper.sendGlobalMaskCommand(""))));
        maskRow.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "panel.mask.settings",
            Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_GIZMO))));
        content.child(maskRow);
    }
}
