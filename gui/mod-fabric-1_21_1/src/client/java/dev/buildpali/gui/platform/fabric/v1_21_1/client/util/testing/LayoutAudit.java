package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.DockLayoutState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.container.StackLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.ParentComponent;
import io.wispforest.owo.ui.core.Positioning;
import net.minecraft.client.MinecraftClient;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.LOGGER;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.ActivitySidebarLayoutCalculator;

/**
 * -PeditorTestFlag=layout: every dock panel and modal at several window sizes and GUI scales, each laid out and
 * measured. Four things are written down, per screen size and per panel or modal (what the bare editor already has
 * is written once, under "editor"):
 * <ul>
 *   <li>off screen: a component reaching past the screen's edge;</li>
 *   <li>overflow: a component reaching past its parent (the scrolling axis of a scroll area excepted);</li>
 *   <li>overlap: two children of one flow on top of each other (stacks and placed children excepted: that's what
 *       they're for);</li>
 *   <li>clipped: a button's or a fixed-width label's text wider than it (levers trim with an ellipsis: excepted).</li>
 * </ul>
 * The report is mc-run/editor-layout-report.txt.
 */
public final class LayoutAudit {

    private LayoutAudit() {}

    private static final boolean LAYOUT = Boolean.getBoolean("buildpali.editorTest.layout");
    /**
     * -PeditorTestFlag=layoutTools: each tool of the left dock's grid, with each choice of its first options row
     * ({@link #toolOptions}), with the dock at its narrowest and its widest (the right dock shut so the widest fits),
     * measured and shot at the top and scrolled to the bottom.
     */
    private static final boolean TOOLS = Boolean.getBoolean("buildpali.editorTest.layoutTools");
    private static final boolean SHOTS = Boolean.getBoolean("buildpali.editorTest.layoutShots") || TOOLS;

    /** Window size and the editor's GUI scale (0: auto); the scaled size (what the GUI lays out in) is reported. */
    private record Size(int w, int h, double scale) {}

    /** Auto on three windows (what users get), then forced scales down to the smallest the windows allow. */
    private static final Size[] SIZES = TOOLS
        ? new Size[] { new Size(1920, 1080, 2.0) }
        : (!LAYOUT && SHOTS)
        ? new Size[] {
            new Size(854, 480, 0.0),
            new Size(854, 480, 2.0),
            new Size(1280, 720, 0.0),
            new Size(1920, 1080, 2.0)
        }
        : new Size[] {
            new Size(854, 480, 0.0), new Size(1280, 720, 0.0), new Size(1920, 1080, 0.0),
            new Size(854, 480, 2.0), new Size(1280, 720, 3.0), new Size(1920, 1080, 4.0), new Size(1920, 1080, 2.0),
        };

    public record Target(String name, Consumer<BuildPaliOwoMainScreen> open) {}

