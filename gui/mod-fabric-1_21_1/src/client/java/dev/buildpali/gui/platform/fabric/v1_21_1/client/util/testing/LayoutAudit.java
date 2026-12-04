package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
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

/**
 * -PeditorTestFlag=layout: opens each editor panel, tool, popup, modal, and window at several window sizes
 * and GUI scales, checking region bounds, viewport preservation, and overlap via {@link EditorUiSurface}.
 * Writes {@code mc-run/editor-layout-report.txt}.
 */
public final class LayoutAudit {

    private LayoutAudit() {}

    private static final boolean LAYOUT = Boolean.getBoolean("buildpali.editorTest.layout");
    private static final boolean TOOLS = Boolean.getBoolean("buildpali.editorTest.layoutTools");
    private static final boolean SHOTS = Boolean.getBoolean("buildpali.editorTest.layoutShots") || TOOLS;

    private record Size(int w, int h, double scale) {}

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

    public record Target(String name, Consumer<EditorUiSurface> open) {}

    public static List<Target> targets() {
        List<Target> out = new ArrayList<>();
        if (TOOLS) {
            int[] widths = {130, 360};
            String[] tags = {"min", "max"};
            for (QuickToolRegistry.QuickTool tool : QuickToolRegistry.TOOLS) {
                for (int i = 0; i < widths.length; i++) {
                    int w = widths[i];
                    out.add(new Target(tool.id() + "@" + tags[i], scr -> {
                        scr.setLeftCollapsed(false);
                        scr.setLeftDockWidth(w);
                        scr.openScreen(tool.id());
                    }));
                }
            }
            return out;
        }
        for (EditorScreenId s : EditorScreenId.byPresentation(EditorScreenId.Presentation.RIGHT_PANEL)) {
            out.add(new Target("right-" + s.id, scr -> scr.openScreen(s.id)));
        }
        for (EditorScreenId s : EditorScreenId.byPresentation(EditorScreenId.Presentation.TOOL)) {
            out.add(new Target("tool-" + s.id, scr -> scr.openScreen(s.id)));
        }
        for (EditorScreenId s : EditorScreenId.byPresentation(EditorScreenId.Presentation.POPUP)) {
            out.add(new Target("popup-" + s.id, scr -> scr.openScreen(s.id)));
        }
        for (EditorScreenId s : EditorScreenId.byPresentation(EditorScreenId.Presentation.MODAL)) {
            out.add(new Target("modal-" + s.id, scr -> scr.openScreen(s.id)));
        }
        for (EditorScreenId s : EditorScreenId.byPresentation(EditorScreenId.Presentation.WINDOW)) {
            out.add(new Target("window-" + s.id, scr -> scr.openScreen(s.id)));
        }
        return out;
    }

    private enum Step { SIZE, BASE, OPEN, MEASURE, CLOSE, FINISH }

