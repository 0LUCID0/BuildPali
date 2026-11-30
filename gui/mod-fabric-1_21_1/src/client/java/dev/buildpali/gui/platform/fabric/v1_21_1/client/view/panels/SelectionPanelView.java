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
        // (the selection's size: the bottom bar's)
        selectionModeBar(content, est, onRebuild);
        buildSelectionAreaOperations(content, "work.sel");
    }

    private static void buildSelectionAreaOperations(FlowLayout content, String clearPrefix) {
        booleanRow(content, clearPrefix);
        refineSection(content);
        filterSection(content);
    }

    /** How far the reshape buttons reach (grow, shrink, smooth, distort), kept while the editor is open. */
    private static int refineAmount = 2;

    /**
     * Reshaping the selection, whatever its shape (/bp sel refine): grow, shrink, smooth, distort by the amount, the
     * box round it, its convex hull. Only the selection changes, not the blocks.
     */
    private static void refineSection(FlowLayout content) {
        content.child(sectionHeader(Text.translatable("gui.panel.sel.refine").getString()));
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.refine.amount").getString(), 1,
            dev.buildpali.core.logic.edit.SelectionRefine.MAX_AMOUNT, refineAmount, v -> refineAmount = v));
        FlowLayout row = iconGrid(3);
        String[] ops = { "grow", "shrink", "smooth", "distort", "bbox", "hull" };
        Identifier[] icons = { GuiIconResources.OUTSET, GuiIconResources.INSET, GuiIconResources.SMOOTH,
            GuiIconResources.DISTORT, GuiIconResources.REGION, GuiIconResources.WELD };
        for (int i = 0; i < ops.length; i++) {
            final String op = ops[i];
            row.child(w(squareIconBtn(icons[i], 22, "panel.sel.refine." + op,
                Text.translatable("gui.panel.sel.refine." + op), b -> {
                    String cmd = switch (op) {
                        case "grow", "shrink" -> "sel refine " + op + " " + refineAmount;
                        case "smooth" -> "sel refine smooth " + refineAmount + " 50";
                        case "distort" -> "sel refine distort 8 " + refineAmount;
                        default -> "sel refine " + op;
                    };
                    GuiEditorPackets.bpCommand(cmd);
                })));
        }
        content.child(row);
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

    private static void booleanRow(FlowLayout content, String clearPrefix) {
        content.child(infoLabel(Text.translatable("gui.panel.sel.boolean_header").getString()));
        FlowLayout boolRow = iconGrid(3);   // the grid every icon row here uses: the same columns down the panel
        // modes for the next selection made (new, add to, intersect with, take from the one there is): they ran a
        // union of two boxes that needed a region stored by hand first, which nothing here did
        EditorState est = EditorState.get();
        String cur = est.selToolMode == null ? "new" : est.selToolMode;
        String[][] ops = { { "new", "cube", "gui.sel_tool.mode.new", "gui.panel.sel.new.tip" },
            { "add", "union", "gui.panel.sel.union", "gui.panel.sel.union.tip" },
            { "intersect", "intersect", "gui.panel.sel.intersect", "gui.panel.sel.intersect.tip" },
            { "sub", "subtract", "gui.panel.sel.subtract", "gui.panel.sel.subtract.tip" } };
        // icons only, as the shape row: the names are in the tooltips (the labels under them were cut to "Unio", "Subt")
        for (String[] o : ops) {
            boolRow.child(w(squareToggleBtn(GuiIconResources.icon16(o[1]), 22, "panel.sel.op." + o[0],
                Text.literal(Text.translatable(o[2]).getString() + ": " + Text.translatable(o[3]).getString()),
                () -> o[0].equals(cur), b -> {
                    est.selToolMode = o[0];
                    if (net.minecraft.client.MinecraftClient.getInstance().currentScreen
                            instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen scr) {
                        scr.rebuildAllDockTabs();
                    }
                })));
        }
        // clearing the selection sits with the modes (it was a row of its own under them)
        boolRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, clearPrefix + ".clear",
            Text.translatable("gui.panel.sel.clear"), b -> SelectionCommandHelper.sendClearSelectionCommand())));
        content.child(boolRow);
    }

    private static void modeSection(FlowLayout content) {
        content.child(infoLabel(Text.translatable("gui.panel.sel.mode").getString()));
        String[][] selModeSpecs = {
            {"cuboid", "gui.panel.sel.mode.cuboid"},
            {"sphere", "gui.panel.shape.sphere"},
            {"cylinder", "gui.panel.shape.cylinder"},
            {"ellipsoid", "gui.panel.shape.ellipsoid"},
            {"chunk", "gui.panel.sel.chunk"}
        };
        Identifier[] modeIcons = {
            GuiIconResources.CUBE, GuiIconResources.SPHERE, GuiIconResources.CYLINDER, GuiIconResources.ELLIPSOID,
            GuiIconResources.icon16("chunk")
        };
        // wraps in a narrow dock (chunk, the fifth, was cut off)
        FlowLayout modeRow = iconGrid(3);
        for (int i = 0; i < selModeSpecs.length; i++) {
            final String md = selModeSpecs[i][0];
            // a toggle: the mode on shows (they were plain buttons, nothing said which mode a box select would make)
            modeRow.child(w(squareToggleBtn(modeIcons[i], 22, "panel.sel.mode." + md,
                Text.translatable(selModeSpecs[i][1]),
                () -> md.equals(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState.get().selectionMode),
                b -> SelectionCommandHelper.sendSelModeCommand(md))));
        }
        content.child(modeRow);
    }

    private static void filterSection(FlowLayout content) {
        content.child(sectionHeader(Text.translatable("gui.panel.sel.filter").getString()));
        // the mask field every mask uses (as the pattern field): a bar of its conditions, click to type, the builder
        content.child(MaskFieldView.createBound(null, "panel.sel.filter", () -> filterText, v -> filterText = v));
        FlowLayout filterOps = iconGrid(3);
        filterOps.child(w(squareIconBtn(GuiIconResources.FILTER, 22, "panel.sel.filter.apply",
            Text.translatable("gui.panel.sel.filter.apply"), b -> GuiEditorPackets.selFilter(filterText))));
        filterOps.child(w(squareIconBtn(GuiIconResources.CUT, 22, "panel.sel.trim",
            Text.translatable("gui.panel.sel.trim"),
            b -> GuiEditorPackets.bpCommand("sel trim " + (filterText.isBlank() ? "#existing" : filterText.trim())))));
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
        // (the selection's size is the bottom bar's: it was said twice, here as "Region: ...")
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
            case "box_select" -> {
                // a box (and chunks) goes corner to corner; a sphere, cylinder or ellipsoid from its centre outward
                String m = est.selectionMode;
                boolean fromCentre = "sphere".equals(m) || "cylinder".equals(m) || "ellipsoid".equals(m);
                content.child(infoLabel(Text.translatable(fromCentre ? "gui.sel_tool.hint.box_shape" : "gui.sel_tool.hint.box").getString()));
                // what the box select makes (it alone reads it): box, sphere, cylinder, ellipsoid, whole chunks. It was
                // a section of its own under the selection, read as if every tool took it
                modeSection(content);
            }
            case "magic_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.magic").getString()));
                // what joins: the same block (any state), the same state, any solid block, any block
                FlowLayout matchRow = iconRow(3);
                String[][] compares = { { "block", "same" }, { "state", "state" }, { "solid", "solid" } };
                Identifier[] compareIcons = { GuiIconResources.TAG, GuiIconResources.FACING_DIR, GuiIconResources.SOLID };
                for (int i = 0; i < compares.length; i++) {
                    final String c = compares[i][0];
                    matchRow.child(w(squareToggleBtn(compareIcons[i], 22, "panel.sel.magic." + compares[i][1],
                        Text.translatable("gui.sel_tool.magic." + compares[i][1]),
                        () -> !est.magicAnyBlock && c.equals(est.magicCompare), b -> {
                            est.magicAnyBlock = false;
                            est.magicCompare = c;
                            if (onRebuild != null) onRebuild.run();
                        })));
                }
                matchRow.child(w(squareToggleBtn(GuiIconResources.GRID, 22, "panel.sel.magic.any",
                    Text.translatable("gui.sel_tool.magic.any"), () -> est.magicAnyBlock, b -> {
                        est.magicAnyBlock = true;
                        if (onRebuild != null) onRebuild.run();
                    })));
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
                // which blocks and how they join, side by side when the dock is wide enough (one under the other when not)
                FlowLayout groups = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
                groups.gap(10);
                groups.child(labelledGroup(Text.translatable("gui.sel_tool.magic.match").getString(), matchRow));
                groups.child(labelledGroup(Text.translatable("gui.sel_tool.magic.joined").getString(), joinRow));
                // where it may go: the surface only, up or down only from the click (each a toggle; up and down exclude)
                FlowLayout whereRow = iconRow(3);
                whereRow.child(w(squareToggleBtn(GuiIconResources.SURFACE, 22, "panel.sel.magic.surface",
                    Text.translatable("gui.sel_tool.magic.surface"), () -> est.magicSurface, b -> {
                        est.magicSurface = !est.magicSurface;
                        if (onRebuild != null) onRebuild.run();
                    })));
                whereRow.child(w(squareToggleBtn(GuiIconResources.ARROW_UP, 22, "panel.sel.magic.up",
                    Text.translatable("gui.sel_tool.magic.up"), () -> "up".equals(est.magicDir), b -> {
                        est.magicDir = "up".equals(est.magicDir) ? "all" : "up";
                        if (onRebuild != null) onRebuild.run();
                    })));
                whereRow.child(w(squareToggleBtn(GuiIconResources.ARROW_DOWN, 22, "panel.sel.magic.down",
                    Text.translatable("gui.sel_tool.magic.down"), () -> "down".equals(est.magicDir), b -> {
                        est.magicDir = "down".equals(est.magicDir) ? "all" : "down";
                        if (onRebuild != null) onRebuild.run();
                    })));
                groups.child(labelledGroup(Text.translatable("gui.sel_tool.magic.where").getString(), whereRow));
                content.child(groups);
                content.child(buildSliderRow(Text.translatable("gui.sel_tool.magic.range").getString(), 1,
                    dev.buildpali.core.logic.edit.FuzzySelector.MAX_RANGE,
                    Math.clamp(est.magicRange, 1, dev.buildpali.core.logic.edit.FuzzySelector.MAX_RANGE), v -> est.magicRange = v));
                content.child(buildSliderRow(Text.translatable("gui.sel_tool.magic.limit").getString(), 1, 500,
                    Math.clamp(est.magicLimitK, 1, 500), v -> est.magicLimitK = v));
                // (new / add / subtract / intersect: the one "next selection" row, for every tool)
            }
            case "freehand_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.freehand").getString()));
                freehandSection(content, est);
                // (new / add / subtract / intersect: the one "next selection" row, for every tool)
            }
            case "lasso_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.lasso").getString()));
                // (new / add / subtract / intersect: the one "next selection" row, for every tool)
            }
            default -> { }
        }
        // Unified selection area operations directly inside the active Selection Tool panel
        content.child(sectionHeader(Text.translatable("gui.work.selection").getString()));
        buildSelectionAreaOperations(content, "panel.sel");
    }

    private static void selectionModeBar(FlowLayout content, EditorState est, Runnable onRebuild) {
        FlowLayout modeBar = iconGrid(3);
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("selection"), 22, "panel.sel.mode.box",
            Text.translatable("gui.panel.tools.box"), () -> "box_select".equals(est.activeTool), b -> {
                est.activateBoxSelectTool();
                LeftToolGlobalActionsView.rememberSelectionTool("box_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("magic"), 22, "panel.sel.mode.magic",
            Text.translatable("gui.panel.tools.magic"), () -> "magic_select".equals(est.activeTool), b -> {
                est.activateMagicSelectTool();
                LeftToolGlobalActionsView.rememberSelectionTool("magic_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("freehand"), 22, "panel.sel.mode.free",
            Text.translatable("gui.panel.tools.free"), () -> "freehand_select".equals(est.activeTool), b -> {
                est.activateFreehandSelectTool();
                LeftToolGlobalActionsView.rememberSelectionTool("freehand_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("lasso"), 22, "panel.sel.mode.lasso",
            Text.translatable("gui.panel.quick.lasso"), () -> "lasso_select".equals(est.activeTool), b -> {
                est.activateLassoTool();
                LeftToolGlobalActionsView.rememberSelectionTool("lasso_select");
                if (onRebuild != null) onRebuild.run();
            })));
        modeBar.child(w(squareToggleBtn(GuiIconResources.icon16("ruler"), 22, "panel.sel.mode.ruler",
            Text.translatable("gui.panel.tools.ruler"), () -> "ruler".equals(est.activeTool), b -> {
                est.activateRulerTool();
                LeftToolGlobalActionsView.rememberSelectionTool("ruler");
                if (onRebuild != null) onRebuild.run();
            })));
        // (object scan and target pick are the object panel's: they make objects, not a selection)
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
        // the measurement itself is on the line in the viewport (RulerLabelRenderer); here only how to use it, until
        // the first click (it said the same numbers twice, here and on the line)
        content.child(liveInfoLabel(() -> est.rulerA == null ? Text.translatable("gui.panel.ruler.hint").getString() : ""));
        if (est.rulerA != null || est.rulerB != null) {
            FlowLayout resetRow = iconRow(3);
            resetRow.child(w(squareIconBtn(GuiIconResources.REFRESH, 22, "panel.ruler.reset",
                Text.translatable("gui.panel.ruler.reset"), b -> {
                    est.activateRulerTool();
                    if (onRebuild != null) onRebuild.run();
                })));
            content.child(resetRow);
        }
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

    /** The filter's and the mask field's texts, kept while the editor is open (a panel built again keeps them). */
    private static String filterText = "#solid", maskText = "#solid";

    /** A label over its row of buttons, as wide as they are (to sit beside another group). */
    private static FlowLayout labelledGroup(String label, FlowLayout row) {
        FlowLayout g = Containers.verticalFlow(Sizing.content(), Sizing.content());
        g.padding(Insets.of(1, 0, 3, 0));
        g.child(Components.label(Text.literal(label)).color(io.wispforest.owo.ui.core.Color.ofArgb(
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(
                dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT_MUTED))));
        g.child(row);
        return g;
    }

    private static void freehandSection(FlowLayout content, EditorState est) {
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.freehand_radius").getString(), 1, 16,
            Math.clamp(est.freehandRadius, 1, 16), v -> est.freehandRadius = v));
    }

    public static void buildPatternView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(MaterialFieldView.create(Text.translatable("gui.pattern.panel_header").getString()));

        FlowLayout patRow = iconRow(3);
        patRow.child(w(squareIconBtn(GuiIconResources.CHECK, 22, "panel.pattern.set",
            Text.translatable("gui.pattern.btn.set_pattern"),
            b -> EditCommandHelper.sendSetCommand(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get()))));
        patRow.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "panel.pattern.settings",
            Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_GIZMO))));
        content.child(patRow);
    }

    public static void buildMaskView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(MaskFieldView.createBound(Text.translatable("gui.panel.mask.expr").getString(), "panel.mask",
            () -> maskText, v -> maskText = v));
        FlowLayout maskRow = iconRow(3);
        maskRow.child(w(squareIconBtn(GuiIconResources.FILTER, 22, "panel.mask.set",
            Text.translatable("gui.panel.mask.btn_set"), b -> EditCommandHelper.sendGlobalMaskCommand(maskText))));
        maskRow.child(w(squareIconBtn(GuiIconResources.CLEAR, 22, "panel.mask.clear",
            Text.translatable("gui.panel.mask.btn_clear"), b -> EditCommandHelper.sendGlobalMaskCommand(""))));
        maskRow.child(w(squareIconBtn(GuiIconResources.SETTINGS, 22, "panel.mask.settings",
            Text.translatable("gui.panel.edit.settings_btn"), b -> BuildPaliOwoMainScreen.openSettings(
                BuildPaliSettingsModal.CAT_BUILD,
                BuildingSettingsPanel.SEC_GIZMO))));
        content.child(maskRow);
    }
}