    public static List<Target> targets() {
        List<Target> out = new ArrayList<>();
        if (TOOLS) {
            int[] widths = {ActivitySidebarLayoutCalculator.MIN_DOCK_WIDTH, ActivitySidebarLayoutCalculator.MAX_DOCK_WIDTH};
            String[] tags = {"min", "max"};
            for (String[] opt : toolOptions()) {
                String tool = opt[0], sub = opt[1];
                String name = tool.substring(tool.indexOf('.') + 1).replace('.', '-') + "."
                    + sub.substring(sub.lastIndexOf('.') + 1);
                for (int i = 0; i < widths.length; i++) {
                    int w = widths[i];
                    out.add(new Target(name + "@" + tags[i], scr -> openToolOption(scr, tool, sub, w)));
                }
            }
            return out;
        }
        if (!LAYOUT && SHOTS) {
            for (var act : RightActivity.values()) {
                for (DockablePanel.PanelType type : act.getPanelTypes()) {
                    out.add(new Target("right-" + type.name(), scr -> scr.activateRightPanel(type)));
                }
            }
            out.add(new Target("left-TOOLS", scr -> {
                var sb = scr.getActivitySidebarManager();
                if (sb != null) sb.ensureLeftDockVisible();
                scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                scr.refreshLayoutAndDocks();
            }));
            out.add(new Target("modal-pattern", scr -> scr.modals().openPatternModal()));
            out.add(new Target("modal-settings-1", scr -> scr.modals().openSettingsModal(1)));
            out.add(new Target("modal-job-monitor", scr -> scr.modals().openJobMonitorModal()));
            out.add(new Target("modal-keybind-sheet", scr -> scr.modals().openKeybindCheatSheetModal()));
            out.add(new Target("modal-decision", scr -> scr.modals().openDecisionModal("Title", "A headline that is a little long",
                "Detail line one", "Detail line two", "Confirm", "Cancel", 0xFF4A9EFF, () -> { }, () -> { })));
            return out;
        }
        for (DockablePanel.PanelType type : DockablePanel.PanelType.values()) {
            out.add(new Target("panel " + type.name(), scr -> {
                if (type == DockablePanel.PanelType.WORLD) {
                    WorldPanelView.setDialOpen(false);
                    WorldPanelView.setDetail(null);
                }
                scr.activateRightPanel(type);
            }));
        }
        out.add(new Target("world sub: clock", scr -> {
            WorldPanelView.setDetail(null);
            WorldPanelView.setDialOpen(true);
            scr.activateRightPanel(DockablePanel.PanelType.WORLD);
        }));
        for (String sub : new String[]{"bed", "farm", "mobs", "server", "steve"}) {
            out.add(new Target("world sub: " + sub, scr -> {
                WorldPanelView.setDialOpen(false);
                WorldPanelView.setDetail(sub);
                scr.activateRightPanel(DockablePanel.PanelType.WORLD);
            }));
        }
        out.add(new Target("dock split: WORLD+MONITORING", scr -> {
            resetTargetState(scr);
            DockLayoutState.get().setRightSplitBottom(DockablePanel.PanelType.MONITORING, DockablePanel.PanelType.WORLD);
            scr.activateRightPanel(DockablePanel.PanelType.WORLD);
        }));
        out.add(new Target("dock move: WORLD on left", scr -> {
            resetTargetState(scr);
            scr.activateRightPanel(DockablePanel.PanelType.WORLD);
            scr.pinPanelToLeft(DockablePanel.PanelType.WORLD);
        }));
        out.add(new Target("dock float: WORLD detached", scr -> {
            resetTargetState(scr);
            scr.activateRightPanel(DockablePanel.PanelType.WORLD);
            scr.toggleFloatRightPanel(DockablePanel.PanelType.WORLD);
        }));
        out.add(new Target("modal command palette", scr -> scr.modals().openCommandPalette()));
        out.add(new Target("modal settings", scr -> scr.modals().openSettingsModal()));
        for (int cat = 1; cat <= 8; cat++) {
            int c = cat;
            out.add(new Target("modal settings #" + c, scr -> scr.modals().openSettingsModal(c)));
        }
        out.add(new Target("modal pattern", scr -> scr.modals().openPatternModal()));
        out.add(new Target("modal schematic browser", scr -> scr.modals().openSchematicBrowserModal()));
        out.add(new Target("modal keybind sheet", scr -> scr.modals().openKeybindCheatSheetModal()));
        out.add(new Target("modal nbt editor", scr -> scr.modals().openNbtEditorModal("{display:{Name:'\"x\"'}}", s -> { })));
        out.add(new Target("modal block replace", scr -> scr.modals().openBlockReplaceModal()));
        out.add(new Target("modal export", scr -> scr.modals().openExportModal()));
        out.add(new Target("modal clipboard history", scr -> scr.modals().openClipboardHistoryModal()));
        out.add(new Target("modal action studio", scr -> scr.modals().openActionStudioModal()));
        out.add(new Target("modal multi gradient", scr -> scr.modals().openMultiGradientModal()));
        out.add(new Target("modal deform studio", scr -> scr.modals().openDeformStudioModal()));
        out.add(new Target("modal job monitor", scr -> scr.modals().openJobMonitorModal()));
        out.add(new Target("modal entity pose", scr -> scr.modals().openEntityPoseModal()));
        out.add(new Target("modal scatter studio", scr -> scr.modals().openScatterStudioModal()));
        out.add(new Target("modal decision", scr -> scr.modals().openDecisionModal("Title", "A headline that is a little long",
            "Detail line one", "Detail line two", "Confirm", "Cancel", 0xFF4A9EFF, () -> { }, () -> { })));
        return out;
    }