    private static Step step = Step.SIZE;
    private static int sizeIndex = 0, targetIndex = 0, wait = 0;
    private static volatile String pendingShotPath;
    private static volatile int framesRemaining;
    private static List<Target> targets;
    private static double scaleWas = -1.0;
    private static int widthWas, heightWas;
    private static int leftWidthWas = -1;
    private static boolean rightOpened;
    private static final Map<String, Map<String, List<String>>> REPORT = new LinkedHashMap<>();
    private static Set<String> baseline = new LinkedHashSet<>();
    private static final Map<String, String> VIEWPORTS = new LinkedHashMap<>();
    private static String sizeLabel = "";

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
            if (mc.currentScreen instanceof EditorUiSurface s0) {
                leftWidthWas = s0.leftDockWidth();
            }
            if (SHOTS) {
                BuildPaliEditorScreen.setAfterRenderHook(() -> {
                    String path = pendingShotPath;
                    if (path != null && --framesRemaining <= 0) {
                        HarnessUi.screenshot(path);
                        pendingShotPath = null;
                    }
                });
            }
        }
        if (!(mc.currentScreen instanceof EditorUiSurface scr)) {
            mc.setScreen(new BuildPaliEditorScreen());
            wait = 20;
            return false;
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
                mc.onResolutionChanged();
                var win = mc.getWindow();
                sizeLabel = win.getScaledWidth() + "x" + win.getScaledHeight() + " (window " + win.getWidth() + "x"
                    + win.getHeight() + ", scale " + EditorGuiScale.formatScale(win.getScaleFactor())
                    + (EditorState.get().editorGuiScale == 0.0 ? " auto" : "") + ")";
                if (REPORT.containsKey(sizeLabel)) {
                    sizeIndex++;
                    step = Step.SIZE;
                    return false;
                }
                rightOpened = TOOLS && !scr.isRightCollapsed();
                if (rightOpened) scr.setRightCollapsed(true);
                wait = 5;
                step = Step.OPEN;
                targetIndex = -1;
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
                }
                if (SHOTS) {
                    var win = mc.getWindow();
                    String sizeDir = win.getScaledWidth() + "x" + win.getScaledHeight();
                    String shotName = targetIndex < 0 ? "00-editor" : String.format("%02d-%s", targetIndex + 1, targets.get(targetIndex).name());
                    framesRemaining = 3;
                    pendingShotPath = (TOOLS ? "layout-tool-shots/" : "layout-shots/") + sizeDir + "/" + shotName + ".png";
                    wait = 1;
                } else {
                    wait = 4;
                }
                step = Step.MEASURE;
            }
            case MEASURE -> {
                if (SHOTS && pendingShotPath != null) return false;
                List<String> issues = measure(mc, scr);
                if (targetIndex < 0) {
                    baseline = new LinkedHashSet<>(issues);
                    var vb = scr.getViewportBounds();
                    int sw = mc.getWindow().getScaledWidth();
                    VIEWPORTS.put(sizeLabel, vb.width + "x" + vb.height + " (" + Math.round(100.0 * vb.width / Math.max(1, sw))
                        + "% of the width; docks " + scr.leftDockWidth() + " | " + scr.rightDockWidth() + ")");
                    record("editor", issues);
                } else {
                    List<String> own = new ArrayList<>();
                    for (String i : issues) if (TOOLS || !baseline.contains(i)) own.add(i);
                    record(targets.get(targetIndex).name(), own);
                }
                step = Step.CLOSE;
            }
            case CLOSE -> {
                scr.closeOverlay(null);
                targetIndex++;
                if (targetIndex >= targets.size()) {
                    if (rightOpened) scr.setRightCollapsed(false);
                    sizeIndex++;
                    step = Step.SIZE;
                } else {
                    step = Step.OPEN;
                }
                wait = 2;
            }
            case FINISH -> {
                BuildPaliEditorScreen.setAfterRenderHook(null);
                if (TOOLS && leftWidthWas > 0) scr.setLeftDockWidth(leftWidthWas);
                mc.getWindow().setWindowedSize(widthWas, heightWas);
                EditorState.get().editorGuiScale = scaleWas;
                mc.onResolutionChanged();
                write();
                return true;
            }
        }
        return false;
    }

    private static void record(String target, List<String> issues) {
        REPORT.computeIfAbsent(sizeLabel, k -> new LinkedHashMap<>()).put(target, issues);
    }

    private static List<String> measure(MinecraftClient mc, EditorUiSurface scr) {
        List<String> out = new ArrayList<>();
        int sw = mc.getWindow().getScaledWidth(), sh = mc.getWindow().getScaledHeight();
        List<EditorUiSurface.RegionSnapshot> regions = scr.captureLayoutSnapshot();
        for (EditorUiSurface.RegionSnapshot r : regions) {
            if (!r.visible() || r.width() <= 0 || r.height() <= 0) continue;
            int x0 = r.x(), y0 = r.y(), x1 = x0 + r.width(), y1 = y0 + r.height();
            if (x0 < -1 || y0 < -1 || x1 > sw + 1 || y1 > sh + 1) {
                out.add("off screen: " + r.id() + " spans " + x0 + ".." + x1 + " x " + y0 + ".." + y1 + " (screen " + sw + "x" + sh + ")");
            }
        }
        List<EditorUiSurface.RegionSnapshot> fixed = new ArrayList<>();
        for (EditorUiSurface.RegionSnapshot r : regions) {
            if (r.visible() && !r.floating() && r.width() > 0 && r.height() > 0) fixed.add(r);
        }
        for (int i = 0; i < fixed.size(); i++) {
            for (int j = i + 1; j < fixed.size(); j++) {
                var a = fixed.get(i);
                var b = fixed.get(j);
                int ix = Math.min(a.x() + a.width(), b.x() + b.width()) - Math.max(a.x(), b.x());
                int iy = Math.min(a.y() + a.height(), b.y() + b.height()) - Math.max(a.y(), b.y());
                if (ix > 1 && iy > 1) {
                    out.add("overlap: " + a.id() + " and " + b.id() + " (" + ix + "x" + iy + "px)");
                }
            }
        }
        var vb = scr.getViewportBounds();
        if (sw >= 640 && vb.width < 160) {
            out.add("viewport too narrow: " + vb.width + "px (< 160px)");
        }
        return out;
    }

    private static void write() {
        Path file = Path.of("editor-layout-report.txt");
        int total = 0;
        Map<String, Integer> byKind = new LinkedHashMap<>();
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file, StandardCharsets.UTF_8))) {
            w.println("BuildPali layout audit: every editor region, panel, modal, and window");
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
                        int colon = i.indexOf(':');
                        byKind.merge(colon > 0 ? i.substring(0, colon) : "issue", 1, Integer::sum);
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
