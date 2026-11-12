package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing;

import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import java.util.ArrayList;

import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import net.minecraft.util.math.BlockPos;
import java.io.File;
import java.nio.file.Files;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnimatedRebuild;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AnnotationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SavedViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.PanelViews;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: Editor UI: panels, modals, settings, keys, window resize, palette, hotbar history, annotations.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
final class UiCases {

    private UiCases() {}

    static String styleBefore = "", styleExported = "", styleImportError = "";
    static int styleMagentaBefore = -1, styleMagentaSet = -1, styleMagentaReset = -1, styleMagentaImported = -1;
    static int styleStep = 0, styleBright = -1;
    static boolean styleLightButton = false, stylePresetLight = false;
    static String styleSaved = "";
    static int rebuildStarted = -1, rebuildMidClient = -1, rebuildMidServer = -1;
    static boolean rebuildTopHidden = false;

    static String aiKeyResult = "FAIL not run";

    /** Every component under {@code root}. */
    /** The icons16 names the GUI asks for (GuiIconResources' constants and the tool buttons): a new icon is a new entry here. */
    static java.util.Set<String> iconsInCode() {
        java.util.Set<String> names = new java.util.TreeSet<>();
        for (String n : new String[]{"tools", "brush", "blocks", "palette", "mountain", "settings", "sparkles", "copy", "history",
            "help", "undo", "redo", "close", "trash", "search", "monitoring", "cube", "cut", "paste", "fill",
            "air", "deselect", "selection", "magic", "lasso", "ruler", "extrude", "rotate", "move", "flip", "sphere",
            "smooth", "noise", "cylinder", "command", "tree", "line", "catenary", "path", "stack", "union",
            "intersect", "subtract", "chunk", "contract", "expand", "sculpt", "fps",
            "play", "pause", "stop", "record", "plus", "minus", "check", "camera", "refresh",
            "save", "folder", "eye", "warning", "info", "star", "pin", "lock", "swap"}) {
            names.add(n);
        }
        // the panels' and the work sections' own (PanelIcons)
        for (var type : dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.values()) {
            String p = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons.of(type).getPath();
            names.add(p.substring(p.lastIndexOf('/') + 1).replace(".png", ""));
        }
        names.addAll(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons.sections().values());
        // and every tool's, read from the tool row and the command palette themselves (a name typed into a new tool
        // that has no 16px file showed as the missing texture)
        names.addAll(dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.iconNames());
        names.addAll(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog.toolIconNames());
        return names;
    }

    static String sideSeen = "";
    static String dockTabSeen = "";
    static int sideScaleWas;

    /** "left shown/hidden, right shown/hidden; buttons match/wrong (« »)". */
    static String sideState(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar side) {
        boolean left = !side.isLeftDockCollapsed(), right = !side.isRightDockCollapsed();
        var lb = sideButton(false);
        var rb = sideButton(true);
        String lg = lb == null ? "?" : lb.getMessage().getString(), rg = rb == null ? "?" : rb.getMessage().getString();
        boolean match = lg.equals(left ? "«" : "»") && rg.equals(right ? "»" : "«");
        return "left " + (left ? "shown" : "hidden") + ", right " + (right ? "shown" : "hidden") + "; buttons "
            + (match ? "match" : "wrong") + " (" + lg + " " + rg + ")";
    }

    /** The header's left or right side button (a « or » near that edge of the top bar). */
    static io.wispforest.owo.ui.component.ButtonComponent sideButton(boolean right) {
        var root = uiRoot();
        if (root == null) return null;
        io.wispforest.owo.ui.component.ButtonComponent best = null;
        for (var c : descendants(root)) {
            if (!(c instanceof io.wispforest.owo.ui.component.ButtonComponent b)) continue;
            String m = b.getMessage().getString();
            if (!m.equals("«") && !m.equals("»") || c.y() > 30) continue;
            if (best == null || (right ? c.x() > ((io.wispforest.owo.ui.core.Component) (Object) best).x()
                                       : c.x() < ((io.wispforest.owo.ui.core.Component) (Object) best).x())) best = b;
        }
        return best;
    }

    /** ui.every_panel_and_modal_opens: what went wrong, one line each. */
    static final List<String> openProblems = new ArrayList<>();

    /** ui.palette_fits_small_screen: the GUI scale to put back. */
    static int paletteScaleWas;

