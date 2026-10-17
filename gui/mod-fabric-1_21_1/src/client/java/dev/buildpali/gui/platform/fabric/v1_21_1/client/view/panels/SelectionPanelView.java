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

public class SelectionPanelView {

    /** The panel's typed angle and axis for "rotate the selection" (kept across rebuilds). */
    static String rotateAngle = "22.5";
    static String rotateAxis = "y";

    public static void buildSelectionView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        EditorState est = EditorState.get();
        if ("ruler".equals(est.activeTool)) rulerSection(content, est, onRebuild);
        else sizeLine(content, est);

        booleanRow(content);
        adjustSection(content);
        modeSection(content);
        rotateSection(content, est);
        freehandSection(content, est);
        filterSection(content);

        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.clear").getString(), b -> SelectionCommandHelper.sendClearSelectionCommand()));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD, dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel.SEC_GIZMO)));
    }

    /**
     * What you do to the selection with no tool on: its size, booleans, grow / shrink, mode, inset / outset, clear,
     * filter / trim and the update and snow buttons.
     */
    public static void buildSelectionWork(FlowLayout content, Runnable onRebuild) {
        EditorState est = EditorState.get();
        content.child(sectionHeader(Text.translatable("gui.work.selection").getString()));
        sizeLine(content, est);
        booleanRow(content);
        adjustSection(content);
        modeSection(content);
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.clear").getString(), b -> SelectionCommandHelper.sendClearSelectionCommand()));
        filterSection(content);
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
        String[] selModes = { "cuboid", "sphere", "cylinder", "ellipsoid" };
        content.child(optionChips(new String[]{
            Text.translatable("gui.panel.sel.mode.cuboid").getString(),
            Text.translatable("gui.panel.shape.sphere").getString(),
            Text.translatable("gui.panel.shape.cylinder").getString(),
            Text.translatable("gui.panel.shape.ellipsoid").getString()
        }, i -> SelectionCommandHelper.sendSelModeCommand(selModes[Math.min(i, selModes.length - 1)])));
        var selState = WorldEditorPanelState.get();
        content.child(buildSliderRow(Text.translatable("gui.panel.sel.amount").getString(), 1, 16,
            selState != null ? Math.clamp(selState.selShiftAmount, 1, 16) : 1,
            v -> { if (selState != null) selState.selShiftAmount = v; }));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sel.inset_btn").getString(), b -> {
                int amt = selState != null ? Math.clamp(selState.selShiftAmount, 1, 16) : 1;
                SelectionCommandHelper.sendSelInsetCommand(amt);
            },
            Text.translatable("gui.panel.sel.outset_btn").getString(), b -> {
                int amt = selState != null ? Math.clamp(selState.selShiftAmount, 1, 16) : 1;
                SelectionCommandHelper.sendSelOutsetCommand(amt);
            }
        ));
    }

    private static void filterSection(FlowLayout content) {
        content.child(sectionHeader(Text.translatable("gui.panel.sel.filter").getString()));
        var filterBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(filterBox));
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.filter.apply").getString(),
            b -> GuiEditorPackets.selFilter(filterBox.getText())));
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.trim").getString(),
            b -> GuiEditorPackets.bpCommand("sel trim " + (filterBox.getText().isBlank() ? "#existing" : filterBox.getText().trim()))));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.sel.update.shapes").getString(), b -> GuiEditorPackets.bpCommand("edit update shapes"),
            Text.translatable("gui.panel.sel.update.physics").getString(), b -> GuiEditorPackets.bpCommand("edit update physics")));
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.snowsmooth").getString(),
            b -> GuiEditorPackets.bpCommand("edit snowsmooth 1")));
    }

    /** The viewport tools whose options are the selection's: box, magic, freehand, lasso, the ruler. */
    public static boolean isSelectionTool(String tool) {
        return "box_select".equals(tool) || "magic_select".equals(tool) || "freehand_select".equals(tool)
            || "lasso_select".equals(tool) || "ruler".equals(tool);
    }

    public static void buildSelectionToolOptions(FlowLayout content, Runnable onRebuild) {
        EditorState est = EditorState.get();
        String tool = est.activeTool == null ? "" : est.activeTool;
        String builder = est.builderTool == null ? "" : est.builderTool;
        if ("ruler".equals(tool)) {
            rulerSection(content, est, onRebuild);
            return;
        }
        sizeLine(content, est);
        if (!builder.isEmpty()) {
            if ("rotate".equals(builder)) rotateSection(content, est);
            else content.child(infoLabel(Text.translatable("gui.panel.sel.builder_hint").getString()));
            return;
        }
        switch (tool) {
            case "box_select" -> content.child(infoLabel(Text.translatable("gui.sel_tool.hint.box").getString()));
            case "magic_select" -> {
                content.child(infoLabel(Text.translatable("gui.sel_tool.hint.magic").getString()));
                content.child(infoLabel(Text.translatable("gui.sel_tool.magic.match").getString()));
                content.child(optionChips(new String[]{Text.translatable("gui.sel_tool.magic.same").getString(),
                    Text.translatable("gui.sel_tool.magic.any").getString()}, est.magicAnyBlock ? 1 : 0, i -> {
                        est.magicAnyBlock = i == 1;
                        if (onRebuild != null) onRebuild.run();
                    }));
                content.child(infoLabel(Text.translatable("gui.sel_tool.magic.joined").getString()));
                content.child(optionChips(new String[]{Text.translatable("gui.sel_tool.magic.faces").getString(),
                    Text.translatable("gui.sel_tool.magic.edges").getString()}, est.magicEdges ? 1 : 0, i -> {
                        est.magicEdges = i == 1;
                        if (onRebuild != null) onRebuild.run();
                    }));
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
    }

    /** New / add / subtract: what the tool's result does to the selection there is. */
    private static void modeChips(FlowLayout content, EditorState est, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.sel_tool.mode").getString()));
        String[] modes = {"new", "add", "sub"};
        int at = "add".equals(est.selToolMode) ? 1 : "sub".equals(est.selToolMode) ? 2 : 0;
        content.child(optionChips(new String[]{Text.translatable("gui.sel_tool.mode.new").getString(),
            Text.translatable("gui.sel_tool.mode.add").getString(), Text.translatable("gui.sel_tool.mode.sub").getString()}, at, i -> {
                est.selToolMode = modes[Math.clamp(i, 0, 2)];
                if (onRebuild != null) onRebuild.run();
            }));
    }

    private static void rulerSection(FlowLayout content, EditorState est, Runnable onRebuild) {
        content.child(sectionHeader(Text.translatable("gui.panel.ruler.header").getString()));
        content.child(liveInfoLabel(() -> {
            if (est.rulerA == null) return Text.translatable("gui.panel.ruler.hint").getString();
            var b = dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RulerLabelRenderer.otherEnd(est);
            return b == null ? Text.translatable("gui.panel.ruler.hint").getString() : "§f" + EditorState.rulerReadout(est.rulerA, b);
        }));
        if (est.rulerA != null || est.rulerB != null) {
            content.child(fullWidthBtn(Text.translatable("gui.panel.ruler.reset").getString(), b -> {
                est.activateRulerTool();
                if (onRebuild != null) onRebuild.run();
            }));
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
        int n = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore.size();
        return n > 0 ? s + "  ·  " + GuiText.tr("gui.panel.sel.set_count", n).getString() : s;
    }

    private static void adjustSection(FlowLayout content) {
        content.child(infoLabel(Text.translatable("gui.panel.sel.adjust_header").getString()));
        FlowLayout adjRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(28));
        adjRow.gap(2);
        adjRow.padding(Insets.of(1, 0, 1, 0));
        adjRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("contract"), "-5", Text.translatable("gui.panel.sel.contract_5").getString(), false, b -> SelectionCommandHelper.sendContractCommand(5))));
        adjRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("contract"), "-1", Text.translatable("gui.panel.sel.contract_1").getString(), false, b -> SelectionCommandHelper.sendContractCommand(1))));
        adjRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("expand"), "+1", Text.translatable("gui.panel.sel.expand_1").getString(), false, b -> SelectionCommandHelper.sendExpandCommand(1))));
        adjRow.child(w(MicroIconButton.icon(GuiIconResources.icon16("expand"), "+5", Text.translatable("gui.panel.sel.expand_5").getString(), false, b -> SelectionCommandHelper.sendExpandCommand(5))));
        content.child(adjRow);
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.expandvert").getString(), b -> SelectionCommandHelper.sendSelExpandVertCommand()));
    }

    private static void rotateSection(FlowLayout content, EditorState est) {
        content.child(infoLabel(Text.translatable("gui.panel.sel.rotate_angle").getString()));
        var angleBox = Components.textBox(Sizing.fill(100), rotateAngle);
        angleBox.onChanged().subscribe(t -> rotateAngle = t);
        content.child(w(angleBox));
        content.child(infoLabel(Text.translatable("gui.panel.sel.rotate_axis").getString()));
        String[] axes = {"y", "x", "z"};
        content.child(optionChips(new String[]{"Y", "X", "Z"}, i -> rotateAxis = axes[Math.min(i, 2)]));
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.rotate_apply").getString(), b -> {
            double deg;
            try {
                deg = Double.parseDouble(angleBox.getText().trim());
            } catch (NumberFormatException e) {
                est.showToast(Text.translatable("gui.panel.sel.rotate_bad", angleBox.getText()).getString(), true);
                return;
            }
            if (!Double.isFinite(deg) || deg % 360 == 0) return;
            GuiEditorPackets.op("rotate_sel", dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabDragController.formatDegrees(deg),
                (int) Math.round(deg), rotateAxis, "");
        }));
        content.child(fullWidthBtn(Text.translatable("gui.panel.sel.rotate_display").getString(), b -> {
            double deg;
            try {
                deg = Double.parseDouble(angleBox.getText().trim());
            } catch (NumberFormatException e) {
                est.showToast(Text.translatable("gui.panel.sel.rotate_bad", angleBox.getText()).getString(), true);
                return;
            }
            if (!Double.isFinite(deg)) return;
            GuiEditorPackets.op("rotate_display", dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabDragController.formatDegrees(deg),
                (int) Math.round(deg), rotateAxis, "");
        }));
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

        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.open_editor").getString(), b -> {
            if (mainScreen != null) mainScreen.modals().openPatternModal();
        }));

        var patBox = Components.textBox(Sizing.fill(100), model.toPatternString());
        content.child(w(patBox));

        content.child(fullWidthBtn(Text.translatable("gui.pattern.btn.set_pattern").getString(), b -> EditCommandHelper.sendSetCommand(patBox.getText())));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD, dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel.SEC_GIZMO)));
    }

    public static void buildMaskView(FlowLayout content, BuildPaliOwoMainScreen mainScreen, Runnable onRebuild) {
        content.child(infoLabel(Text.translatable("gui.panel.mask.expr").getString()));
        var maskBox = Components.textBox(Sizing.fill(100), "#solid");
        content.child(w(maskBox));
        content.child(halfBtnRow(
            Text.translatable("gui.panel.mask.btn_set").getString(), b -> EditCommandHelper.sendGlobalMaskCommand(maskBox.getText()),
            Text.translatable("gui.panel.mask.btn_clear").getString(), b -> EditCommandHelper.sendGlobalMaskCommand("")
        ));
        content.child(fullWidthBtn(Text.translatable("gui.panel.edit.settings_btn").getString(), b -> BuildPaliOwoMainScreen.openSettings(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD, dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel.SEC_GIZMO)));
    }
}
