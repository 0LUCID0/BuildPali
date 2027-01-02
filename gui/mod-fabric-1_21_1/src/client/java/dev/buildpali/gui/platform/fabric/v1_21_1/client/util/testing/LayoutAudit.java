package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.testing.EditorTestPlan;
import net.minecraft.client.MinecraftClient;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.LOGGER;

/**
 * -PeditorTestFlag=layout: opens each editor panel, tool, popup, modal, and window at several window sizes
 * and GUI scales, checking region bounds, viewport preservation, and overlap via {@link EditorUiSurface}, and content
 * that does not fit its window via {@link ImGuiFit}; {@code layout} does so in English and Korean, and
 * {@code layoutStateSizes} takes every panel state ({@link LayoutStates}) through a few sizes without photos.
 * -PeditorTestShard=k/N measures that part of the sizes. Writes {@code mc-run/editor-layout-report.txt}.
 */
public final class LayoutAudit {

    private LayoutAudit() {}

    private static final boolean LAYOUT = Boolean.getBoolean("buildpali.editorTest.layout");
    private static final boolean TOOLS = Boolean.getBoolean("buildpali.editorTest.layoutTools");
    /** Every dock panel in every state ({@link LayoutStates}), photographed. */
    private static final boolean STATE_SIZES = Boolean.getBoolean("buildpali.editorTest.layoutStateSizes");
    private static final boolean STATES = Boolean.getBoolean("buildpali.editorTest.layoutStates") || STATE_SIZES;
    private static final boolean SHOTS = Boolean.getBoolean("buildpali.editorTest.layoutShots") || TOOLS || (STATES && !STATE_SIZES);
    private static final EditorTestPlan.ShardSpec SHARD = EditorTestPlan.parseShard(System.getProperty("buildpali.editorTest.shard", ""));

    /** A window size, an editor scale (0 = auto) and a language (null = as it is). */
    private record Size(int w, int h, double scale, String language) {
        Size(int w, int h, double scale) { this(w, h, scale, null); }
    }

    /** The windows and scales every screen must work in; the same logical size is measured once. */
    private static Size[] everySize() {
        List<Size> out = new ArrayList<>();
        int[][] windows = {{640, 360}, {960, 540}, {1280, 720}, {1920, 1080}, {3440, 1440}, {3840, 2160}};
        for (String language : new String[]{"en_us", "ko_kr"}) {
            for (int[] w : windows) for (double scale : new double[]{1, 1.5, 2, 3, 4}) out.add(new Size(w[0], w[1], scale, language));
        }
        return out.toArray(new Size[0]);
    }

    /** From the smallest window to a full screen, for the panel states: every size of {@link #everySize} takes hours. */
    private static Size[] stateSizes() {
        List<Size> out = new ArrayList<>();
        for (String language : new String[]{"en_us", "ko_kr"}) {
            out.add(new Size(1920, 1080, 4, language));
            out.add(new Size(640, 360, 1, language));
            out.add(new Size(1280, 720, 1.5, language));
            out.add(new Size(960, 540, 1, language));
            out.add(new Size(1920, 1080, 1, language));
        }
        return out.toArray(new Size[0]);
    }

    private static Size[] part(Size[] all) {
        if (SHARD == null) return all;
        return Arrays.copyOfRange(all, all.length * (SHARD.index() - 1) / SHARD.total(), all.length * SHARD.index() / SHARD.total());
    }

    private static final Size[] SIZES = part(TOOLS
        ? new Size[] { new Size(1920, 1080, 2.0) }
        : STATE_SIZES
        ? stateSizes()
        : STATES
        ? new Size[] { new Size(1920, 1080, 0.0, "ko_kr") }
        : (!LAYOUT && SHOTS)
        ? new Size[] {
            new Size(854, 480, 0.0),
            new Size(854, 480, 2.0),
            new Size(1280, 720, 0.0),
            new Size(1920, 1080, 2.0)
        }
        : everySize());

    public record Target(String name, Consumer<EditorUiSurface> open) {}