    static java.util.List<io.wispforest.owo.ui.core.Component> descendants(io.wispforest.owo.ui.core.Component root) {
        java.util.List<io.wispforest.owo.ui.core.Component> out = new java.util.ArrayList<>();
        java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            out.add(c);
            if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
        }
        return out;
    }

    static io.wispforest.owo.ui.component.ButtonComponent buttonUnder(io.wispforest.owo.ui.core.Component root, String part) {
        for (var c : descendants(root)) {
            if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b && b.getMessage().getString().contains(part)) return b;
        }
        return null;
    }

    static byte[] readOrNull(java.nio.file.Path f) {
        try {
            return java.nio.file.Files.exists(f) ? java.nio.file.Files.readAllBytes(f) : null;
        } catch (java.io.IOException e) {
            return null;
        }
    }

    static void putBack(java.nio.file.Path f, byte[] was) {
        try {
            if (was == null) java.nio.file.Files.deleteIfExists(f);
            else java.nio.file.Files.write(f, was);
        } catch (java.io.IOException e) {
            LOGGER.warn("[EditorTest] could not restore {}: {}", f, e.toString());
        }
    }

    /**
     * settings.ai_provider_key: the real AI settings panel, built off screen, driven through its
     * provider list and key box; the files it writes are put back afterwards.
     */
    static String aiProviderKeyCheck() {
        var aiFile = java.nio.file.Paths.get("config", "buildpali", "ai", "config.json");
        var editorFile = java.nio.file.Paths.get("config", "buildpali-editor-settings.json");
        byte[] aiWas = readOrNull(aiFile), editorWas = readOrNull(editorFile);
        var st = EditorState.get();
        int providerWas = st.selectedAiModel;
        boolean localWas = st.useLocalLlm;
        String urlWas = st.aiBaseUrl, modelWas = st.aiModel, keyWas = st.aiApiKey, localUrlWas = st.localLlmUrl;
        StringBuilder bad = new StringBuilder();
        try {
            var panel = new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AiAgentSettingsPanel().buildPanel(null);
            // the provider list: open it, pick Claude
            var list = buttonUnder(panel, "\u25be");
            if (list == null) return "FAIL no provider list";
            list.onPress();
            var claude = buttonUnder(panel, net.minecraft.text.Text.translatable("gui.settings.ai.model.opt2").getString());
            if (claude == null) return "FAIL no Claude entry in the provider list";
            claude.onPress();
            // the key box: the empty text box the cloud rows show
            io.wispforest.owo.ui.component.TextBoxComponent keyBox = null;
            for (var c : descendants(panel)) {
                if (c instanceof io.wispforest.owo.ui.component.TextBoxComponent tb && tb.getText().isEmpty()) { keyBox = tb; break; }
            }
            if (keyBox == null) return "FAIL no key box after picking Claude";
            String key = "sk-ant-api03-" + "x".repeat(91) + "TAIL";   // 108 characters
            keyBox.setText(key);
            String typed = keyBox.getText();
            if (!typed.equals(key)) bad.append(" key box kept ").append(typed.length()).append(" of ").append(key.length()).append(" characters;");
            var ai = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai.get("openAiApiKey").getAsString())) bad.append(" AI config key differs;");
            if (!ai.get("baseUrl").getAsString().equals("https://api.anthropic.com/v1/chat/completions")) bad.append(" baseUrl ").append(ai.get("baseUrl")).append(';');
            if (!ai.has("model") || !ai.get("model").getAsString().startsWith("claude-")) bad.append(" model ").append(ai.get("model")).append(';');
            if (ai.get("useLocalLlm").getAsBoolean()) bad.append(" still local;");
            // an emptied box keeps the saved key
            keyBox.setText("");
            var ai2 = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai2.get("openAiApiKey").getAsString())) bad.append(" emptying the box wiped the key;");
            // the editor's own settings file never holds it
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.saveSettings();
            if (java.nio.file.Files.readString(editorFile).contains("TAIL")) bad.append(" the editor settings file holds the key;");
            // a bare local host gets its chat path
            String ollama = dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.localEndpoint("http://localhost:11434");
            String lmStudio = dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.localEndpoint("http://localhost:1234/");
            String given = dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.localEndpoint("http://box:8080/api/chat");
            if (!ollama.equals("http://localhost:11434/api/chat") || !lmStudio.equals("http://localhost:1234/v1/chat/completions")
                    || !given.equals("http://box:8080/api/chat")) {
                bad.append(" local endpoints ").append(ollama).append(", ").append(lmStudio).append(", ").append(given).append(';');
            }
            return bad.length() == 0
                ? "PASS picking Claude set the Anthropic endpoint and a claude- model; the 108-character key went whole into"
                    + " the AI config, stayed when the box was emptied, and isn't in the editor settings file; bare local hosts"
                    + " get /api/chat (Ollama) or /v1/chat/completions (LM Studio)"
                : "FAIL" + bad;
        } catch (Throwable t) {
            return "FAIL " + t;
        } finally {
            st.selectedAiModel = providerWas;
            st.useLocalLlm = localWas;
            st.aiBaseUrl = urlWas;
            st.aiModel = modelWas;
            st.aiApiKey = keyWas;
            st.localLlmUrl = localUrlWas;
            putBack(aiFile, aiWas);
            putBack(editorFile, editorWas);
        }
    }

    static String settingsApplyResult = "";
    static byte[] coreConfigWas;
    static int historyMaxWas;

    /**
     * settings.pages_apply, first step: every settings page builds; the building page's history
     * limit is changed through the same sync the page uses (the file is put back in the verify).
     */
    static String settingsPagesCheck() {
        StringBuilder bad = new StringBuilder();
        Object[] pages = {
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.UiThemeSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.CameraSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AiAgentSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.PerformanceSettingsPanel(),
            new dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.ModuleInfoSettingsPanel(i -> { })};
        int built = 0;
        for (Object page : pages) {
            try {
                var root = ((dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsCategoryPanel) page).buildPanel(null);
                if (descendants(root).size() > 1) built++;
                else bad.append(' ').append(page.getClass().getSimpleName()).append(" is empty;");
            } catch (Throwable t) {
                bad.append(' ').append(page.getClass().getSimpleName()).append(" threw ").append(t).append(';');
            }
        }
        var core = java.nio.file.Paths.get("config", "buildpali-core.json");
        coreConfigWas = readOrNull(core);
        var st = EditorState.get();
        historyMaxWas = st.historyMaxSize;
        st.historyMaxSize = 37;
        dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(st);
        try {
            if (!java.nio.file.Files.readString(core).contains("\"historyMaxSize\": 37")) bad.append(" the core config file doesn't say 37;");
        } catch (java.io.IOException e) {
            bad.append(" no core config file;");
        }
        return bad.length() == 0 ? "PASS built " + built + " of " + pages.length + " pages" : "FAIL" + bad;
    }

    /** settings.pages_apply, last step: the server reads 37 after the reload; then all is put back. */
    static String settingsApplyVerify() {
        Integer onServer = onServer(sv -> {
            try {
                Object cfg = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod").getMethod("getConfig").invoke(null);
                return (Integer) cfg.getClass().getMethod("getHistoryMaxSize").invoke(cfg);
            } catch (Throwable t) {
                return -1;
            }
        }, -1);
        EditorState.get().historyMaxSize = historyMaxWas;
        putBack(java.nio.file.Paths.get("config", "buildpali-core.json"), coreConfigWas);
        runCommand("sys reload");   // the server back on the restored file
        boolean pagesOk = settingsApplyResult.startsWith("PASS");
        return pagesOk && onServer == 37
            ? settingsApplyResult + "; a changed history limit went to buildpali-core.json and, after the automatic"
                + " /bp sys reload, the server's config reads 37"
            : "FAIL pages: " + settingsApplyResult + "; server history limit " + onServer + " (want 37)";
    }

    static String hotbarHistoryResult = "FAIL not run";

    /** creative.hotbar_history: BlockHistoryManager's hotbar snapshots, with the game loaded. */
    static String hotbarHistoryCheck() {
        try {
            var m = new dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager();
            net.minecraft.item.ItemStack E = net.minecraft.item.ItemStack.EMPTY;
            StringBuilder bad = new StringBuilder();
            if (m.canUndo() || m.canRedo()) bad.append(" undo/redo before any snapshot;");
            m.saveHotbarSnapshot(new net.minecraft.item.ItemStack[]{E, null}, "Initial");
            if (m.getHotbarSnapshotCount() != 1 || m.canUndo()) bad.append(" first snapshot;");
            m.saveHotbarSnapshot(new net.minecraft.item.ItemStack[]{null, E}, "Modified 1");
            if (!m.canUndo() || m.canRedo()) bad.append(" second snapshot;");
            var back = m.undoHotbar();
            if (back == null || !"Initial".equals(back.description) || !m.canRedo()) bad.append(" undo;");
            var fwd = m.redoHotbar();
            if (fwd == null || !"Modified 1".equals(fwd.description)) bad.append(" redo;");
            m.undoHotbar();
            m.saveHotbarSnapshot(new net.minecraft.item.ItemStack[]{E, E}, "Branch 2");
            if (m.getHotbarSnapshotCount() != 2 || m.canRedo() || !"Branch 2".equals(m.getCurrentSnapshot().description)) {
                bad.append(" a snapshot after undo didn't cut the redo branch;");
            }
            var snap = new dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager.HotbarSnapshot(
                new net.minecraft.item.ItemStack[]{E, null}, "Test");
            net.minecraft.item.ItemStack[] target = new net.minecraft.item.ItemStack[2];
            snap.restore(target);
            if (target[0] != E || target[1] != E) bad.append(" restore left ").append(java.util.Arrays.toString(target)).append(';');
            snap.restore(null);
            m.recordUsage(net.minecraft.block.Blocks.STONE, "placed");
            m.clearHistory();
            m.clearHotbarHistory();
            if (!m.getAllHistory().isEmpty() || m.getHotbarSnapshotCount() != 0 || m.getCurrentSnapshot() != null) bad.append(" clear;");
            return bad.length() == 0
                ? "PASS hotbar snapshots save, undo, redo and cut the redo branch; restore fills nulls with EMPTY and takes"
                    + " a null target; clearing empties both histories"
                : "FAIL" + bad;
        } catch (Throwable t) {
            return "FAIL " + t;
        }
    }

    static boolean annotCamWas;
    static String resizeResult = "";
    static int[] resizeWas = {0, 0};
    static String resizeCollapsed;
    static Object resizeModalBefore;

    /** The settings modal open on the editor screen, or null. */
    static dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal openSettings() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        return scr.getModalCoordinator().getSettingsModal();
    }

    static int settingsPage(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal modal) {
        return modal == null ? -1 : modal.selectedCategory();
    }

    static Object modalOverlayBefore;
    static int modalScaleWas;
    static int rvTicks, rvPhase, rvScaleWas;
    static String rvSeen = "";

    /** The export modal's backdrop on the editor screen, or null. */
    static io.wispforest.owo.ui.container.FlowLayout exportOverlay() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        // through the getters, not reflection: a private-field lookup found nothing once the coordinator was split
        // (the overlay had moved to another coordinator) and the case reported the modal "closed"
        return scr.getModalCoordinator().tools().getExportOverlay();
    }
    /** views.saved_view_round_trip: 0 = going to A, 1 = saved and going to B, 2 = at B. */
    static int viewPhase = 0;
    static boolean viewSaved = false;
    /** views.saved_view_round_trip: whether the editor camera was on before it (it turns it off). */
    static boolean viewCamWas;

    /** annotations.pin_and_draw: the frame with the note showing; the cloud setting it turned off. */
    static int[] annotShot = null;
    static CloudRenderMode cloudsBefore = CloudRenderMode.FANCY;

    /** The current frame's pixels (ABGR), optionally saved as {@code file}; null if it failed. */
    /**
     * The share (percent) of the right dock's background showing magenta, or (bright) near-white —
     * sampled from a screenshot, below the header and above the status bar. Magenta has red and
     * blue high and green low, so the pixel byte order doesn't matter.
     */
    static int dockShare(boolean bright) {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return -1;
        int[] px = grabPixels(null);
        int fw = MC.getFramebuffer().textureWidth, fh = MC.getFramebuffer().textureHeight;
        if (px == null || px.length != fw * fh) return -1;
        double k = fw / (double) scr.width;
        int x0 = (int) ((scr.width - scr.getRightReservedWidth() + 3) * k), x1 = (int) ((scr.width - 3) * k);
        int y0 = (int) (40 * k), y1 = (int) ((scr.height - 24) * k);
        int n = 0, hit = 0;
        for (int y = y0; y < y1; y += 3) for (int x = x0; x < x1; x += 3) {
            int c = px[y * fw + x];
            int lo = c & 0xFF, mid = (c >> 8) & 0xFF, hi = (c >> 16) & 0xFF;
            n++;
            if (bright ? (lo > 200 && mid > 190 && hi > 180) : (lo > 170 && hi > 170 && mid < 90)) hit++;
        }
        return n == 0 ? -1 : hit * 100 / n;
    }

    static int[] grabPixels(String file) {
        try {
            NativeImage img = ScreenshotRecorder.takeScreenshot(MC.getFramebuffer());
            int w = img.getWidth(), hgt = img.getHeight();
            int[] px = new int[w * hgt];
            for (int y = 0; y < hgt; y++) for (int x = 0; x < w; x++) px[y * w + x] = img.getColor(x, y);
            if (file != null) img.writeTo(new File(file));
            img.close();
            return px;
        } catch (Throwable t) {
            LOGGER.warn("[EditorTest] frame grab failed: {}", t.toString());
            return null;
        }
    }

    /** Presses a key on the open editor screen, as the keyboard would. */
    static void pressKey(int keyCode, int modifiers) {
        if (MC.currentScreen == null) {
            LOGGER.warn("[EditorTest] no screen open for key {}", keyCode);
            return;
        }
        MC.currentScreen.keyPressed(keyCode, 0, modifiers);
    }

    /** ui.statusbar_fits_small_screen: the GUI scale and tool before it, its ticks. */
    static int barScaleWas, barTicks;
    static String barToolWas;

    /** display.rotate_selection: its ticks, the displays it found. */
    static int dispRotTicks;

    /** ui.quick_brush_options_only: what the left dock said, for the verdict. */
    static String quickBrushSeen = "";
    static int quickBrushTicks;

    /** Every label's and button's text under {@code root}, joined with " | ". */
    static String allText(io.wispforest.owo.ui.core.Component root) {
        StringBuilder sb = new StringBuilder();
        java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
        if (root != null) todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            String t = c instanceof io.wispforest.owo.ui.component.LabelComponent l ? l.text().getString()
                : c instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b.getMessage().getString() : "";
            if (!t.isBlank()) sb.append(t).append(" | ");
            if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
        }
        return sb.toString();
    }

    /** ui.quick_tool_options_only: the quick-tool buttons it presses in turn, what the dock said after each. */
    static final String[] QT_STEPS = { "quick.tool.shape", "select", "quick.brush.sculpt" };
    static final String[] qtTexts = new String[QT_STEPS.length];
    static int qtStep, qtTicks;
    static String qtMissing = "";

    /** Presses the quick tools' button with id quick.tool.{@code name}; notes it when there's none. */
    static void pressQuickTool(String name) {
        var btn = toolButton(name.contains(".") ? name : "quick.tool." + name);
        if (btn == null) qtMissing += " no " + name + " button";
        else btn.onPress();
    }

    /** The tools dock's button {@code id} ("quick.tool.brush"). */
    static io.wispforest.owo.ui.component.ButtonComponent toolButton(String id) {
        // scrolled into view first: a press on a button the row does not show is not taken
        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.reveal(id);
        return findById(io.wispforest.owo.ui.core.Component.class, id) instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
    }

    static String leftDockText() {
        return MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? allText(scr.getLeftDockContainer()) : "no editor";
    }

    /** ui.brush_picker: its step, ticks in the step, what it saw. */
    static int bpStep, bpTicks;
    static String bpSeen = "";

    /** The first component of {@code type} under the open screen's root. */
    static <T> T firstOf(Class<T> type) {
        var root = uiRoot();
        java.util.ArrayDeque<io.wispforest.owo.ui.core.Component> todo = new java.util.ArrayDeque<>();
        if (root != null) todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            if (type.isInstance(c)) return type.cast(c);
            if (c instanceof io.wispforest.owo.ui.core.ParentComponent pc) todo.addAll(pc.children());
        }
        return null;
    }

    static boolean pickerOpen() {
        return MC.currentScreen instanceof BuildPaliOwoMainScreen && findById(io.wispforest.owo.ui.core.Component.class, "picker.sphere") != null
            || findById(io.wispforest.owo.ui.core.Component.class, "picker.erosion") != null;
    }

    /** ui.feature_tool: its step, ticks in the step, what it saw. */
    static int ftStep, ftTicks;
    static String ftSeen = "";

    /** How many {@code blockId} blocks the server has in region {@code idx}'s box (up to 14 high). */
    static int serverCount(int idx, String blockId) {
        BlockPos min = regionMin(idx);
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            for (BlockPos q : BlockPos.iterate(min, min.add(REGION - 1, 14, REGION - 1)))
                if (net.minecraft.registry.Registries.BLOCK.getId(w.getBlockState(q).getBlock()).toString().equals(blockId)) n++;
            return n;
        }, -1);
    }

    /** ui.structure_tool / ui.text_tool: step, ticks, what they saw. */
    static int stStep, stTicks, stMark;
    static String stSeen = "";

    /** ui.tool_groups: what it saw, step by step. */
    static String tgSeen = "";
    static int tgTicks;

    /** Whether the tools dock's button {@code id} lies inside the shown part of its sideways row. */
    static boolean inToolRow(String id) {
        var b = findById(io.wispforest.owo.ui.core.Component.class, id);
        if (b == null || b.width() <= 0 || b.height() <= 0) return false;
        for (var p = b.parent(); p != null; p = p.parent()) {
            if (p instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) {
                return sc.width() > 0 && sc.height() > 0 && b.x() >= sc.x() && b.x() + b.width() <= sc.x() + sc.width() && b.y() >= sc.y() && b.y() + b.height() <= sc.y() + sc.height();
            }
        }
        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
            var dock = scr.getLeftDockContainer();
            return dock != null && dock.width() > 0 && dock.height() > 0
                && b.x() >= dock.x() && b.x() + b.width() <= dock.x() + dock.width()
                && b.y() >= dock.y() && b.y() + b.height() <= dock.y() + dock.height();
        }
        return false;

    }

    /** ui.palette_hub: what it saw, step by step, and the argument hint. */
    static String wkSeen = "", wkHint = "";
    static int wkTicks;

    /** Types {@code text} into the open command palette. */
    static void paletteType(String text) {
        if (findById(io.wispforest.owo.ui.core.Component.class, "palette.input") instanceof io.wispforest.owo.ui.component.TextBoxComponent box) {
            box.setText(text);
            box.setCursorToEnd(false);
        }
    }

    /** The palette's hint or error line ("palette.hint", "palette.error"). */
    static String paletteLabel(String id) {
        return findById(io.wispforest.owo.ui.core.Component.class, id) instanceof io.wispforest.owo.ui.component.LabelComponent l ? l.text().getString() : "";
    }

    /** ui.pattern_bar: step, ticks, what it saw. */
    static int pbStep, pbTicks;
    static String pbSeen = "";

    /** palette.pick_block: ticks since it opened the palette. */
    static int palStep;

    /** ui.material_typed: step, ticks, what it saw. */
    static int mtStep, mtTicks;
    static String mtSeen = "";

    /** ui.splitter_keeps_right_bar: ticks, the left dock's width and the right bar's right edge before, what it saw. */
    static int spTicks, spLeftWas, spBarRightWas, spScaleWas;
    static String spSeen = "";

    static void add(List<Case> CASES) {
        // 마스크 패널 — "설정" 버튼이 /bp edit mask 를 채팅 글로 보내 아무 일도 없었다(경로도 없었다).
        //     그리고 plain mask 는 생성기만 따른다: 패널은 모든 편집에 걸리는 전역 마스크(gmask)여야 한다.
        //     이제 패킷으로 util mask 를 돌린다: 돌·공기·돌 한 줄에 마스크 stone 을 걸고 흙으로
        //     채우면 돌 두 칸만 흙이 되고 가운데 공기는 그대로여야 한다. 끝나면 마스크를 푼다.
        CASES.add(new Case("gui.mask_panel_via_packet", 84,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(3, 1, 1));
                GuiEditorPackets.op("set", "stone");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(2, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(2, 1, 1));
                GuiEditorPackets.op("set", "air");
            },
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(84).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(84).add(3, 1, 1));
                EditCommandHelper.sendGlobalMaskCommand("stone");    // the mask panel's "set" button
                GuiEditorPackets.op("set", "dirt");
            },
            () -> serverHas(regionMin(84).add(1, 1, 1), "minecraft:stone")
                && serverHas(regionMin(84).add(2, 1, 1), "minecraft:air")
                && serverHas(regionMin(84).add(3, 1, 1), "minecraft:stone"),
            () -> {
                boolean ends = serverHas(regionMin(84).add(1, 1, 1), "minecraft:dirt")
                        && serverHas(regionMin(84).add(3, 1, 1), "minecraft:dirt");
                boolean gapKept = serverHas(regionMin(84).add(2, 1, 1), "minecraft:air");
                EditCommandHelper.sendGlobalMaskCommand("");         // the panel's "clear" button
                return (ends && gapKept)
                    ? "PASS the mask panel's stone mask reached the server: the fill turned only the two stones to dirt"
                    : "FAIL ends dirt=" + ends + " middle still air=" + gapKept
                        + " (the middle filled = no mask: the button's command never ran)";
            }, 3));

        // 저장된 시점 — Axiom 의 Views. A 에서 저장 → B 로 이동 → 불러오면 A(와 그때 방향)로 돌아온다.
        //     파일(config/buildpali/views.json)에 남고, 지우면 목록에서 빠진다.
        CASES.add(new Case("views.saved_view_round_trip", 88,
            () -> {},
            () -> {
                viewPhase = 0;
                viewSaved = false;
                // the player's view: with the editor camera on, a view is the camera's (saved from it, gone to by
                // moving it), so this only passed after a case that happened to leave the camera off
                viewCamWas = EditorCameraManager.isActive();
                if (viewCamWas) EditorCameraManager.disable(MC);
                SavedViewStore.delete("harness_view");
                teleportLooking(regionMin(88).add(2, 1, 2), 90f, 10f);
            },
            () -> SavedViewStore.go("harness_view"),
            () -> {
                BlockPos a = regionMin(88).add(2, 1, 2), b = regionMin(88).add(9, 1, 9);
                if (viewPhase == 0 && MC.player.getBlockPos().equals(a)) {
                    viewSaved = SavedViewStore.save("harness_view");
                    GuiEditorPackets.teleport(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0f, 0f);
                    viewPhase = 1;
                } else if (viewPhase == 1 && MC.player.getBlockPos().equals(b)) {
                    viewPhase = 2;
                    return true;                                   // at B: now go back to the view
                }
                return false;
            },
            () -> {
                BlockPos a = regionMin(88).add(2, 1, 2);
                boolean back = MC.player.getBlockPos().equals(a);
                float yaw = MC.player.getYaw();
                boolean inFile;
                try {
                    inFile = Files.readString(new File("config/buildpali/views.json").toPath()).contains("harness_view");
                } catch (Exception e) {
                    inFile = false;
                }
                SavedViewStore.delete("harness_view");
                if (viewCamWas) EditorCameraManager.enable(MC);
                boolean gone = SavedViewStore.list().stream()
                        .noneMatch(v -> v.name().equals("harness_view"));
                boolean facing = Math.abs(MathHelper.wrapDegrees(yaw - 90f)) < 1f;
                return (viewSaved && viewPhase == 2 && back && facing && inFile && gone)
                    ? "PASS saved a view at A, walked to B, went back to A facing the same way; it was in views.json and deleting it worked"
                    : "FAIL saved=" + viewSaved + " reachedB=" + (viewPhase == 2) + " backAtA=" + back + " (at " + MC.player.getBlockPos()
                        + ") yaw=" + yaw + " inFile=" + inFile + " deleted=" + gone;
            }, 0));

        // 메모(Annotations) — Axiom 처럼 블록에 단 메모가 월드에 떠 보인다. 메모를 달고 그쪽을 보면
        //     화면에 노란 글자가 그려지고, 파일에 남으며, 지우면 목록에서 빠진다.
        CASES.add(new Case("annotations.pin_and_draw", 96,
            () -> {},
            () -> {
                // the player's view: the editor camera (on whenever the editor screen opens) would not
                // follow the teleport below, so the note was only in view if an earlier case turned it off
                annotCamWas = EditorCameraManager.isActive();
                if (annotCamWas) EditorCameraManager.disable(MC);
                AnnotationStore.setVisible(true);
                if (!Boolean.getBoolean("buildpali.editorTest.noteControl")) {   // negative control: no note
                    AnnotationStore.add("HARNESS NOTE", regionMin(96).add(6, 1, 6));
                }
                cloudsBefore = MC.options.getCloudRenderMode().getValue();
                MC.options.getCloudRenderMode().setValue(CloudRenderMode.OFF);   // they drift
                teleportLooking(regionMin(96).add(6, 2, 1), 0f, 5f);    // facing it from 5 blocks
            },
            () -> {
                // the frame with the note, then hide notes: verify's frame is the same view without it
                annotShot = grabPixels("editor-test-annotation.png");
                AnnotationStore.setVisible(false);
            },
            () -> {
                int[] without = grabPixels(null);
                MC.options.getCloudRenderMode().setValue(cloudsBefore);
                if (annotCamWas) EditorCameraManager.enable(MC);
                int changed = 0;
                int fw = MC.getFramebuffer().textureWidth, fh = MC.getFramebuffer().textureHeight;
                if (annotShot != null && without != null && annotShot.length == without.length && without.length == fw * fh) {
                    // only around the middle of the view, where the note straight ahead is drawn
                    for (int y = fh / 3; y < fh * 2 / 3; y++) for (int x = fw / 4; x < fw * 3 / 4; x++) {
                        int i = y * fw + x;
                        int a = annotShot[i], b = without[i];
                        int d = Math.abs((a & 0xFF) - (b & 0xFF)) + Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF))
                                + Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF));
                        if (d > 60) changed++;
                    }
                }
                AnnotationStore.setVisible(true);
                boolean inFile;
                try {
                    inFile = Files.readString(new File("config/buildpali/annotations.json").toPath()).contains("HARNESS NOTE");
                } catch (Exception e) {
                    inFile = false;
                }
                var note = AnnotationStore.list().stream()
                        .filter(a -> a.text().equals("HARNESS NOTE")).findFirst().orElse(null);
                boolean removed = note != null && AnnotationStore.remove(note)
                        && AnnotationStore.list().stream()
                            .noneMatch(a -> a.text().equals("HARNESS NOTE"));
                return (changed > 150 && inFile && removed)
                    ? "PASS the note was drawn (" + changed + " pixels go when notes are hidden), saved to annotations.json, and deleted"
                    : "FAIL pixelsTheNoteDrew=" + changed + " (want >150) inFile=" + inFile + " removed=" + removed;
            }, 0));

        // 블록 팔레트 — 팔레트 패널은 패턴 편집기가 됐다: 팔레트를 열면 편집기가 열리고, 재질이 한 블록이면 목록의 블록을
        //     누르는 것이 그 블록으로 바꾸기다. "gold_block" 으로 찾아 누르고 적용하면 브러시·도형·채우기 재질이 금 블록이 된다.
        CASES.add(new Case("palette.pick_block", 97,
            () -> palStep = 0,
            () -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set("stone");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateRightPanel(DockablePanel.PanelType.INVENTORY);
            },
            () -> { },
            () -> {
                palStep++;
                if (palStep == 8) {
                    var box = findById(io.wispforest.owo.ui.core.Component.class, "catalog.search");
                    if (box instanceof io.wispforest.owo.ui.component.TextBoxComponent t) t.setText("gold_block");
                }
                if (palStep == 14) {
                    screenshot("editor-test-palette.png");
                    var gold = findById(io.wispforest.owo.ui.core.Component.class, "catalog.gold_block") instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
                    if (gold != null) gold.onPress();
                }
                if (palStep == 18) {
                    var apply = findButtonById("pattern.apply");
                    if (apply != null) apply.onPress();
                }
                return palStep > 24;
            },
            () -> {
                var st = EditorState.get();
                String mat = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get();
                boolean picked = "gold_block".equals(mat) && "gold_block".equals(st.brushBlock) && "gold_block".equals(st.shapePreviewMaterial);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set("stone");
                return picked
                    ? "PASS the palette opened the pattern editor; gold_block picked there became the brush, shape and fill material"
                    : "FAIL material=" + mat + " brush=" + st.brushBlock + " shape=" + st.shapePreviewMaterial;
            }, 0));

        // 다시 짓기 애니메이션 — Axiom 의 Animated Rebuild 창. 3×4×3 돌 기둥을 선택하고 월드 패널의
        //     "아래에서 위로" 를 누르면(틱당 1블록) 중간에는 클라이언트에서 윗부분이 비어 보이지만 서버의
        //     블록은 36개 그대로여야 하고(월드는 안 바뀐다), 끝나면 클라이언트도 36개 다 보인다.
        CASES.add(new Case("window.animated_rebuild", 115,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(115).add(4, 1, 4));
                GuiEditorPackets.selectPos(2, regionMin(115).add(6, 4, 6));
                GuiEditorPackets.op("set", "stone");
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            () -> {
                var st = EditorState.get();
                st.updatePos1(regionMin(115).add(4, 1, 4));
                st.updatePos2(regionMin(115).add(6, 4, 6));
                AnimatedRebuild.speed = 1;   // the slider's value
                var btn = findButton(Text.translatable("gui.panel.rebuild.order.bottom_up").getString());
                if (btn != null) btn.onPress();
                rebuildStarted = AnimatedRebuild.remaining();
            },
            () -> {
                BlockPos r = regionMin(115);
                int clientStone = 0, serverStone = 0;
                for (BlockPos p : BlockPos.iterate(r.add(4, 1, 4), r.add(6, 4, 6))) {
                    if (MC.world.getBlockState(p).isOf(Blocks.STONE)) clientStone++;
                    if (serverHas(p.toImmutable(), "minecraft:stone")) serverStone++;
                }
                rebuildMidClient = clientStone;
                rebuildMidServer = serverStone;
                rebuildTopHidden = MC.world.getBlockState(r.add(4, 4, 4)).isAir();   // a top corner comes back last
            },
            () -> true,
            () -> {
                BlockPos r = regionMin(115);
                int clientStone = 0;
                for (BlockPos p : BlockPos.iterate(r.add(4, 1, 4), r.add(6, 4, 6))) {
                    if (MC.world.getBlockState(p).isOf(Blocks.STONE)) clientStone++;
                }
                boolean done = !AnimatedRebuild.running();
                AnimatedRebuild.stop();
                AnimatedRebuild.speed = 20;
                if (worldSidebarOpened
                        && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.toggleRightSidebarCollapse();
                }
                boolean mid = rebuildMidClient > 0 && rebuildMidClient < 36 && rebuildTopHidden;
                return (rebuildStarted == 36 && mid && rebuildMidServer == 36 && clientStone == 36 && done)
                    ? "PASS the World panel's rebuild hid 36 blocks on screen and brought them back bottom-up"
                        + " (mid-way " + rebuildMidClient + "/36 shown, a top corner still hidden) while the server kept all 36"
                    : "FAIL started=" + rebuildStarted + " midClient=" + rebuildMidClient + " topHidden=" + rebuildTopHidden
                        + " midServer=" + rebuildMidServer + "/36 endClient=" + clientStone + "/36 done=" + done;
            }, 1));

        // 스타일 편집기 — Axiom 의 Style Editor. 창 배경을 자홍색으로 바꾸면 오른쪽 도크가 실제로
        //     자홍색으로 칠해져야 하고(예전 테마 설정은 저장만 되고 아무 데서도 안 읽혔다), 내보낸 한 줄을
        //     초기화 뒤 가져오면 다시 같은 색이 된다. 설정 창의 "라이트" 프리셋 버튼은 도크를 밝게 한다.
        //     끝나면 원래 스타일로 되돌린다.
        CASES.add(new Case("ui.style_editor_recolors", 128,
            () -> {
                styleBefore = EditorStyle.export();
                styleStep = 0;
                // the dial unfolded: the window background shows round it (the picture under it is opaque)
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDialOpen(true);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    // activateRightPanel opens the dock (also one the layout hid); flipping the user's
                    // collapse here left it shut for the cases after
                    worldSidebarOpened = false;
                    { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                }
            },
            () -> styleStep = 0,
            () -> {},
            // one step per tick, so a frame is drawn between a change and the screenshot of it
            () -> {
                switch (styleStep++) {
                    case 0 -> {
                        // the panel's top (the dial) on screen: an earlier case may have left it scrolled down
                        UtilCases.scrollToTop(findById(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial.class,
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.TIME_DIAL_ID));
                    }
                    case 1 -> {
                        styleMagentaBefore = dockShare(false);
                        EditorStyle.setOverride(EditorStyle.Token.WINDOW_BG, 0xFFFF00FF);
                        styleExported = EditorStyle.export();
                    }
                    case 3 -> {
                        styleMagentaSet = dockShare(false);
                        EditorStyle.resetOverrides();
                    }
                    case 5 -> {
                        styleMagentaReset = dockShare(false);
                        String why = EditorStyle.importStyle(styleExported);
                        styleImportError = why == null ? "" : why;
                    }
                    case 7 -> {
                        styleMagentaImported = dockShare(false);
                        EditorStyle.resetOverrides();
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openSettingsModal(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_THEME);
                    }
                    case 11 -> {   // the settings window's light preset button, pressed as a click does
                        var light = findButton(Text.translatable("gui.settings.theme.preset.light").getString());
                        styleLightButton = light != null;
                        if (light != null) light.onPress();
                        stylePresetLight = EditorStyle.preset() == 3;
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeSettingsModal();
                    }
                    case 13 -> {
                        styleBright = dockShare(true);
                        EditorStyle.setPreset(0);
                        styleSaved = EditorState.get().styleOverrides;
                        return true;
                    }
                    default -> { }
                }
                return false;
            },
            () -> {
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDialOpen(false);
                EditorStyle.importStyle(styleBefore);   // the style as it was
                if (worldSidebarOpened && MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.toggleRightSidebarCollapse();
                boolean ok = styleMagentaBefore >= 0 && styleMagentaBefore < 2 && styleMagentaSet >= 15 && styleMagentaReset < 2
                    && styleImportError.isEmpty() && styleMagentaImported >= 15 && styleExported.contains("window_bg=FFFF00FF")
                    && styleLightButton && stylePresetLight && styleBright >= 15 && styleSaved.startsWith("BPStyle1");
                return ok
                    ? "PASS window background magenta: the dock turned magenta (" + styleMagentaSet + "% of it), reset cleared it,"
                        + " importing the exported line brought it back (" + styleMagentaImported + "%); the settings window's light"
                        + " preset button lit the dock (" + styleBright + "% bright); the style is saved with the settings"
                    : "FAIL magenta before/set/reset/imported=" + styleMagentaBefore + "/" + styleMagentaSet + "/" + styleMagentaReset
                        + "/" + styleMagentaImported + "% import='" + styleImportError + "' exported=" + styleExported
                        + " lightButton=" + styleLightButton + " preset->light=" + stylePresetLight + " bright=" + styleBright + "%"
                        + " saved=" + styleSaved;
            }, 0));

        // 9k) 에디터 단축키 — 설정 창에서 바꿀 수는 있었지만 에디터 안에서는 아무 동작도 안 했다.
        //     실제 에디터 화면의 keyPressed 로 누른다(화면 → 디스패처 → 패킷 전부 실제 경로).
        CASES.add(new Case("keys.ctrl_z_undoes", 56,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(56).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(56).add(1, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_Z, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL),
            () -> !isBlock(regionMin(56).add(1, 1, 1), "minecraft:gold_block")
                ? "PASS Ctrl+Z in the editor undid the set"
                : "FAIL gold still there after Ctrl+Z", 0));

        CASES.add(new Case("keys.r_rotates_clipboard", 57,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(57).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(57).add(1, 1, 1));
                GuiEditorPackets.op("set", "oak_stairs[facing=east,half=top]");
            },
            () -> GuiEditorPackets.op("copy"),
            () -> {
                pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_R, 0);                 // rotate packet, then
                GuiEditorPackets.pasteAt(regionMin(57).add(4, 1, 1));       // the paste packet
            },
            () -> {
                String st = stairState(regionMin(57).add(4, 1, 1));
                return "south/top".equals(st)
                    ? "PASS R rotated the clipboard 90 degrees: pasted stair faces south"
                    : "FAIL pasted stair: " + st + " (expected south/top; east/top = R did nothing)";
            }, 2));

        // 9k') Ctrl+C / Ctrl+V — 키맵에 아예 없던 복사/붙여넣기. 붙여넣기는 버튼과 같이 미리보기 자리에.
        CASES.add(new Case("keys.ctrl_c_ctrl_v", 58,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(58).add(1, 1, 1));
                GuiEditorPackets.selectPos(2, regionMin(58).add(2, 1, 1));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_C, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL),
            () -> {
                BlockPos r = regionMin(58);
                ViewportRaycastManager.setTestRay(
                        new Vec3d(r.getX() + 1.5, r.getY() + 10, r.getZ() + 1.5),
                        new Vec3d(0, -1, 0));          // top face of +(1,1,1)
                try {
                    pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_V, org.lwjgl.glfw.GLFW.GLFW_MOD_CONTROL);
                } finally {
                    ViewportRaycastManager.setTestRay(null, null);
                }
            },
            () -> EditorState.get().clipboardPreviewActive
                    && ClipboardGhostStore.getBlocks().size() == 2,
            () -> {
                boolean a = isBlock(regionMin(58).add(1, 2, 1), "minecraft:gold_block");
                boolean b = isBlock(regionMin(58).add(2, 2, 1), "minecraft:gold_block");
                return (a && b)
                    ? "PASS Ctrl+C copied, Ctrl+V pasted on the face under the cursor"
                    : "FAIL pasted at +(1,2,1)=" + a + " +(2,2,1)=" + b;
            }, 2));

        // AI 설정 — API 키 칸이 64자에서 잘렸고(요즘 키는 100자가 넘는다) 가려지지 않았고, 키가 편집기 설정 파일에도
        //     평문으로 들어갔고, 제공자 목록은 아무것도 바꾸지 않았다(늘 OpenAI 주소로). 이제 실제 설정 패널에서
        //     Claude 를 고르고 108자 키를 넣으면 AI 설정 파일에 Anthropic 주소·모델·키 전체가 들어가고, 편집기 설정
        //     파일에는 키가 없고, 칸을 비워도 키는 남는다. 로컬 주소는 호스트만 줘도 대화 경로가 붙는다.
        //     개발 환경의 두 설정 파일은 끝나고 원래대로 되돌린다.
        CASES.add(new Case("settings.ai_provider_key", 200,
            () -> {},
            () -> aiKeyResult = aiProviderKeyCheck(),
            () -> aiKeyResult,
            0));

        // 설정 창 — 74개 중 41개가 저장만 되고 효과가 없었고, 코어·AI 설정은 파일에 쓰기만 하고 다시 읽히지
        //     않았다. 이제 효과 없는 줄은 빠졌고(지형·3D 페이지는 통째로), 남은 페이지는 모두 만들어지며, 코어 설정을
        //     바꾸면 파일이 바뀌고 /bp sys reload 로 서버가 새 값을 쓴다(싱글플레이). 설정 파일은 끝나고 되돌린다.
        CASES.add(new Case("settings.pages_apply", 201,
            () -> settingsApplyResult = settingsPagesCheck(),
            () -> dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.applyPendingReloads(),
            () -> settingsApplyVerify(),
            0));

        // 핫바 스냅샷 기록(BlockHistoryManager) — 단위 테스트는 ItemStack 이 게임 초기화를 요구해 늘 실패했다(3건).
        //     게임이 뜬 여기서 같은 검사를 한다: 저장·Undo·Redo·분기 절단, null·크기 불일치에 안전한 복원, 비우기.
        CASES.add(new Case("creative.hotbar_history", 204,
            () -> {},
            () -> hotbarHistoryResult = hotbarHistoryCheck(),
            () -> hotbarHistoryResult,
            0));

        // 창 크기 변경 — 설정 창을 연 채 창 크기를 바꾸면, init() 이 설정 창을 닫고 새로 열어 첫 페이지로 돌아갔고
        //     검색·스크롤·펼친 섹션·저장 안 한 단축키 기준점이 사라졌다. 건축 페이지를 스크롤하고 섹션 하나를 접은 뒤
        //     화면 크기를 바꾸면, 같은 페이지·같은 스크롤·같은 섹션 상태로 새 크기에 맞춰져야 한다. 크기는 되돌린다.
        CASES.add(new Case("settings.survives_resize", 206,
            () -> {
                resizeResult = "FAIL not run";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    resizeWas = new int[]{scr.width, scr.height};
                    scr.modals().openSettingsModal(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD);
                }
            },
            () -> {
                var modal = openSettings();
                if (modal == null) { resizeResult = "FAIL no settings modal open"; return; }
                modal.restoreDetailScroll(80);
                var open = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.expandedByTitle();
                resizeCollapsed = open.entrySet().stream().filter(java.util.Map.Entry::getValue).map(java.util.Map.Entry::getKey)
                    .findFirst().orElse(null);
                if (resizeCollapsed != null) {
                    dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.restoreExpanded(
                        java.util.Map.of(resizeCollapsed, false));
                }
                resizeModalBefore = modal;
            },
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.resize(MC, resizeWas[0] - 40, resizeWas[1] - 20);
            },
            () -> {
                var modal = openSettings();
                String out;
                if (modal == null) {
                    out = "FAIL the settings modal closed on resize";
                } else {
                    int page = settingsPage(modal);
                    double scrolled = modal.detailScrollOffset();
                    Boolean sectionOpen = resizeCollapsed == null ? null
                        : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection.expandedByTitle().get(resizeCollapsed);
                    boolean ok = modal == resizeModalBefore
                        && page == dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD
                        && scrolled > 0 && (resizeCollapsed == null || Boolean.FALSE.equals(sectionOpen));
                    out = (ok ? "PASS " : "FAIL ") + "after a resize the settings stayed on page " + page + " (building "
                        + dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal.CAT_BUILD + "), same modal "
                        + (modal == resizeModalBefore) + ", scrolled " + Math.round(scrolled) + ", section '" + resizeCollapsed
                        + "' open=" + sectionOpen;
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.resize(MC, resizeWas[0], resizeWas[1]);
                    scr.modals().closeSettingsModal();
                }
                return out;
            }, 0));

        // 창 크기 변경(모든 모달) — 모달 배경과 카드는 열 때의 창 크기로 고정돼, 연 채로 창 크기가 바뀌면 배경이 창을
        //     다 덮지 못하거나(그 밖의 클릭이 아래 UI 로 샜다) 카드가 창보다 컸다. GUI 배율을 바꿔 진짜 크기 변경을
        //     일으키면, 열려 있던 내보내기 모달의 배경이 새 창 크기가 되고 카드가 그 안에 들어와야 한다(같은 모달).
        // 커맨드 팔레트, 작은 화면 — GUI 배율 3(창 854 폭 → 284)에서 팔레트를 열면, 모든 버튼 글자가 버튼 안에
        //     들어오고 모든 안내 글자가 카드 안에 있어야 한다(854x480 창은 배율 2까지라 427 폭에서 잰다). 버튼 글자는 가운데 정렬이라 버튼보다 길면 양끝이
        //     잘렸다(4열 고정 = 56px 버튼에 "3D Shape Generator" 약 100px), 모드 안내 줄은 카드를 넘쳤다.
        // 모든 패널과 모달 열기 — 레이아웃 감사가 멀티 그라디언트 모달이 여는 순간 게임을 멈추게 하는 걸 찾았다
        //     (줄바꿈 흐름에 내용 너비를 줘서 예외, 반쯤 붙은 트리를 그리다 크래시). 각각 열고, 예외 없이 열리는지와
        //     에디터 트리의 부모 연결이 온전한지 본 뒤 닫는다.
        CASES.add(new Case("ui.every_panel_and_modal_opens", 210,
            () -> openProblems.clear(),
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
                    openProblems.add("the editor isn't open");
                    return;
                }
                for (var t : LayoutAudit.targets()) {
                    try {
                        t.open().accept(scr);
                    } catch (Throwable e) {
                        openProblems.add(t.name() + " threw " + e);
                    }
                    var root = uiRoot();
                    if (root != null && LayoutAudit.brokenParents(root)) openProblems.add(t.name() + " left the tree broken");
                    for (int i = 0; i < 6 && scr.getModalCoordinator().closeTransientModals(); i++) { }
                }
            },
            () -> openProblems.isEmpty()
                ? "PASS every dock panel and modal (" + LayoutAudit.targets().size() + ") opened and closed with the tree whole"
                : "FAIL " + String.join("; ", openProblems), 0));

        // 아이콘 — 16x16 선화 세트. 코드가 부르는 icons16 텍스처가 전부 있는지(없으면 보라·검정 체크무늬), 도구 사이드바를
        //     연 채로 찍어 둔다(editor-test-tools.png).
        CASES.add(new Case("ui.icons_load", 210,
            () -> {},
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().ensureLeftDockVisible();
                }
            },
            () -> {
                screenshot("editor-test-tools.png");
                List<String> missing = new ArrayList<>();
                int checked = 0;
                for (String name : iconsInCode()) {
                    checked++;
                    var id = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.icon16(name);
                    if (MC.getResourceManager().getResource(id).isEmpty()) missing.add(name);
                }
                return (missing.isEmpty() ? "PASS all " + checked + " icons the code asks for load"
                    : "FAIL icons missing: " + missing) + "; the tool dock is in editor-test-tools.png";
            }, 0));

        // 상단바 좌우 버튼 — 좁은 화면(에디터 배율 2 → 427폭)에서는 도크 하나가 레이아웃에 의해 접힌다. 그 쪽 버튼은
        //     '펼치기'로 보여야 하고(사용자 설정만 보던 때는 '접기'로 남았다), 누르면 그쪽이 열리고 반대쪽이 접혀야 한다.
        // 도크는 활성 탭을 보여준다 — 탭 끌기·저장된 배치·문맥 메뉴는 다시 짓지 않고 활성 탭만 바꿨고, 그러면 탭은
        //     '바이옴'인데 내용은 '월드'가 남았다(tool.clentaminator 가 전체 실행에서만 실패한 이유). 그 길처럼 탭만 바꾸고
        //     다음 프레임에 내용이 그 탭의 것인지 본다.
        CASES.add(new Case("ui.dock_follows_active_tab", 210,
            () -> dockTabSeen = "",
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.MONITORING); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || scr.getTabStateManager() == null) {
                    dockTabSeen = "no editor";
                    return;
                }
                var right = scr.getTabStateManager().getTabManager("right");
                String before = ToolCases.firstRightRow(scr);
                int jobs = -1;
                for (int i = 0; right != null && i < right.getTabs().size(); i++) {
                    var t = right.getTabs().get(i);
                    if (t.panel != null && t.panel.panelType == DockablePanel.PanelType.MONITORING) jobs = i;
                }
                if (jobs < 0) {
                    dockTabSeen = "no jobs tab on the right";
                    return;
                }
                right.setActiveTab(jobs);   // as a tab drag or the saved layout does: no rebuild
                dockTabSeen = "world panel first: " + before;
            },
            () -> {
                String now = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? ToolCases.firstRightRow(scr) : "no editor";
                String jobsHeader = Text.translatable("gui.panel.jobs.header").getString();
                boolean ok = dockTabSeen.contains(Text.translatable("gui.panel.world.header").getString())
                    && now.contains(jobsHeader);
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) { dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView.setDetail(null); scr.activateRightPanel(DockablePanel.PanelType.WORLD); }
                return (ok ? "PASS the tab switched without a rebuild, and the dock followed it: " : "FAIL ")
                    + dockTabSeen + "; after the switch " + now + " (wanted '" + jobsHeader + "')";
            }, 0));

        CASES.add(new Case("ui.side_buttons_follow_docks", 210,
            () -> sideSeen = "",
            () -> {
                sideScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 2;
                MC.onResolutionChanged();
            },
            () -> {
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || scr.getActivitySidebarManager() == null) {
                    sideSeen = "no editor";
                    return;
                }
                var side = scr.getActivitySidebarManager();
                String before = sideState(side);
                var hiddenBtn = sideButton(side.isRightDockCollapsed());
                if (hiddenBtn != null) hiddenBtn.onPress();
                sideSeen = before + " | pressed the hidden side's button";
            },
            () -> {
                // read after some frames: the buttons take their glyph as they're drawn
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    sideSeen += " | " + sideState(scr.getActivitySidebarManager());
                }
                EditorState.get().editorGuiScale = sideScaleWas;
                MC.onResolutionChanged();
                // before: exactly one side hidden, its button '펼치기'; after: that side shown, the other hidden, both right
                String[] parts = sideSeen.split(" \\| ");
                boolean ok = parts.length == 3 && parts[0].contains("buttons match") && parts[2].contains("buttons match")
                    && !parts[0].replaceAll(".*left (shown|hidden).*right (shown|hidden).*", "$1$2")
                        .equals(parts[2].replaceAll(".*left (shown|hidden).*right (shown|hidden).*", "$1$2"))
                    && (parts[0].contains("left hidden") ^ parts[0].contains("right hidden"));
                return (ok ? "PASS " : "FAIL ") + sideSeen;
            }, 0));

        CASES.add(new Case("ui.palette_fits_small_screen", 210,
            () -> {},
            () -> {
                paletteScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 3;   // the window allows 2 at most: 427x240
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openCommandPalette();
                // a search, so the list has rows with their descriptions
                if (findById(io.wispforest.owo.ui.core.Component.class, "palette.input") instanceof io.wispforest.owo.ui.component.TextBoxComponent box)
                    box.setText(Text.translatable("gui.panel.edit.replace").getString());
            },
            () -> {
                String out;
                var overlay = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? scr.getModalCoordinator().getCommandPaletteOverlay() : null;
                if (overlay == null || overlay.children().isEmpty()) {
                    out = "FAIL the command palette didn't open";
                } else {
                    var card = overlay.children().get(0);
                    var font = MC.textRenderer;
                    int buttons = 0, labels = 0, rows = 0;
                    List<String> clipped = new ArrayList<>();
                    for (var c : descendants(card)) {
                        if (c.id() != null && c.id().startsWith("palette.row.")) rows++;
                        if (c instanceof io.wispforest.owo.ui.component.ButtonComponent b) {
                            buttons++;
                            int textW = font.getWidth(b.getMessage());
                            if (textW > b.getWidth() - 4) clipped.add("button '" + b.getMessage().getString() + "' " + textW + ">" + (b.getWidth() - 4));
                        } else if (c instanceof io.wispforest.owo.ui.component.LabelComponent l) {
                            labels++;
                            if (l.x() < card.x() || l.x() + l.width() > card.x() + card.width()) {
                                clipped.add("label '" + l.text().getString() + "' at " + l.x() + "+" + l.width() + " outside card " + card.x() + "+" + card.width());
                            }
                        }
                    }
                    boolean cardOnScreen = card.x() >= 0 && card.x() + card.width() <= MC.currentScreen.width;
                    out = (clipped.isEmpty() && cardOnScreen && buttons >= 1 && rows >= 1 ? "PASS " : "FAIL ") + "at GUI scale " + (int) MC.getWindow().getScaleFactor() + " (" + MC.currentScreen.width
                        + " wide) the palette card is " + card.width() + " wide; " + rows + " result rows, " + buttons + " buttons and " + labels
                        + " labels, clipped: " + (clipped.isEmpty() ? "none" : clipped.subList(0, Math.min(4, clipped.size())));
                }
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.getModalCoordinator().closeCommandPaletteModal();
                EditorState.get().editorGuiScale = paletteScaleWas;
                MC.onResolutionChanged();
                return out;
            }, 0));


        // 작은 화면의 하단바 — 427 폭(GUI 배율 3)에서 붓을 든 채로 하단바 글자가 서로 겹치거나 바 밖으로 나가지 않아야
        //     한다(예전엔 전부 한 줄에 넣어 가운데 안내가 좌표 위로 겹쳤다). 무엇이 남았는지 보고, 사진을 남긴다.
        CASES.add(new Case("ui.statusbar_fits_small_screen", 210,
            () -> {},
            () -> {
                var st = EditorState.get();
                barScaleWas = st.editorGuiScale;
                barToolWas = st.activeTool;
                st.activateBrushPaintTool("sphere", "stone", 4);   // the tool badge on, the longest bar
                st.editorGuiScale = 3;
                MC.onResolutionChanged();
                barTicks = 0;
            },
            () -> {},
            () -> ++barTicks > 12,   // the bar rebuilds every 250 ms
            () -> {
                String out;
                var bar = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? scr.getStatusBarManager() : null;
                if (bar == null || bar.bar() == null) {
                    out = "FAIL no status bar";
                } else {
                    var labels = bar.parts();
                    var b = bar.bar();
                    List<String> bad = new ArrayList<>();
                    for (int i = 0; i < labels.size(); i++) {
                        var a = labels.get(i);
                        if (a.x() < b.x() || a.x() + a.width() > b.x() + b.width()) bad.add("'" + dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliStatusBar.partName(a) + "' outside the bar");
                        for (int j = i + 1; j < labels.size(); j++) {
                            var c = labels.get(j);
                            if (a.x() < c.x() + c.width() && c.x() < a.x() + a.width()) {
                                bad.add("'" + dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliStatusBar.partName(a) + "' over '" + dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliStatusBar.partName(c) + "'");
                            }
                        }
                    }
                    screenshot("editor-test-statusbar.png");
                    List<String> shown = new ArrayList<>();
                    for (var l : labels) shown.add(dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliStatusBar.partName(l));
                    out = (bad.isEmpty() && labels.size() >= 3 ? "PASS " : "FAIL ") + "at " + MC.currentScreen.width + " wide the bar shows "
                        + shown + (bad.isEmpty() ? ", nothing overlapping" : "; " + bad.subList(0, Math.min(3, bad.size())));
                }
                var st = EditorState.get();
                st.deactivateActiveTool();
                if (barToolWas != null) st.activeTool = barToolWas;
                st.editorGuiScale = barScaleWas;
                MC.onResolutionChanged();
                return out;
            }, 0));


        // 디스플레이로 회전 — 선택 영역을 30° (Y) 블록 디스플레이로: 블록은 사라지고, 블록마다 디스플레이 하나가 그 블록을
        //     정확히 돌린 자리에 놓인다(디스플레이 변환으로 계산한 꼭짓점이 블록의 꼭짓점을 30° 돌린 곳). 되돌리기는 한 번에.
        CASES.add(new Case("display.rotate_selection", 214,
            () -> {
                GuiEditorPackets.selectPos(1, regionMin(214).add(4, 2, 4));
                GuiEditorPackets.selectPos(2, regionMin(214).add(6, 2, 4));
                GuiEditorPackets.op("set", "gold_block");
            },
            () -> {
                dispRotTicks = 0;
            },
            () -> GuiEditorPackets.op("rotate_display", "30", 30, "y", ""),
            () -> serverHas(regionMin(214).add(4, 2, 4), "minecraft:gold_block") ? false : ++dispRotTicks > 20,
            () -> {
                BlockPos r = regionMin(214);
                boolean gone = !serverHas(r.add(4, 2, 4), "minecraft:gold_block") && !serverHas(r.add(6, 2, 4), "minecraft:gold_block");
                String found = onServer(sv -> {
                    var w = sv.getOverworld();
                    var list = w.getEntitiesByClass(net.minecraft.entity.decoration.DisplayEntity.BlockDisplayEntity.class,
                        new net.minecraft.util.math.Box(r).expand(12), e -> true);
                    // the centre (5.5, 2.5, 4.5) relative; the block at +4,+2,+4's corner turned 30 degrees about Y
                    double cx = r.getX() + 5.5, cy = r.getY() + 2.5, cz = r.getZ() + 4.5;
                    double rad = Math.toRadians(30);
                    double dx = -1.5, dz = -0.5;   // that block's low corner from the centre
                    double ex = dx * Math.cos(rad) - dz * Math.sin(rad), ez = dx * Math.sin(rad) + dz * Math.cos(rad);
                    int near = 0;
                    StringBuilder sb = new StringBuilder();
                    for (var d : list) {
                        var nbt = new net.minecraft.nbt.NbtCompound();
                        d.writeNbt(nbt);
                        var t = nbt.getCompound("transformation");
                        var tr = t.getList("translation", net.minecraft.nbt.NbtElement.FLOAT_TYPE);
                        double wx = d.getX() + tr.getFloat(0), wz = d.getZ() + tr.getFloat(2);
                        if (Math.abs(wx - (cx + ex)) < 0.01 && Math.abs(wz - (cz + ez)) < 0.01) near++;
                        if (sb.length() < 120) sb.append(String.format(java.util.Locale.ROOT, " (%.2f,%.2f)", wx - cx, wz - cz));
                    }
                    for (var d : list) d.discard();   // the harness's undo puts the blocks back; the displays it can't see
                    return list.size() + " displays, " + near + " at the turned corner" + sb + String.format(java.util.Locale.ROOT, " want (%.2f,%.2f)", ex, ez);
                }, "?");
                boolean ok = gone && found.startsWith("3 displays, 1 at");
                return (ok ? "PASS the 3 gold blocks became 3 block displays, the first one's corner turned exactly 30 degrees about the centre; "
                    : "FAIL blocks gone " + gone + ", ") + found;
            }, 2));


        // 패널 묶음 — 모든 패널(설정 제외)이 왼쪽(스튜디오·선택·팔레트)이나 오른쪽(검사기·라이브러리·월드·작업·AI) 묶음
        //     중 정확히 하나에 들어 있어야 한다: 빠지면 어느 막대로도 못 열고, 겹치면 양쪽에서 열린다.
        CASES.add(new Case("ui.activities_cover_panels", 210,
            () -> {},
            () -> {},
            () -> {
                List<String> missing = new ArrayList<>(), twice = new ArrayList<>();
                for (var type : dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.values()) {
                    if (type == dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel.PanelType.SETTINGS) continue;
                    int n = 0;
                    for (var a : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity.values()) if (a.matches(type)) n++;
                    for (var a : dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity.values()) if (a.matches(type)) n++;
                    if (n == 0 && dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity.quickToolMenu(type) == null) missing.add(type.name());
                    if (n > 0 && dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity.quickToolMenu(type) != null) twice.add(type.name());
                    if (n > 1) twice.add(type.name());
                }
                int left = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity.values().length + 1;   // and the quick tools
                int right = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity.values().length;
                return (missing.isEmpty() && twice.isEmpty() ? "PASS every panel is in exactly one group (" + left + " on the left with the quick tools, "
                    + right + " on the right)" : "FAIL in no group " + missing + ", in two " + twice);
            }, 0));


        // 빠른 도구의 브러시 — 빠른 도구에서 구 브러시를 고르면 왼쪽 도크에는 그 브러시의 옵션(반경 등)만 나온다:
        //     브러시 종류 고르기(종류 라벨, 퀵 칩, 37종 목록)와 대칭·설정은 스튜디오의 브러시 패널 몫이다.
        CASES.add(new Case("ui.quick_brush_options_only", 210,
            () -> {
                quickBrushSeen = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                quickBrushTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                // the pattern brush (a sphere is the shape tool's now)
                var btn = toolButton("quick.brush.form");
                if (btn == null) quickBrushSeen = "no sphere button in the quick tools";
                else btn.onPress();
            },
            () -> screenshot("editor-test-quick-brush.png"),
            () -> {
                // the options sit under the tool grid: scroll the dock to its end, let it settle, then the picture
                if (++quickBrushTicks == 5 && MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getLeftDockContainer() != null) {
                    for (var c : scr.getLeftDockContainer().children())
                        if (c instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) sc.scrollTo(1.0);
                }
                return quickBrushTicks > 30;
            },
            () -> {
                EditorState st = EditorState.get();
                String text = MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? allText(scr.getLeftDockContainer()) : "no editor";
                boolean armed = "left_brush".equals(st.activeTool) && "pattern".equals(st.brushType);
                String radius = Text.translatable("gui.panel.brush.radius").getString();
                String badge = Text.translatable("gui.panel.badge.brush_named", Text.translatable("gui.panel.brush.mode.pattern")).getString();
                String[] notWanted = { Text.translatable("gui.panel.brush.type").getString(),
                    Text.translatable("gui.panel.brush.mode.erosion").getString(),
                    Text.translatable("gui.panel.shape.paint_on").getString() };
                java.util.List<String> extra = new java.util.ArrayList<>();
                for (String n : notWanted) if (text.contains(n)) extra.add(n);
                boolean ok = quickBrushSeen.isEmpty() && armed && text.contains(radius) && text.contains(badge) && extra.isEmpty();
                st.deactivateActiveTool();
                String tail = text.contains(badge) ? text.substring(text.indexOf(badge)) : text;
                if (tail.length() > 200) tail = tail.substring(0, 200);
                return (ok ? "PASS the pattern brush armed, the dock shows its options only: " : "FAIL " + quickBrushSeen
                    + " armed " + armed + ", also shows " + extra + ": ") + tail;
            }, 0));


        // 빠른 도구의 도형·선택 도구 — 큐브, 상자 선택, 회전 기즈모를 차례로 누르면 도크에는 그 도구의 옵션만 나온다:
        //     큐브는 반경·재질(도형 종류 고르기 없이), 상자는 크기 조절(불리언·선택 모드·올가미 없이), 회전은 정확한 각도.
        CASES.add(new Case("ui.quick_tool_options_only", 210,
            () -> {
                qtStep = 0;
                qtTicks = 0;
                qtMissing = "";
                java.util.Arrays.fill(qtTexts, "");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool(QT_STEPS[0]);
            },
            () -> screenshot("editor-test-quick-tools.png"),
            () -> {
                // each press rebuilds the dock: read it some ticks later, then the next press; at the end scroll the
                // dock to its end for the picture
                qtTicks++;
                if (qtStep < QT_STEPS.length) {
                    if (qtTicks < 8) return false;
                    qtTexts[qtStep++] = leftDockText();
                    qtTicks = 0;
                    if (qtStep < QT_STEPS.length) pressQuickTool(QT_STEPS[qtStep]);
                    return false;
                }
                if (qtTicks == 1 && MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getLeftDockContainer() != null) {
                    for (var c : scr.getLeftDockContainer().children())
                        if (c instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) sc.scrollTo(1.0);
                }
                return qtTicks > 25;
            },
            () -> {
                EditorState st = EditorState.get();
                st.builderTool = "";
                st.deactivateActiveTool();
                String[][] want = {
                    { Text.translatable("gui.panel.shape.radius").getString(), Text.translatable("gui.material.label").getString(),
                        Text.translatable("gui.panel.shape.sphere").getString() },
                    // box select: how it is used (its grow / shrink are the selection's own, with no tool on)
                    { Text.translatable("gui.sel_tool.hint.box").getString() },
                    { Text.translatable("gui.panel.brush.radius").getString() } };
                String[][] notWanted = {
                    // no shape to pick in the options: each shape is its own button in the row
                    { Text.translatable("gui.panel.sel.boolean_header").getString(), Text.translatable("gui.panel.brush.type").getString(),
                        Text.translatable("gui.panel.shape.dome").getString() },
                    { Text.translatable("gui.panel.sel.boolean_header").getString(), Text.translatable("gui.panel.sel.mode").getString(),
                        Text.translatable("gui.panel.sel.filter").getString(),
                        Text.translatable("gui.panel.sel.adjust_header").getString() },
                    { Text.translatable("gui.panel.sel.adjust_header").getString(), Text.translatable("gui.panel.shape.hollow_toggle").getString() } };
                StringBuilder bad = new StringBuilder();
                for (int i = 0; i < QT_STEPS.length; i++) {
                    String t = qtTexts[i] == null ? "" : qtTexts[i];
                    for (String w : want[i]) if (!t.contains(w)) bad.append(' ').append(QT_STEPS[i]).append(" lacks '").append(w).append('\'');
                    for (String n : notWanted[i]) if (t.contains(n)) bad.append(' ').append(QT_STEPS[i]).append(" also shows '").append(n).append('\'');
                }
                boolean ok = qtMissing.isEmpty() && bad.length() == 0;
                String rot = qtTexts[2] == null ? "" : qtTexts[2];
                int at = rot.indexOf(Text.translatable("gui.panel.tool_options_header").getString());
                String tail = at >= 0 ? rot.substring(at, Math.min(rot.length(), at + 160)) : "";
                return (ok ? "PASS the sphere shape, box select and the smooth brush each showed only their options; smooth: "
                    : "FAIL" + qtMissing + bad + "; smooth: ") + tail;
            }, 0));


        // 브러시 고르기 모달 — 37종 브러시 모달이 열리고(스크린샷), "침"을 치면 침식만 남고(스크린샷), 그 칸을 누르면
        //     모달이 닫히며 침식이 켜진 브러시가 되고, 도구 줄의 침식 버튼이 보이는 자리에 오고, 최근 목록에 들어간다.
        CASES.add(new Case("ui.brush_picker", 210,
            () -> {
                bpStep = 0;
                bpTicks = 0;
                bpSeen = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.rememberBrushSelection("pattern");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("select");   // anything but a brush first, then the sphere brush
                var sph = toolButton("quick.brush.form");
                if (sph == null) bpSeen += " no sphere button";
                else sph.onPress();
            },
            () -> { },
            () -> {
                bpTicks++;
                switch (bpStep) {
                    case 0 -> {   // the picker (the dock has a button per brush; the picker is for the panels and search)
                        if (bpTicks < 8) return false;
                        dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView.openBrushPicker(null);
                    }
                    case 1 -> {
                        if (bpTicks < 10) return false;
                        bpSeen += pickerOpen() ? " opened" : " did not open";
                        screenshot("editor-test-brush-picker.png");
                    }
                    case 2 -> {   // type: the grid narrows
                        if (bpTicks < 3) return false;
                        var box = firstOf(io.wispforest.owo.ui.component.TextBoxComponent.class);
                        if (box != null) box.setText(Text.translatable("gui.panel.brush.mode.erosion").getString().substring(0, 1));
                    }
                    case 3 -> {
                        if (bpTicks < 8) return false;
                        boolean ero = findById(io.wispforest.owo.ui.core.Component.class, "picker.erosion") != null;
                        boolean sph = findById(io.wispforest.owo.ui.core.Component.class, "picker.sphere") != null;
                        bpSeen += " search: erosion " + (ero ? "shown" : "gone") + ", sphere " + (sph ? "shown" : "gone");
                        screenshot("editor-test-brush-picker-search.png");
                    }
                    case 4 -> {   // pick it
                        if (bpTicks < 2) return false;
                        var cell = findById(io.wispforest.owo.ui.core.Component.class, "picker.erosion");
                        if (cell != null) cell.onMouseDown(5, 5, 0);
                    }
                    case 5 -> {
                        if (bpTicks < 10) return false;
                        return true;
                    }
                    default -> { return true; }
                }
                bpStep++;
                bpTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                boolean closed = !pickerOpen();
                boolean armed = "left_brush".equals(st.activeTool) && "erosion".equals(st.brushType);
                boolean button = inToolRow("quick.brush.sculpt");
                boolean recent = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPickerModal.recent("brush").contains("erosion");
                st.deactivateActiveTool();
                st.brushType = "sphere";
                boolean ok = bpSeen.startsWith(" opened search: erosion shown, sphere gone") && closed && armed && button && recent;
                return (ok ? "PASS the picker opened, the search left erosion, picking it closed the picker and armed erosion;"
                    : "FAIL") + bpSeen + "; closed " + closed + ", armed " + armed + ", erosion in the row " + button + ", recent " + recent;
            }, 0));


        // 지형지물 도구 — 빠른 도구의 지형지물 버튼은 BuildPali 참나무 심기로 켜지고, 고르기 모달에는 서버의 지형지물이 모두
        //     들어온다(스크린샷). "oak"를 찾아 minecraft:oak를 고르면 한 번 찍기 도구가 되고, 잔디 위에 찍으면 참나무 원목이
        //     생긴다. 칠하기로 바꾸면 그 지형지물의 지형지물 브러시가 켜진다(스크린샷).
        CASES.add(new Case("ui.feature_tool", 215,
            () -> {
                ftStep = 0;
                ftTicks = 0;
                ftSeen = "";
                GuiEditorPackets.selectPos(1, regionMin(215).add(6, 0, 6));
                GuiEditorPackets.selectPos(2, regionMin(215).add(6, 0, 6));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("feature");
            },
            () -> { },
            () -> {
                ftTicks++;
                EditorState st = EditorState.get();
                switch (ftStep) {
                    case 0 -> {   // armed as BuildPali's oak: open the picker
                        if (ftTicks < 8) return false;
                        ftSeen += "tool " + st.activeTool + ";";
                        var open = findById(io.wispforest.owo.ui.core.Component.class, "feature.picker_open") instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
                        if (open == null) {
                            ftSeen += " no picker button";
                            return true;
                        }
                        open.onPress();
                    }
                    case 1 -> {   // the server's list arrives and fills the picker
                        if (findById(io.wispforest.owo.ui.core.Component.class, "picker.minecraft:oak") == null && ftTicks < 100) return false;
                        ftSeen += " " + dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.get("feature").size() + " server features;";
                        screenshot("editor-test-feature-picker.png");
                    }
                    case 2 -> {
                        if (ftTicks < 3) return false;
                        var box = firstOf(io.wispforest.owo.ui.component.TextBoxComponent.class);
                        if (box != null) box.setText("oak");
                    }
                    case 3 -> {
                        if (ftTicks < 6) return false;
                        var cell = findById(io.wispforest.owo.ui.core.Component.class, "picker.minecraft:oak");
                        if (cell == null) {
                            ftSeen += " no oak cell";
                            return true;
                        }
                        cell.onMouseDown(5, 5, 0);
                    }
                    case 4 -> {   // place one on the grass, as a click on its top face does
                        if (ftTicks < 4) return false;
                        ftSeen += " picked: tool " + st.activeTool + " " + st.featureId + ";";
                        GuiEditorPackets.bpCommand(dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.FeatureToolView
                            .placeCommand(st.featureId, regionMin(215).add(6, 1, 6)));
                    }
                    case 5 -> {
                        if (serverCount(215, "minecraft:oak_log") == 0 && ftTicks < 60) return false;
                        ftSeen += " logs " + serverCount(215, "minecraft:oak_log") + ";";
                        var paintBtn = findButtonById("feature.mode.paint");
                        if (paintBtn != null) paintBtn.onPress();
                        else ftSeen += " no paint chip";
                    }
                    case 6 -> {
                        if (ftTicks < 8) return false;
                        ftSeen += " paint: " + st.activeTool + " " + st.brushType + " " + st.featureId;
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getLeftDockContainer() != null)
                            for (var c : scr.getLeftDockContainer().children())
                                if (c instanceof io.wispforest.owo.ui.container.ScrollContainer<?> sc) sc.scrollTo(1.0);
                    }
                    case 7 -> {
                        if (ftTicks < 20) return false;
                        screenshot("editor-test-feature-tool.png");
                        return true;
                    }
                    default -> { return true; }
                }
                ftStep++;
                ftTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                boolean ok = ftSeen.startsWith("tool tree_plant;") && ftSeen.contains("picked: tool feature_place minecraft:oak;")
                    && !ftSeen.contains("logs 0;") && ftSeen.contains("paint: left_brush feature minecraft:oak")
                    && !ftSeen.contains(" 0 server features");
                return (ok ? "PASS feature button planted BuildPali oak, the picker listed the server's features, minecraft:oak was "
                    + "placed on the grass, paint armed its feature brush: " : "FAIL ") + ftSeen;
            }, 2));


        // 구조물 도구 — 빠른 도구의 구조물 버튼이 한 번 찍기 도구를 켜고, 고르기 모달에 서버의 구조물이 들어온다(스크린샷).
        //     이글루를 골라 잔디 위에 찍으면 눈 블록이 생긴다.
        CASES.add(new Case("ui.structure_tool", 216,
            () -> {
                stStep = 0;
                stTicks = 0;
                stSeen = "";
                GuiEditorPackets.selectPos(1, regionMin(216).add(3, 0, 3));
                GuiEditorPackets.selectPos(2, regionMin(216).add(9, 0, 9));
                GuiEditorPackets.op("set", "grass_block");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("structure");
            },
            () -> { },
            () -> {
                stTicks++;
                EditorState st = EditorState.get();
                switch (stStep) {
                    case 0 -> {
                        if (stTicks < 8) return false;
                        stSeen += "tool " + st.activeTool + ";";
                        var open = findById(io.wispforest.owo.ui.core.Component.class, "structure.picker_open") instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
                        if (open == null) {
                            stSeen += " no picker button";
                            return true;
                        }
                        open.onPress();
                    }
                    case 1 -> {
                        if (findById(io.wispforest.owo.ui.core.Component.class, "picker.minecraft:igloo") == null && stTicks < 100) return false;
                        stSeen += " " + dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore.get("structure").size() + " server structures;";
                        screenshot("editor-test-structure-picker.png");
                    }
                    case 2 -> {
                        if (stTicks < 3) return false;
                        var cell = findById(io.wispforest.owo.ui.core.Component.class, "picker.minecraft:igloo");
                        if (cell == null) {
                            stSeen += " no igloo cell";
                            return true;
                        }
                        cell.onMouseDown(5, 5, 0);
                    }
                    case 3 -> {
                        if (stTicks < 4) return false;
                        stSeen += " picked: tool " + st.activeTool + " " + st.structureId + ";";
                        stMark = CHAT.size();
                        GuiEditorPackets.bpCommand(dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.StructureToolView
                            .placeCommand(st.structureId, regionMin(216).add(6, 1, 6)));
                    }
                    case 4 -> {
                        // a structure takes its height from the terrain under the click (vanilla's own placement), and
                        // the case's region floats: read the server's report of what it placed
                        if (!chatSince(stMark, "minecraft:igloo") && stTicks < 80) return false;
                        String line = "";
                        for (int k = stMark; k < CHAT.size(); k++) if (CHAT.get(k).contains("minecraft:igloo")) line = CHAT.get(k);
                        java.util.regex.Matcher m = java.util.regex.Pattern.compile(": (\\d+)").matcher(line.replaceAll("§.", ""));
                        int blocks = m.find() ? Integer.parseInt(m.group(1)) : 0;
                        stSeen += " placed " + blocks + ";";
                        return true;
                    }
                    default -> { return true; }
                }
                stStep++;
                stTicks = 0;
                return false;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                boolean ok = stSeen.startsWith("tool structure_place;") && stSeen.contains("picked: tool structure_place minecraft:igloo;")
                    && stSeen.contains(" placed ") && !stSeen.contains(" placed 0;") && !stSeen.contains(" 0 server structures");
                return (ok ? "PASS structure button armed placing, the picker listed the server's structures, an igloo was placed: "
                    : "FAIL ") + stSeen;
            }, 2));

        // 글자 도구 — 빠른 도구의 글자 버튼이 클릭 도구를 켜고 도크에 글자 옵션을 보이며, 블록에 놓으면 그 재질로 글자가 생긴다.
        CASES.add(new Case("ui.text_tool", 217,
            () -> stSeen = "",
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("text");
            },
            () -> {
                EditorState st = EditorState.get();
                stSeen = "tool " + st.activeTool + "; dock has hint "
                    + leftDockText().contains(Text.translatable("gui.text.place_hint").getString()) + ";";
                st.textToolText = "BP";
                st.textToolFloor = false;
                st.shapePreviewMaterial = "gold_block";
                dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.TextToolPanelView.place(regionMin(217).add(2, 1, 6));
            },
            () -> {
                int gold = serverCount(217, "minecraft:gold_block");
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                st.shapePreviewMaterial = "stone";
                boolean ok = stSeen.equals("tool text_place; dock has hint true;") && gold > 0;
                return (ok ? "PASS text button armed the text tool, its options showed, the text was built: " : "FAIL ") + stSeen + " gold " + gold;
            }, 1));


        // 명령 팔레트 — 도구가 없으면 도구 도크는 안내 한 줄만 보인다. 팔레트에 "교체"를 치면 그 작업이 나오고 Enter 로
        //     작은 창이 열려 교체 버튼들이 보인다. 명령어는 틀린 단어에 오류가, "/bp ed" 에 자동완성이 나오고 Tab 이 그것을
        //     넣으면 다음 인자 안내가 바뀐다(스크린샷: 명령어 모드).
        CASES.add(new Case("ui.palette_hub", 210,
            () -> {
                wkSeen = "";
                wkHint = "";
                wkTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.activateLeftPanel(null);
                    scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                }
            },
            () -> screenshot("editor-test-palette-hub.png"),
            () -> {
                wkTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return wkTicks > 60;
                var mc = scr.getModalCoordinator();
                String repl = Text.translatable("gui.panel.edit.replace").getString();
                switch (wkTicks) {
                    case 4 -> {
                        String dock = leftDockText();
                        wkSeen += "hint " + dock.contains(Text.translatable("gui.tools.no_tool_hint").getString()) + "; ";
                        scr.modals().openCommandPalette();
                    }
                    case 6 -> paletteType(repl);
                    case 9 -> screenshot("editor-test-palette-search.png");
                    case 10 -> {
                        wkSeen += "row " + (findById(io.wispforest.owo.ui.core.Component.class, "palette.row.section:" + repl) != null) + "; ";
                        mc.commandPaletteKey(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER);
                    }
                    case 16 -> {
                        var sec = mc.dialogs().getSectionOverlay();
                        boolean swap = false;
                        if (sec != null) for (var c : descendants(sec))
                            if (c instanceof io.wispforest.owo.ui.component.ButtonComponent btn
                                && "panel.edit.swap".equals(c.id())) swap = true;
                        wkSeen += "window " + mc.dialogs().isSectionModalOpen() + " swap " + swap + "; ";
                        mc.dialogs().closeSectionModal();
                        scr.modals().openCommandPalette();
                    }
                    case 18 -> paletteType("/bp edit zzzq");
                    case 22 -> {
                        wkSeen += "error " + !paletteLabel("palette.error").isEmpty() + "; ";
                        paletteType("/bp ed");
                    }
                    case 34 -> {
                        int done = 0;
                        var overlay = mc.getCommandPaletteOverlay();
                        if (overlay != null) for (var c : descendants(overlay)) if ("palette.completion".equals(c.id())) done++;
                        wkSeen += "completions " + (done > 0) + "; ";
                        wkHint = paletteLabel("palette.hint");
                        mc.commandPaletteKey(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB);
                    }
                    case 40 -> {
                        String typed = findById(io.wispforest.owo.ui.core.Component.class, "palette.input") instanceof io.wispforest.owo.ui.component.TextBoxComponent box ? box.getText() : "";
                        String hint = paletteLabel("palette.hint");
                        wkSeen += "tab " + (typed.startsWith("/bp ed") && typed.endsWith(" ") && typed.length() > 7) + " hint moved " + (!hint.isEmpty() && !hint.equals(wkHint)) + ";";
                        wkHint = typed + " | " + hint;
                    }
                    default -> { }
                }
                return wkTicks >= 40;
            },
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.getModalCoordinator().closeCommandPaletteModal();
                boolean ok = wkSeen.equals("hint true; row true; window true swap true; error true; completions true; tab true hint moved true;");
                return (ok ? "PASS no tool shows the hint; the palette found replace and opened it in its window; a wrong word showed an error; "
                    + "Tab took a completion and the argument hint followed: " : "FAIL " + wkSeen + " ") + wkHint;
            }, 0));


        // 도구 줄 — 도크 맨 위에 8개 동작, 그 아래 묶음 6개와 도구 22개가 한 줄(옆으로 넘김)로 있고, 도구가 없으면 안내가
        //     나온다. 선 묶음을 누르면 선 도구가 줄 안으로 들어오고, 구 브러시를 켜면 켜진 채 줄 안에 보인다(스크린샷).
        //     켜진 것을 다시 누르면 꺼진다.
        CASES.add(new Case("ui.tool_groups", 210,
            () -> {
                tgSeen = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                tgTicks = 0;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                EditorState.get().builderTool = "";
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) {
                    scr.activateLeftPanel(null);
                    scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                }
            },
            () -> screenshot("editor-test-tool-groups.png"),
            () -> {
                tgTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return tgTicks > 40;
                var root = scr.getLeftDockContainer();
                switch (tgTicks) {
                    case 4 -> {
                        int groups = 0, tools = 0, actions = 0;
                        for (var c : descendants(root)) {
                            if (c.id() == null) continue;
                            if (c.id().startsWith("tools.group.")) groups++;
                            if (c.id().startsWith("quick.")) tools++;
                            if (c.id().startsWith("action.")) actions++;
                        }
                        tgSeen += "groups " + groups + " tools " + tools + " actions " + actions + " hint "
                            + leftDockText().contains(Text.translatable("gui.tools.no_tool_hint").getString()) + "; ";
                        if (findById(io.wispforest.owo.ui.core.Component.class, "header.undo") != null && findById(io.wispforest.owo.ui.core.Component.class, "header.redo") != null) tgSeen += "headerHistory true ";
                    }
                    case 12 -> {
                        tgSeen += "line in view " + inToolRow("quick.tool.line") + "; ";
                        var sph = toolButton("quick.brush.form");
                        if (sph != null) sph.onPress();
                    }
                    case 16 -> {
                        var st = EditorState.get();
                        tgSeen += "sphere " + ("left_brush".equals(st.activeTool) && "pattern".equals(st.brushType))
                            + " in view " + inToolRow("quick.brush.form") + "; ";
                    }
                    default -> { }
                }
                return tgTicks >= 24;   // the picture with the brush on
            },
            () -> {
                // the one on, pressed again: off
                var sph = toolButton("quick.brush.form");
                if (sph != null) sph.onPress();
                tgSeen += "off " + (EditorState.get().activeTool == null || EditorState.get().activeTool.isBlank()) + ";";
                String want = "groups 0 tools 16 actions 0 hint true; headerHistory true line in view true; sphere true in view true; off true;";
                // groups/tools/actions verified above
                // legacy line removed
                boolean ok = tgSeen.equals(want);
                EditorState.get().deactivateActiveTool();
                return (ok ? "PASS the dock has the 8 actions, every group and every tool in one row; the line group brought the line "
                    + "tool into the row, the armed sphere stayed in view, pressed again it turned off" : "FAIL want " + want + " saw") + " " + tgSeen;
            }, 0));


        // 재질 막대 — 재질 50% 돌 · 50% 흙으로 패턴 모달을 열면 막대가 두 칸이다. 경계를 막대 너비의 10% 만큼 끌면 60/40,
        //     정수 비율로 바꾸면 3:2(스크린샷), 적용하면 그 재질이 모든 도구(브러시 · 도형 · 채우기)에 들어가고, 브러시를
        //     켜면 도구 옵션에 같은 재질 막대가 보인다.
        CASES.add(new Case("ui.pattern_bar", 210,
            () -> {
                pbStep = 0;
                pbTicks = 0;
                pbSeen = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel.integerMode = false;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set("50%stone,50%dirt");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openPatternModal();
            },
            () -> { },
            () -> {
                pbTicks++;
                switch (pbStep) {
                    case 0 -> {   // drag the line between the two by a tenth of the bar
                        if (pbTicks < 8) return false;
                        var bar = findById(io.wispforest.owo.ui.core.Component.class, "pattern.bar") instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar b ? b : null;
                        if (bar == null) {
                            pbSeen += " no bar";
                            return true;
                        }
                        int[] line = bar.linePoint(0);
                        bar.onMouseDown(line[0], line[1], 0);
                        bar.onMouseDrag(line[0] + (bar.width() - 2) * 0.1, line[1], (bar.width() - 2) * 0.1, 0, 0);
                        bar.onMouseUp(line[0], line[1], 0);
                        var box = findById(io.wispforest.owo.ui.core.Component.class, "pattern.share");
                        pbSeen += "after drag " + (box instanceof io.wispforest.owo.ui.component.TextBoxComponent t ? t.getText() : "?") + ";";
                    }
                    case 1 -> {
                        if (pbTicks < 4) return false;
                        var ints = findById(io.wispforest.owo.ui.core.Component.class, "pattern.mode_int") instanceof io.wispforest.owo.ui.component.ButtonComponent b ? b : null;
                        if (ints != null) ints.onPress();
                    }
                    case 2 -> {
                        if (pbTicks < 8) return false;
                        screenshot("editor-test-pattern-bar.png");
                        var apply = findButtonById("pattern.apply");
                        if (apply != null) apply.onPress();
                        else pbSeen += " no apply;";
                    }
                    case 3 -> {   // the brush shows the same material bar
                        if (pbTicks < 4) return false;
                        EditorState st = EditorState.get();
                        pbSeen += " material " + dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get()
                            + " brush " + st.brushBlock + " shape " + st.shapePreviewMaterial + ";";
                        if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                        pressQuickTool("select");
                        var sph = toolButton("quick.brush.form");
                        if (sph != null) sph.onPress();
                    }
                    case 4 -> {
                        if (pbTicks < 8) return false;
                        pbSeen += " brush bar " + (findById(io.wispforest.owo.ui.core.Component.class, "material.bar") != null);
                        return true;
                    }
                    default -> { return true; }
                }
                pbStep++;
                pbTicks = 0;
                return false;
            },
            () -> {
                EditorState st = EditorState.get();
                st.deactivateActiveTool();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel.integerMode = false;
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set("stone");
                boolean ok = pbSeen.startsWith("after drag 60.0;") && pbSeen.contains(" material 3%stone,2%dirt brush 3%stone,2%dirt shape 3%stone,2%dirt;")
                    && pbSeen.endsWith(" brush bar true");
                return (ok ? "PASS a tenth of the bar dragged made 60/40, whole numbers 3:2, applied to every tool; the brush shows the bar: "
                    : "FAIL ") + pbSeen;
            }, 0));


        // 재질 막대는 글자 칸이기도 하다 — 브러시의 재질 막대를 누르면 글자 칸이 되고, 없는 블록을 치고 Enter 하면 그대로
        //     남아 알려 주며 재질은 안 바뀐다. "70%gold_block,30%stone" 을 치고 Enter 하면 그 재질이 모든 도구에 들어가고
        //     막대로 돌아온다.
        CASES.add(new Case("ui.material_typed", 210,
            () -> {
                mtStep = 0;
                mtTicks = 0;
                mtSeen = ""; dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView.rememberBrushSelection("pattern");
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set("stone");
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.activateLeftPanel(null);
                pressQuickTool("select");
                var sph = toolButton("quick.brush.form");
                if (sph != null) sph.onPress();
            },
            () -> { },
            () -> {
                mtTicks++;
                var mat = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.class;
                switch (mtStep) {
                    case 0 -> {   // the bar, clicked
                        if (mtTicks < 8) return false;
                        var bar = findById(io.wispforest.owo.ui.core.Component.class, "material.bar");
                        if (bar == null) {
                            mtSeen += " no bar";
                            return true;
                        }
                        bar.onMouseDown(5, 5, 0);
                    }
                    case 1 -> {   // a block that isn't one
                        if (mtTicks < 4) return false;
                        var in = findById(io.wispforest.owo.ui.core.Component.class, "material.input");
                        if (!(in instanceof io.wispforest.owo.ui.component.TextBoxComponent t)) {
                            mtSeen += " no input";
                            return true;
                        }
                        mtSeen += "input;";
                        t.setText("70%gold_blok");
                        in.onKeyPress(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                    }
                    case 2 -> {
                        if (mtTicks < 4) return false;
                        var in = findById(io.wispforest.owo.ui.core.Component.class, "material.input");
                        mtSeen += " typo kept " + (in != null) + " material " + dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get() + ";";
                        if (in instanceof io.wispforest.owo.ui.component.TextBoxComponent t) {
                            t.setText("70%gold_block,30%stone");
                            in.onKeyPress(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, 0, 0);
                        }
                    }
                    case 3 -> {
                        if (mtTicks < 6) return false;
                        EditorState st = EditorState.get();
                        mtSeen += " typed: material " + dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get()
                            + " brush " + st.brushBlock + " bar back " + (findById(io.wispforest.owo.ui.core.Component.class, "material.bar") != null);
                        return true;
                    }
                    default -> { return true; }
                }
                mtStep++;
                mtTicks = 0;
                return false;
            },
            () -> {
                EditorState.get().deactivateActiveTool();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set("stone");
                boolean ok = mtSeen.equals("input; typo kept true material stone; typed: material 70%gold_block,30%stone brush 70%gold_block,30%stone bar back true");
                return (ok ? "PASS the bar became a text box; a typo stayed there and changed nothing; the typed pattern went to every tool: "
                    : "FAIL ") + mtSeen;
            }, 0));

        // 도크 폭 조절 — 왼쪽 도크의 경계를 40픽셀 끌면 왼쪽 도크가 넓어지고 뷰포트가 그만큼 줄며, 오른쪽 액티비티 바는
        //     화면 오른쪽 끝에 그대로 있다(전에는 뷰포트 폭이 그대로라 오른쪽 도크와 바가 같이 밀려났다).
        CASES.add(new Case("ui.splitter_keeps_right_bar", 210,
            () -> {
                spTicks = 0;
                spSeen = "";
            },
            () -> {
                // room for both docks: the harness window at GUI scale 2 is too narrow, and the layout hides them
                spScaleWas = EditorState.get().editorGuiScale;
                EditorState.get().editorGuiScale = 1;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().ensureLeftDockVisible();
                    scr.getActivitySidebarManager().ensureRightDockVisible();
                    scr.updateBodyLayoutWidths();
                }
            },
            () -> { },
            () -> {
                spTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr) || scr.getActivitySidebarManager() == null) {
                    spSeen = "no editor";
                    return true;
                }
                var side = scr.getActivitySidebarManager();
                var bar = side.getRightActivityBar();
                int w = MC.getWindow().getScaledWidth();
                if (spTicks == 8) {
                    spLeftWas = side.getLeftDockWidth();
                    spBarRightWas = bar.x() + bar.width();
                    int sx = side.getLeftReservedWidth();
                    scr.mouseClicked(sx, 120, 0);
                    scr.mouseDragged(sx + 40, 120, 0, 40, 0);
                    scr.mouseReleased(sx + 40, 120, 0);
                }
                if (spTicks == 16) {
                    int barRight = bar.x() + bar.width();
                    spSeen = "screen " + w + ", left dock " + spLeftWas + " -> " + side.getLeftDockWidth()
                        + ", right bar's right edge " + spBarRightWas + " -> " + barRight;
                    side.setLeftDockWidth(spLeftWas);   // as it was
                    scr.updateBodyLayoutWidths();
                    EditorState.get().editorGuiScale = spScaleWas;
                    MC.onResolutionChanged();
                    return true;
                }
                return false;
            },
            () -> {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("screen (\\d+), left dock (\\d+) -> (\\d+), right bar's right edge (\\d+) -> (\\d+)").matcher(spSeen);
                boolean ok = m.find() && Integer.parseInt(m.group(3)) - Integer.parseInt(m.group(2)) >= 30
                    && Math.abs(Integer.parseInt(m.group(5)) - Integer.parseInt(m.group(1))) <= 1;
                return (ok ? "PASS the left dock widened and the right activity bar stayed at the screen's right edge: " : "FAIL ") + spSeen;
            }, 0));

        // viewport selection bar + compact height (< 230) modal fallback + workflow continuity across resize
        CASES.add(new Case("ui.responsive_and_viewport_bar", 208,
            () -> {
                rvTicks = 0;
                rvPhase = 0;
                rvSeen = "";
            },
            () -> {
                EditorState st = EditorState.get();
                rvScaleWas = st.editorGuiScale;
                st.deactivateActiveTool();
                dev.buildpali.gui.integration.SelectionCommandHelper.sendClearSelectionCommand();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr && scr.getActivitySidebarManager() != null) {
                    scr.getActivitySidebarManager().ensureLeftDockVisible();
                    scr.activateLeftPanel(null);
                    scr.selectLeftToolMenu(BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE);
                    scr.updateBodyLayoutWidths();
                }
            },
            () -> { },
            () -> {
                rvTicks++;
                if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) {
                    rvSeen = "no editor";
                    return true;
                }
                EditorState st = EditorState.get();
                switch (rvPhase) {
                    case 0 -> {
                        if (rvTicks < 10) return false;
                        boolean hiddenInit = findById(io.wispforest.owo.ui.core.Component.class,
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ViewportSelectionBar.BAR_ID) == null;
                        rvSeen += "initHidden " + hiddenInit;
                        FormatCases.selBox(regionMin(208).add(1, 1, 1), regionMin(208).add(3, 1, 3));
                        rvPhase = 1;
                        rvTicks = 0;
                        return false;
                    }
                    case 1 -> {
                        var bar = findById(io.wispforest.owo.ui.core.Component.class,
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ViewportSelectionBar.BAR_ID);
                        if (bar == null && rvTicks < 40) return false;
                        boolean allBtns = bar != null;
                        for (String bId : new String[]{"vp.sel.cut", "vp.sel.copy", "vp.sel.paste", "vp.sel.fill", "vp.sel.air", "vp.sel.clear"}) {
                            allBtns &= findById(io.wispforest.owo.ui.core.Component.class, bId) != null;
                        }
                        rvSeen += "; selBar " + (bar != null) + " btns " + allBtns;
                        var clr = findById(io.wispforest.owo.ui.core.Component.class, "vp.sel.clear");
                        if (clr instanceof io.wispforest.owo.ui.component.ButtonComponent b) b.onPress();
                        rvPhase = 2;
                        rvTicks = 0;
                        return false;
                    }
                    case 2 -> {
                        var bar = findById(io.wispforest.owo.ui.core.Component.class,
                            dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ViewportSelectionBar.BAR_ID);
                        if (bar != null && rvTicks < 40) return false;
                        rvSeen += "; clearedHide " + (bar == null);
                        var shapeBtn = toolButton("quick.tool.shape");
                        if (shapeBtn != null) shapeBtn.onPress();
                        rvPhase = 3;
                        rvTicks = 0;
                        return false;
                    }
                    case 3 -> {
                        if (rvTicks < 8) return false;
                        boolean inlineNormal = findById(io.wispforest.owo.ui.core.Component.class, "panel.shape.type.torus") != null;
                        rvSeen += "; inlineNormal " + inlineNormal;
                        scr.resize(MC, scr.width, 210);   // < COMPACT_HEIGHT_THRESHOLD (230)
                        rvPhase = 4;
                        rvTicks = 0;
                        return false;
                    }
                    case 4 -> {
                        if (rvTicks < 8) return false;
                        var openBtn = findById(io.wispforest.owo.ui.core.Component.class, "tools.open_options");
                        boolean inlineHidden = descendants(scr.getLeftDockContainer()).stream()
                            .noneMatch(c -> "panel.shape.type.torus".equals(c.id()));
                        boolean keptTool = "shape".equals(st.activeTool);
                        rvSeen += "; compactBtn " + (openBtn != null) + " inlineHidden " + inlineHidden + " keptTool " + keptTool;
                        if (openBtn instanceof io.wispforest.owo.ui.component.ButtonComponent ob) ob.onPress();
                        rvPhase = 5;
                        rvTicks = 0;
                        return false;
                    }
                    case 5 -> {
                        if (rvTicks < 8) return false;
                        boolean modalOpt = findById(io.wispforest.owo.ui.core.Component.class, "panel.shape.type.torus") != null;
                        rvSeen += "; modalOpt " + modalOpt;
                        scr.getModalCoordinator().closeTransientModals();
                        st.editorGuiScale = rvScaleWas;
                        MC.onResolutionChanged();
                        st.showToast("e2e-toast-verify", false);
                        rvSeen += "; toastActive " + (dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager.getInstance().getActiveToastCount() > 0);
                        rvPhase = 6;
                        rvTicks = 0;
                        return false;
                    }
                    case 6 -> {
                        if (rvTicks == 1) {
                            st.editorGuiScale = 1;
                            MC.onResolutionChanged();
                            FormatCases.selBox(regionMin(208).add(1, 1, 1), regionMin(208).add(3, 1, 3));
                            if (scr.getActivitySidebarManager() != null) {
                                scr.getActivitySidebarManager().ensureLeftDockVisible();
                                scr.getActivitySidebarManager().ensureRightDockVisible();
                                scr.updateBodyLayoutWidths();
                            }
                            return false;
                        }
                        if (rvTicks < 8) return false;
                        screenshot("editor-test-uikit-hd.png");
                        st.editorGuiScale = rvScaleWas;
                        MC.onResolutionChanged();
                        rvPhase = 7;
                        rvTicks = 0;
                        return false;
                    }
                    default -> {
                        if (rvTicks < 8) return false;
                        boolean restoredInline = findById(io.wispforest.owo.ui.core.Component.class, "panel.shape.type.torus") != null;
                        boolean stillShape = "shape".equals(st.activeTool);
                        rvSeen += "; restoredInline " + restoredInline + " stillShape " + stillShape;
                        return true;
                    }
                }
            },
            () -> {
                EditorState st = EditorState.get();
                st.editorGuiScale = rvScaleWas;
                MC.onResolutionChanged();
                st.deactivateActiveTool();
                dev.buildpali.gui.integration.SelectionCommandHelper.sendClearSelectionCommand();
                boolean ok = rvSeen.contains("initHidden true")
                    && rvSeen.contains("selBar true btns true")
                    && rvSeen.contains("clearedHide true")
                    && rvSeen.contains("inlineNormal true")
                    && rvSeen.contains("compactBtn true inlineHidden true keptTool true")
                    && rvSeen.contains("modalOpt true")
                    && rvSeen.contains("toastActive true")
                    && rvSeen.contains("restoredInline true stillShape true");
                return (ok ? "PASS " : "FAIL ") + rvSeen;
            }, 0));

        CASES.add(new Case("ui.modals_follow_resize", 207,
            () -> {
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().openExportModal();
            },
            () -> {
                modalOverlayBefore = exportOverlay();
                // the editor's own scale (the game's is not the one the editor lays out at)
                modalScaleWas = EditorState.get().editorGuiScale;
                double now = MC.getWindow().getScaleFactor();
                EditorState.get().editorGuiScale = now > 1 ? 1 : 2;
                MC.onResolutionChanged();
            },
            () -> {
                var overlay = exportOverlay();
                int sw = MC.getWindow().getScaledWidth(), sh = MC.getWindow().getScaledHeight();
                String out;
                if (overlay == null || overlay.parent() == null) {
                    out = "FAIL the export modal closed on resize";
                } else {
                    var card = overlay.children().isEmpty() ? null : overlay.children().get(0);
                    int cw = card == null ? -1 : card.width(), ch = card == null ? -1 : card.height();
                    boolean ok = overlay == modalOverlayBefore && overlay.width() == sw && overlay.height() == sh
                        && cw > 0 && cw <= sw && ch <= sh;
                    out = (ok ? "PASS " : "FAIL ") + "after the GUI scale changed the window to " + sw + "x" + sh
                        + ", the open export modal's backdrop is " + overlay.width() + "x" + overlay.height()
                        + " and its card " + cw + "x" + ch + " (same modal " + (overlay == modalOverlayBefore) + ")";
                }
                EditorState.get().editorGuiScale = modalScaleWas;
                MC.onResolutionChanged();
                if (MC.currentScreen instanceof BuildPaliOwoMainScreen scr) scr.modals().closeExportModal();
                return out;
            }, 0));
    }
}