    /** The left dock at {@code width}, then the tool {@code id} pressed in its grid unless it's already on. */
    private static void openTool(BuildPaliOwoMainScreen scr, String id, int width) {
        var sb = scr.getActivitySidebarManager();
        if (sb == null) throw new IllegalStateException("no activity sidebar");
        sb.ensureLeftDockVisible();
        sb.setLeftDockWidth(width);
        scr.updateBodyLayoutWidths();
        // the last tool off first: the sweep brush (a line mode) left on made the sculpt button show the sweep's options
        EditorState.get().deactivateActiveTool();
        scr.refreshLayoutAndDocks();
        if (!LeftToolGlobalActionsView.isOn(id)) {
            ParentComponent root = HarnessUi.uiRoot();
            Object b = root == null ? null : root.childById(Component.class, id);
            if (!(b instanceof ButtonComponent btn)) throw new IllegalStateException("no button " + id + " in the tool grid");
            btn.onPress();
        }
    }

    /**
     * Each tool of the grid with each choice of its first options row: {tool button, option button}. The option
     * buttons' ids are the panels' own (SelectionPanelView, ShapePanelView, LinePanelView, BrushPanelView presets,
     * BiomePanelView, TextToolPanelView, FeatureToolView, StructureToolView, the maze's shape row).
     */
    private static List<String[]> toolOptions() {
        List<String[]> out = new ArrayList<>();
        java.util.function.BiConsumer<String, String[]> add = (tool, subs) -> {
            for (String s : subs) out.add(new String[]{tool, s});
        };
        add.accept("quick.tool.select", pre("panel.sel.mode.", "box", "magic", "free", "lasso", "ruler"));
        add.accept("quick.tool.shape", pre("panel.shape.type.",
            "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "cuboid", "circle"));
        add.accept("quick.tool.line", pre("panel.line.mode.", "line", "catenary", "gradient", "sweep", "path"));
        // after the sweep on purpose: the sculpt button used to open the sweep again from here
        add.accept("quick.brush.sculpt", pre("panel.brush.preset.", "smooth", "raise", "lower", "flatten", "erosion"));
        add.accept("quick.brush.terrain", pre("panel.brush.preset.", "noise", "heightmap", "surface", "snow", "image"));
        add.accept("quick.brush.paint", pre("panel.brush.preset.", "paint", "replace", "draw"));
        add.accept("quick.brush.scatter", pre("panel.brush.preset.", "scatter", "splatter"));
        add.accept("quick.tool.biome", pre("panel.world.mode.", "biome", "clent"));
        add.accept("quick.tool.text", new String[]{"text.wall", "text.floor"});
        // a tree has no options row; a server feature has place / paint
        add.accept("quick.tool.feature", new String[]{"feature.tree", "feature.mode.place", "feature.mode.paint"});
        add.accept("quick.tool.structure", pre("structure.mode.", "place", "paint"));
        add.accept("quick.tool.maze", pre("panel.gen.maze.shape.", "rect", "circle", "half", "quarter"));
        return out;
    }

    private static String[] pre(String prefix, String... names) {
        String[] out = new String[names.length];
        for (int i = 0; i < names.length; i++) out[i] = prefix + names[i];
        return out;
    }

    /** {@link #openTool}, then the option button {@code sub} pressed (it rebuilds the dock). */
    private static void openToolOption(BuildPaliOwoMainScreen scr, String tool, String sub, int width) {
        if (sub.startsWith("feature.")) {
            // set without pick(): pick() would add it to the user's recent features
            if (featureChoiceWas == null) {
                featureChoiceWas = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.FeatureToolView.choice();
            }
            setFeatureChoice(sub.equals("feature.tree") ? featureChoiceWas : "minecraft:flower_default");
        }
        openTool(scr, tool, width);
        scr.refreshLayoutAndDocks();
        if (sub.equals("feature.tree")) return;
        ParentComponent root = HarnessUi.uiRoot();
        Object b = root == null ? null : root.childById(Component.class, sub);
        if (!(b instanceof ButtonComponent btn)) throw new IllegalStateException("no option button " + sub);
        btn.onPress();
        scr.refreshLayoutAndDocks();
    }

    private static String featureChoiceWas;

    private static void setFeatureChoice(String id) {
        try {
            var f = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.FeatureToolView.class.getDeclaredField("choice");
            f.setAccessible(true);
            f.set(null, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("FeatureToolView.choice: " + e);
        }
    }

    /** The left dock's scroll area (the tallest scroll area left of the viewport), or null. */
    private static ScrollContainer<?> leftScroll(ParentComponent root, int leftEdge) {
        List<ScrollContainer<?>> found = new ArrayList<>();
        collectScrolls(root, found);
        ScrollContainer<?> best = null;
        for (var s : found) {
            if (s.x() + s.width() > leftEdge + 2 || s.width() < 60) continue;
            if (best == null || s.height() > best.height()) best = s;
        }
        return best;
    }

    private static void collectScrolls(Component c, List<ScrollContainer<?>> out) {
        if (c instanceof ScrollContainer<?> s) out.add(s);
        if (c instanceof ParentComponent p) for (Component k : p.children()) collectScrolls(k, out);
    }

    private static int leftWidthWas = -1;
    private static boolean bottomShotTaken;
    private static List<String> measured;

    private enum Step { SIZE, BASE, OPEN, MEASURE, CLOSE, FINISH }

    private static Step step = Step.SIZE;
    private static int sizeIndex = 0, targetIndex = 0, wait = 0;
    private static volatile String pendingShotPath;
    private static volatile int framesRemaining;
    private static List<Target> targets;
    private static double scaleWas = -1.0;
    private static int widthWas, heightWas;
    private static boolean rightOpened;
    /** Per screen size, per target: its issues, not counting the bare editor's. */
    private static final Map<String, Map<String, List<String>>> REPORT = new LinkedHashMap<>();
    private static Set<String> baseline = new LinkedHashSet<>();
    /** Per screen size: the 3D viewport left between the docks. */
    private static final Map<String, String> VIEWPORTS = new LinkedHashMap<>();
    private static String sizeLabel = "";

    /** One tick of the audit; true when it's done and the report is written. */
    public static boolean tick(MinecraftClient mc) {
        if (wait > 0) {
            wait--;
            return false;
        }
        if (targets == null) {
            targets = targets();
            scaleWas = EditorState.get().editorGuiScale;
            widthWas = mc.getWindow().getWidth();
            heightWas = mc.getWindow().getHeight();
            if (mc.currentScreen instanceof BuildPaliOwoMainScreen s0 && s0.getActivitySidebarManager() != null) {
                leftWidthWas = s0.getActivitySidebarManager().getLeftDockWidth();
            }
            if (SHOTS) {
                BuildPaliOwoMainScreen.setAfterRenderHook(ctx -> {
                    String path = pendingShotPath;
                    if (path != null && --framesRemaining <= 0) {
                        ctx.draw();
                        HarnessUi.screenshot(path);
                        pendingShotPath = null;
                    }
                });
            }
        }
        if (!(mc.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
            mc.setScreen(new BuildPaliOwoMainScreen());
            wait = 20;
            return false;
        }
        if (lastScreen != null && lastScreen != scr) LOGGER.warn("[EditorTest] layout: the editor screen was replaced");
        lastScreen = scr;
        if (step != Step.SIZE && step != Step.FINISH) {
            ParentComponent r = HarnessUi.uiRoot();
            if (r != null && brokenParents(r) && !broken) {
                broken = true;
                LOGGER.warn("[EditorTest] layout: tree first broken before step {} of {}", step,
                    targetIndex >= 0 && targetIndex < targets.size() ? targets.get(targetIndex).name() : "editor");
            }
        }
        switch (step) {
            case SIZE -> {
                if (sizeIndex >= SIZES.length) {
                    step = Step.FINISH;
                    return false;
                }
                Size s = SIZES[sizeIndex];
                mc.getWindow().setWindowedSize(s.w(), s.h());
                EditorState.get().editorGuiScale = s.scale();
                mc.onResolutionChanged();
                wait = 15;
                step = Step.BASE;
            }
            case BASE -> {
                mc.onResolutionChanged();   // the window's new size has come through by now
                var win = mc.getWindow();
                sizeLabel = win.getScaledWidth() + "x" + win.getScaledHeight() + " (window " + win.getWidth() + "x"
                    + win.getHeight() + ", scale " + dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale.formatScale(win.getScaleFactor())
                    + (EditorState.get().editorGuiScale == 0.0 ? " auto" : "") + ")";
                if (REPORT.containsKey(sizeLabel)) {   // the same scaled size as one already done (the window was capped)
                    sizeIndex++;
                    step = Step.SIZE;
                    return false;
                }
                // the right dock open beside the panels; for the tools shut, so the left one can reach its widest
                rightOpened = TOOLS ? scr.getRightReservedWidth() >= 60 : scr.getRightReservedWidth() < 60;
                if (rightOpened) scr.toggleRightSidebarCollapse();
                wait = 5;
                step = Step.OPEN;
                targetIndex = -1;   // -1: the bare editor first
            }
            case OPEN -> {
                if (targetIndex >= 0) {
                    LOGGER.info("[EditorTest] layout: {} at {}", targets.get(targetIndex).name(), sizeLabel);
                    try {
                        targets.get(targetIndex).open().accept(scr);
                    } catch (Throwable t) {
                        LOGGER.warn("[EditorTest] layout: {} threw while opening", targets.get(targetIndex).name(), t);
                        record(targets.get(targetIndex).name(), List.of("could not open: " + t));
                    }
                    // a component listed by one parent but pointing at another can't be drawn (its focus handler
                    // is null): say which before the frame that would crash on it
                    ParentComponent root = HarnessUi.uiRoot();
                    if (root != null) checkParents(root);
                }
                if (SHOTS) {
                    var win = mc.getWindow();
                    String sizeDir = win.getScaledWidth() + "x" + win.getScaledHeight();
                    String shotName = targetIndex < 0 ? "00-editor" : String.format("%02d-%s", targetIndex + 1, targets.get(targetIndex).name());
                    framesRemaining = TOOLS ? 8 : 3;
                    pendingShotPath = (TOOLS ? "layout-tool-shots/" : "layout-shots/") + sizeDir + "/" + shotName + ".png";
                    bottomShotTaken = false;
                    measured = null;
                    wait = 1;
                } else {
                    wait = 6;
                }
                step = Step.MEASURE;
            }
            case MEASURE -> {
                if (SHOTS && pendingShotPath != null) return false;
                List<String> issues = measured != null ? measured : measure(mc, scr);
                if (TOOLS && targetIndex >= 0 && measured == null) {
                    measured = issues;
                    ParentComponent root = HarnessUi.uiRoot();
                    int leftEdge = scr.getLeftReservedWidth();
                    ScrollContainer<?> sc = root == null ? null : leftScroll(root, leftEdge);
                    int contentH = sc == null || sc.children().isEmpty() ? -1 : sc.children().get(0).height();
                    issues.add(0, "info: left dock " + scr.getActivitySidebarManager().getLeftDockWidth() + "px, scroll area "
                        + (sc == null ? "none" : sc.width() + "x" + sc.height() + ", content height " + contentH));
                    if (sc != null && contentH > sc.height() && !bottomShotTaken) {
                        bottomShotTaken = true;
                        Component content = sc.children().get(0);
                        Component last = content;
                        while (last instanceof ParentComponent lp && !lp.children().isEmpty()) {
                            last = lp.children().get(lp.children().size() - 1);
                        }
                        sc.scrollTo(last);
                        var win = mc.getWindow();
                        framesRemaining = 20;   // the scroll eases in
                        pendingShotPath = "layout-tool-shots/" + win.getScaledWidth() + "x" + win.getScaledHeight() + "/"
                            + String.format("%02d-%s", targetIndex + 1, targets.get(targetIndex).name()) + "-bottom.png";
                        return false;
                    }
                }
                if (targetIndex < 0) {
                    baseline = new LinkedHashSet<>(issues);
                    var vb = scr.getViewportBounds();
                    int sw = mc.getWindow().getScaledWidth();
                    VIEWPORTS.put(sizeLabel, vb.width + "x" + vb.height + " (" + Math.round(100.0 * vb.width / sw)
                        + "% of the width; docks " + scr.getLeftReservedWidth() + " | " + scr.getRightReservedWidth() + ")");
                    record("editor", issues);
                } else {
                    List<String> own = new ArrayList<>();
                    for (String i : issues) if (TOOLS || !baseline.contains(i)) own.add(i);
                    record(targets.get(targetIndex).name(), own);
                }
                step = Step.CLOSE;
            }
            case CLOSE -> {
                for (int i = 0; i < 6 && scr.getModalCoordinator().closeTransientModals(); i++) { }
                resetTargetState(scr);
                targetIndex++;
                if (targetIndex >= targets.size()) {
                    if (rightOpened) scr.toggleRightSidebarCollapse();
                    sizeIndex++;
                    step = Step.SIZE;
                } else {
                    step = Step.OPEN;
                }
                wait = 2;
            }
            case FINISH -> {
                resetTargetState(scr);
                WorldPanelView.setDialOpen(false);
                WorldPanelView.setDetail(null);
                BuildPaliOwoMainScreen.setAfterRenderHook(null);
                if (TOOLS && featureChoiceWas != null) setFeatureChoice(featureChoiceWas);
                if (TOOLS && leftWidthWas > 0 && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().setLeftDockWidth(leftWidthWas);
                }
                mc.getWindow().setWindowedSize(widthWas, heightWas);
                EditorState.get().editorGuiScale = scaleWas;
                mc.onResolutionChanged();
                write();
                return true;
            }
        }
        return false;
    }

    public static void resetTargetState(BuildPaliOwoMainScreen scr) {
        DockLayoutState layout = DockLayoutState.get();
        boolean hadSplitOrFloat = layout.isRightSplitRequested() || layout.isFloatingPanelOpen();
        layout.reset();
        if (scr == null) return;
        if (scr.getActiveLeftPanelType() != null) {
            scr.pinPanelToLeft(null);
        } else if (hadSplitOrFloat) {
            scr.refreshLayoutAndDocks();
        }
    }

    private static void record(String target, List<String> issues) {
        REPORT.computeIfAbsent(sizeLabel, k -> new LinkedHashMap<>()).put(target, issues);
    }

    private static BuildPaliOwoMainScreen lastScreen;
    private static boolean broken;

    public static boolean brokenParents(ParentComponent p) {
        for (Component k : p.children()) {
            if (k.parent() != p) return true;
            if (k instanceof ParentComponent kp && brokenParents(kp)) return true;
        }
        return false;
    }

    private static void checkParents(ParentComponent p) {
        for (Component k : p.children()) {
            if (k.parent() != p) {
                LOGGER.warn("[EditorTest] layout: {} is a child of {} but its parent is {}", describe(k), describe(p),
                    k.parent() == null ? "null" : describe(k.parent()));
            }
            if (k instanceof ParentComponent kp) checkParents(kp);
        }
    }

    // ── measuring ──

    private static List<String> measure(MinecraftClient mc, BuildPaliOwoMainScreen scr) {
        ParentComponent root = HarnessUi.uiRoot();
        List<String> out = new ArrayList<>();
        if (root == null) return out;
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        walk(root, null, sw, sh, out);
        return out;
    }

    /** {@code clip}: the nearest scroll area's bounds and axis, or null. */
    private record Clip(int x0, int y0, int x1, int y1, boolean vertical) {}

    private static void walk(Component c, Clip clip, int sw, int sh, List<String> out) {
        if (c.width() <= 0 || c.height() <= 0) return;
        int x0 = c.x(), y0 = c.y(), x1 = x0 + c.width(), y1 = y0 + c.height();
        Component parent = c.parent();

        // off screen (inside a scroll area only across it: along it, off screen is scrolled away)
        boolean vertScroll = clip != null && clip.vertical(), horizScroll = clip != null && !clip.vertical();
        boolean offX = !horizScroll && (x0 < -1 || x1 > sw + 1);
        boolean offY = !vertScroll && (y0 < -1 || y1 > sh + 1);
        if ((offX || offY) && visible(c, clip)) {
            out.add("off screen: " + describe(c) + " spans " + x0 + ".." + x1 + " x " + y0 + ".." + y1 + " (screen " + sw + "x" + sh + ")");
        }

        // past its parent (not a scroll area's content along its axis, not a placed child)
        if (parent != null && !(parent instanceof ScrollContainer<?>) && placedByLayout(c)) {
            int px0 = parent.x(), py0 = parent.y(), px1 = px0 + parent.width(), py1 = py0 + parent.height();
            int over = Math.max(Math.max(px0 - x0, x1 - px1), Math.max(py0 - y0, y1 - py1));
            if (over > 1 && visible(c, clip)) {
                out.add("overflow: " + describe(c) + " passes its parent " + describe(parent) + " by " + over + "px");
            }
        }

        // text that doesn't fit
        var font = MinecraftClient.getInstance().textRenderer;
        if (c instanceof ButtonComponent b && !(c instanceof LeverComponent)) {
            int tw = font.getWidth(b.getMessage());
            if (tw > c.width() - 2 && visible(c, clip)) {
                // drawn shortened with an ellipsis (OwoButtonTextFitMixin): not cut off, but the button is too narrow
                out.add("trimmed: " + describe(c) + " text " + tw + "px in " + c.width() + "px");
            }
        } else if (c instanceof LabelComponent l && l.horizontalSizing().get().isContent() == false) {
            int tw = font.getWidth(l.text());
            if (tw > c.width() + 1 && c.height() <= 10 && visible(c, clip)) {
                out.add("clipped: " + describe(c) + " text " + tw + "px in " + c.width() + "px");
            }
        }

        if (!(c instanceof ParentComponent pc)) return;
        Clip inner = clip;
        if (c instanceof ScrollContainer<?> sc) {
            inner = new Clip(x0, y0, x1, y1, scrollsVertically(sc));
        }
        // children of one flow on top of each other
        if (!(c instanceof StackLayout)) {
            List<Component> kids = new ArrayList<>();
            for (Component k : pc.children()) if (k.width() > 0 && k.height() > 0 && placedByLayout(k)) kids.add(k);
            for (int i = 0; i < kids.size(); i++) {
                for (int j = i + 1; j < kids.size(); j++) {
                    Component a = kids.get(i), b = kids.get(j);
                    int ix = Math.min(a.x() + a.width(), b.x() + b.width()) - Math.max(a.x(), b.x());
                    int iy = Math.min(a.y() + a.height(), b.y() + b.height()) - Math.max(a.y(), b.y());
                    if (ix > 1 && iy > 1 && visible(a, inner) && visible(b, inner)) {
                        out.add("overlap: " + describe(a) + " and " + describe(b) + " in " + describe(c) + " (" + ix + "x" + iy + "px)");
                    }
                }
            }
        }
        for (Component k : pc.children()) walk(k, inner, sw, sh, out);
    }

    private static boolean scrollsVertically(ScrollContainer<?> sc) {
        try {
            var f = ScrollContainer.class.getDeclaredField("direction");
            f.setAccessible(true);
            return f.get(sc).toString().equals("VERTICAL");
        } catch (Throwable t) {
            return true;
        }
    }

    /** Laid out by its parent (not placed at a position, which may overlap on purpose). */
    private static boolean placedByLayout(Component c) {
        Positioning p = c.positioning().get();
        return p == null || p.type == Positioning.Type.LAYOUT;
    }

    /** Whether any of it shows through the scroll area it's in. */
    private static boolean visible(Component c, Clip clip) {
        if (clip == null || TOOLS) return true;   // the tools: the whole options list, scrolled away or not
        return c.x() < clip.x1() && c.x() + c.width() > clip.x0() && c.y() < clip.y1() && c.y() + c.height() > clip.y0();
    }

    /** Class, id, its own text, and the nearest ancestor with an id or text: enough to find it in the code. */
    private static String describe(Component c) {
        StringBuilder sb = new StringBuilder(c.getClass().getSimpleName());
        if (c.id() != null) sb.append('#').append(c.id());
        String text = textOf(c);
        if (text != null) sb.append(" '").append(text).append('\'');
        sb.append(" ").append(c.width()).append('x').append(c.height());
        if (text == null && c.id() == null) {
            for (Component p = c.parent(); p != null; p = p.parent()) {
                String pt = firstText(p);
                if (p.id() != null || pt != null) {
                    sb.append(" (in ").append(p.getClass().getSimpleName());
                    if (p.id() != null) sb.append('#').append(p.id());
                    if (pt != null) sb.append(" near '").append(pt).append('\'');
                    sb.append(')');
                    break;
                }
            }
        }
        return sb.toString();
    }

    private static String textOf(Component c) {
        String t = null;
        if (c instanceof ButtonComponent b) t = b.getMessage().getString();
        else if (c instanceof LabelComponent l) t = l.text().getString();
        if (t == null || t.isBlank()) return null;
        return t.length() > 32 ? t.substring(0, 32) + "…" : t;
    }

    /** The first text among a parent's direct children. */
    private static String firstText(Component p) {
        if (!(p instanceof ParentComponent pc)) return null;
        for (Component k : pc.children()) {
            String t = textOf(k);
            if (t != null) return t;
        }
        return null;
    }

    private static void write() {
        Path file = Path.of("editor-layout-report.txt");
        int total = 0;
        Map<String, Integer> byKind = new LinkedHashMap<>();
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8))) {
            w.println("BuildPali layout audit: every dock panel and modal at each screen size");
            w.println("(issues the bare editor already has are listed once, under 'editor')");
            w.println();
            for (var size : REPORT.entrySet()) {
                w.println("== " + size.getKey());
                w.println("  viewport " + VIEWPORTS.getOrDefault(size.getKey(), "?"));
                for (var target : size.getValue().entrySet()) {
                    if (target.getValue().isEmpty()) continue;
                    w.println("  -- " + target.getKey() + " (" + target.getValue().size() + ")");
                    for (String i : target.getValue()) {
                        w.println("     " + i);
                        total++;
                        byKind.merge(i.substring(0, i.indexOf(':')), 1, Integer::sum);
                    }
                }
                w.println();
            }
            w.println("total " + total + " " + byKind);
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] layout report not written: {}", e.toString());
        }
        LOGGER.info("[EditorTest] layout audit: {} issues {} -> {}", total, byKind, file.toAbsolutePath());
    }
}