    public static List<Target> targets() {
        if (STATES) return LayoutStates.all();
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
    private static String languageWas;
    /** What {@link ImGuiFit} said since the target opened. */
    private static final Set<String> UNFIT = new LinkedHashSet<>();
    private static int widthWas, heightWas;
    private static int leftWidthWas = -1;
    private static boolean rightOpened;
    private static final Map<String, Map<String, List<String>>> REPORT = new LinkedHashMap<>();
    private static Set<String> baseline = new LinkedHashSet<>();
    private static final Map<String, String> VIEWPORTS = new LinkedHashMap<>();
    private static String sizeLabel = "";
    private static boolean settled;
    private static float animationWas;

    public static boolean tick(MinecraftClient mc) {
        if (wait > 0) {
            wait--;
            return false;
        }
        if (targets == null) {
            targets = targets();
            scaleWas = EditorState.get().editorGuiScale;
            animationWas = EditorState.get().uiAnimationSpeed;
            EditorState.get().uiAnimationSpeed = 0f;   // a photo shows where things end up, not the way there
            languageWas = mc.getLanguageManager().getLanguage();
            ImGuiFit.listen(UNFIT::add);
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
                if (s.language() != null) setLanguage(mc, s.language());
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
                String logical = win.getScaledWidth() + "x" + win.getScaledHeight() + " " + mc.getLanguageManager().getLanguage();
                if (LAYOUT || STATE_SIZES) sizeLabel = logical;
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
                    String shotName = targetIndex < 0 ? "00-editor" : String.format("%03d-%s", targetIndex + 1, targets.get(targetIndex).name());
                    framesRemaining = 3;
                    pendingShotPath = (TOOLS ? "layout-tool-shots/" : STATES ? "layout-state-shots/" : "layout-shots/") + sizeDir + "/" + shotName + ".png";
                    wait = 1;
                } else {
                    wait = 4;
                }
                step = Step.MEASURE;
            }
            case MEASURE -> {
                if (SHOTS && pendingShotPath != null) return false;
                if (!settled) {   // what was said while it opened (a frame before its size is known) does not count
                    UNFIT.clear();
                    settled = true;
                    wait = 1;
                    return false;
                }
                settled = false;
                List<String> issues = measure(mc, scr);
                issues.addAll(UNFIT);
                if (targetIndex < 0) {
                    baseline = new LinkedHashSet<>(issues);
                    var vb = scr.getViewportBounds();
                    int sw = mc.getWindow().getScaledWidth();
                    VIEWPORTS.put(sizeLabel, vb.width + "x" + vb.height + " (" + Math.round(100.0 * vb.width / Math.max(1, sw))
                        + "% of the width; docks " + scr.leftDockWidth() + " | " + scr.rightDockWidth() + ")");
                    record("editor", issues);
                } else {
                    List<String> own = new ArrayList<>();
                    for (String i : issues) if (TOOLS || STATES || !baseline.contains(i)) own.add(i);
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
                ImGuiFit.listen(null);
                setLanguage(mc, languageWas);
                if (TOOLS && leftWidthWas > 0) scr.setLeftDockWidth(leftWidthWas);
                mc.getWindow().setWindowedSize(widthWas, heightWas);
                EditorState.get().editorGuiScale = scaleWas;
                EditorState.get().uiAnimationSpeed = animationWas;
                mc.onResolutionChanged();
                write();
                return true;
            }
        }
        return false;
    }

    public static void setLanguage(MinecraftClient mc, String language) {
        if (language.equals(mc.getLanguageManager().getLanguage())) return;
        mc.getLanguageManager().setLanguage(language);
        mc.getLanguageManager().reload(mc.getResourceManager());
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
        Path file = Path.of("editor-layout-report" + (SHARD == null ? "" : "-" + SHARD.index() + "of" + SHARD.total()) + ".txt");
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
            w.println("measured " + targets.size() + " screens at " + REPORT.size() + " sizes");
            w.println("total " + total + " " + byKind);
        } catch (Exception e) {
            LOGGER.warn("[EditorTest] layout report not written: {}", e.toString());
        }
        LOGGER.info("[EditorTest] layout audit: {} issues {} -> {}", total, byKind, file.toAbsolutePath());
    }
}
