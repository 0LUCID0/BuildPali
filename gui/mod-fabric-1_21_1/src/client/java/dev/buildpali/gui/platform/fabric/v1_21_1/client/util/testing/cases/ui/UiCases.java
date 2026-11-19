package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessFiles;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessLight;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessUi;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld;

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
import com.google.gson.JsonParser;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliPickerModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliSettingsModal;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliStatusBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.ViewportSelectionBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.LeftActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.RightActivity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AccordionSection;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.AiAgentSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.BuildingSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.CameraSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.KeybindingsSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.ModuleInfoSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.PerformanceSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.SettingsCategoryPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.UiThemeSettingsPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.TimeDial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ToastNotificationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.BrushPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.FeatureToolView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.LeftToolGlobalActionsView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.StructureToolView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.TextToolPanelView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.WorldPanelView;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.ScrollContainer;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.ParentComponent;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.Box;

/**
 * Editor harness cases: Editor UI: panels, modals, settings, keys, window resize, palette, hotbar history, annotations.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}; order matters (an
 * undo reaches two steps past its own edits, and some cases consume what the one before left).</p>
 */
public final class UiCases {

    private UiCases() {}

    public static String styleBefore = "", styleExported = "", styleImportError = "";
    public static int styleMagentaBefore = -1, styleMagentaSet = -1, styleMagentaReset = -1, styleMagentaImported = -1;
    public static int styleStep = 0, styleBright = -1;
    public static boolean styleLightButton = false, stylePresetLight = false;
    public static String styleSaved = "";
    public static int rebuildStarted = -1, rebuildMidClient = -1, rebuildMidServer = -1;
    public static boolean rebuildTopHidden = false;

    public static String aiKeyResult = "FAIL not run";

    /** Every component under {@code root}. */
    /** The icons16 names the GUI asks for (GuiIconResources' constants and the tool buttons): a new icon is a new entry here. */
    public static Set<String> iconsInCode() {
        Set<String> names = new TreeSet<>();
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
        for (var type : DockablePanel.PanelType.values()) {
            String p = PanelIcons.of(type).getPath();
            names.add(p.substring(p.lastIndexOf('/') + 1).replace(".png", ""));
        }
        names.addAll(PanelIcons.sections().values());
        // and every tool's, read from the tool row and the command palette themselves (a name typed into a new tool
        // that has no 16px file showed as the missing texture)
        names.addAll(LeftToolGlobalActionsView.iconNames());
        names.addAll(PaletteCatalog.toolIconNames());
        return names;
    }

    public static String sideSeen = "";
    public static String dockTabSeen = "";
    public static int sideScaleWas;

    /** "left shown/hidden, right shown/hidden; buttons match/wrong (« »)". */
    public static String sideState(BuildPaliActivitySidebar side) {
        boolean left = !side.isLeftDockCollapsed(), right = !side.isRightDockCollapsed();
        var lb = sideButton(false);
        var rb = sideButton(true);
        String lg = lb == null ? "?" : lb.getMessage().getString(), rg = rb == null ? "?" : rb.getMessage().getString();
        boolean match = lg.equals(left ? "«" : "»") && rg.equals(right ? "»" : "«");
        return "left " + (left ? "shown" : "hidden") + ", right " + (right ? "shown" : "hidden") + "; buttons "
            + (match ? "match" : "wrong") + " (" + lg + " " + rg + ")";
    }

    /** The header's left or right side button (a « or » near that edge of the top bar). */
    public static ButtonComponent sideButton(boolean right) {
        var root = uiRoot();
        if (root == null) return null;
        ButtonComponent best = null;
        for (var c : descendants(root)) {
            if (!(c instanceof ButtonComponent b)) continue;
            String m = b.getMessage().getString();
            if (!m.equals("«") && !m.equals("»") || c.y() > 30) continue;
            if (best == null || (right ? c.x() > ((Component) (Object) best).x()
                                       : c.x() < ((Component) (Object) best).x())) best = b;
        }
        return best;
    }

    /** ui.every_panel_and_modal_opens: what went wrong, one line each. */
    public static final List<String> openProblems = new ArrayList<>();

    /** ui.palette_fits_small_screen: the GUI scale to put back. */
    public static int paletteScaleWas;

    public static List<Component> descendants(Component root) {
        List<Component> out = new ArrayList<>();
        ArrayDeque<Component> todo = new ArrayDeque<>();
        todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            out.add(c);
            if (c instanceof ParentComponent pc) todo.addAll(pc.children());
        }
        return out;
    }

    public static ButtonComponent buttonUnder(Component root, String part) {
        for (var c : descendants(root)) {
            if (c instanceof ButtonComponent b && b.getMessage().getString().contains(part)) return b;
        }
        return null;
    }

    public static byte[] readOrNull(Path f) {
        try {
            return Files.exists(f) ? Files.readAllBytes(f) : null;
        } catch (IOException e) {
            return null;
        }
    }

    public static void putBack(Path f, byte[] was) {
        try {
            if (was == null) Files.deleteIfExists(f);
            else Files.write(f, was);
        } catch (IOException e) {
            LOGGER.warn("[EditorTest] could not restore {}: {}", f, e.toString());
        }
    }

    /**
     * settings.ai_provider_key: the real AI settings panel, built off screen, driven through its
     * provider list and key box; the files it writes are put back afterwards.
     */
    public static String aiProviderKeyCheck() {
        var aiFile = Paths.get("config", "buildpali", "ai", "config.json");
        var editorFile = Paths.get("config", "buildpali-editor-settings.json");
        byte[] aiWas = readOrNull(aiFile), editorWas = readOrNull(editorFile);
        var st = EditorState.get();
        int providerWas = st.selectedAiModel;
        boolean localWas = st.useLocalLlm;
        String urlWas = st.aiBaseUrl, modelWas = st.aiModel, keyWas = st.aiApiKey, localUrlWas = st.localLlmUrl;
        StringBuilder bad = new StringBuilder();
        try {
            var panel = new AiAgentSettingsPanel().buildPanel(null);
            // the provider list: open it, pick Claude
            var list = buttonUnder(panel, "\u25be");
            if (list == null) return "FAIL no provider list";
            list.onPress();
            var claude = buttonUnder(panel, Text.translatable("gui.settings.ai.model.opt2").getString());
            if (claude == null) return "FAIL no Claude entry in the provider list";
            claude.onPress();
            // the key box: the empty text box the cloud rows show
            TextBoxComponent keyBox = null;
            for (var c : descendants(panel)) {
                if (c instanceof TextBoxComponent tb && tb.getText().isEmpty()) { keyBox = tb; break; }
            }
            if (keyBox == null) return "FAIL no key box after picking Claude";
            String key = "sk-ant-api03-" + "x".repeat(91) + "TAIL";   // 108 characters
            keyBox.setText(key);
            String typed = keyBox.getText();
            if (!typed.equals(key)) bad.append(" key box kept ").append(typed.length()).append(" of ").append(key.length()).append(" characters;");
            var ai = JsonParser.parseString(Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai.get("openAiApiKey").getAsString())) bad.append(" AI config key differs;");
            if (!ai.get("baseUrl").getAsString().equals("https://api.anthropic.com/v1/chat/completions")) bad.append(" baseUrl ").append(ai.get("baseUrl")).append(';');
            if (!ai.has("model") || !ai.get("model").getAsString().startsWith("claude-")) bad.append(" model ").append(ai.get("model")).append(';');
            if (ai.get("useLocalLlm").getAsBoolean()) bad.append(" still local;");
            // an emptied box keeps the saved key
            keyBox.setText("");
            var ai2 = JsonParser.parseString(Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai2.get("openAiApiKey").getAsString())) bad.append(" emptying the box wiped the key;");
            // the editor's own settings file never holds it
            EditorConfigPersistenceManager.saveSettings();
            if (Files.readString(editorFile).contains("TAIL")) bad.append(" the editor settings file holds the key;");
            // a bare local host gets its chat path
            String ollama = EditorConfigPersistenceManager.localEndpoint("http://localhost:11434");
            String lmStudio = EditorConfigPersistenceManager.localEndpoint("http://localhost:1234/");
            String given = EditorConfigPersistenceManager.localEndpoint("http://box:8080/api/chat");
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

    public static String settingsApplyResult = "";
    public static byte[] coreConfigWas;
    public static int historyMaxWas;

    /**
     * settings.pages_apply, first step: every settings page builds; the building page's history
     * limit is changed through the same sync the page uses (the file is put back in the verify).
     */
    public static String settingsPagesCheck() {
        StringBuilder bad = new StringBuilder();
        Object[] pages = {
            new KeybindingsSettingsPanel(),
            new UiThemeSettingsPanel(),
            new CameraSettingsPanel(),
            new BuildingSettingsPanel(),
            new AiAgentSettingsPanel(),
            new PerformanceSettingsPanel(),
            new ModuleInfoSettingsPanel(i -> { })};
        int built = 0;
        for (Object page : pages) {
            try {
                var root = ((SettingsCategoryPanel) page).buildPanel(null);
                if (descendants(root).size() > 1) built++;
                else bad.append(' ').append(page.getClass().getSimpleName()).append(" is empty;");
            } catch (Throwable t) {
                bad.append(' ').append(page.getClass().getSimpleName()).append(" threw ").append(t).append(';');
            }
        }
        var core = Paths.get("config", "buildpali-core.json");
        coreConfigWas = readOrNull(core);
        var st = EditorState.get();
        historyMaxWas = st.historyMaxSize;
        st.historyMaxSize = 37;
        EditorConfigPersistenceManager.syncWithCoreBackend(st);
        try {
            if (!Files.readString(core).contains("\"historyMaxSize\": 37")) bad.append(" the core config file doesn't say 37;");
        } catch (IOException e) {
            bad.append(" no core config file;");
        }
        return bad.length() == 0 ? "PASS built " + built + " of " + pages.length + " pages" : "FAIL" + bad;
    }

    /** settings.pages_apply, last step: the server reads 37 after the reload; then all is put back. */
    public static String settingsApplyVerify() {
        Integer onServer = onServer(sv -> {
            try {
                Object cfg = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod").getMethod("getConfig").invoke(null);
                return (Integer) cfg.getClass().getMethod("getHistoryMaxSize").invoke(cfg);
            } catch (Throwable t) {
                return -1;
            }
        }, -1);
        EditorState.get().historyMaxSize = historyMaxWas;
        putBack(Paths.get("config", "buildpali-core.json"), coreConfigWas);
        runCommand("sys reload");   // the server back on the restored file
        boolean pagesOk = settingsApplyResult.startsWith("PASS");
        return pagesOk && onServer == 37
            ? settingsApplyResult + "; a changed history limit went to buildpali-core.json and, after the automatic"
                + " /bp sys reload, the server's config reads 37"
            : "FAIL pages: " + settingsApplyResult + "; server history limit " + onServer + " (want 37)";
    }

    public static String hotbarHistoryResult = "FAIL not run";

    /** creative.hotbar_history: BlockHistoryManager's hotbar snapshots, with the game loaded. */
    public static String hotbarHistoryCheck() {
        try {
            var m = new BlockHistoryManager();
            ItemStack E = ItemStack.EMPTY;
            StringBuilder bad = new StringBuilder();
            if (m.canUndo() || m.canRedo()) bad.append(" undo/redo before any snapshot;");
            m.saveHotbarSnapshot(new ItemStack[]{E, null}, "Initial");
            if (m.getHotbarSnapshotCount() != 1 || m.canUndo()) bad.append(" first snapshot;");
            m.saveHotbarSnapshot(new ItemStack[]{null, E}, "Modified 1");
            if (!m.canUndo() || m.canRedo()) bad.append(" second snapshot;");
            var back = m.undoHotbar();
            if (back == null || !"Initial".equals(back.description) || !m.canRedo()) bad.append(" undo;");
            var fwd = m.redoHotbar();
            if (fwd == null || !"Modified 1".equals(fwd.description)) bad.append(" redo;");
            m.undoHotbar();
            m.saveHotbarSnapshot(new ItemStack[]{E, E}, "Branch 2");
            if (m.getHotbarSnapshotCount() != 2 || m.canRedo() || !"Branch 2".equals(m.getCurrentSnapshot().description)) {
                bad.append(" a snapshot after undo didn't cut the redo branch;");
            }
            var snap = new BlockHistoryManager.HotbarSnapshot(
                new ItemStack[]{E, null}, "Test");
            ItemStack[] target = new ItemStack[2];
            snap.restore(target);
            if (target[0] != E || target[1] != E) bad.append(" restore left ").append(Arrays.toString(target)).append(';');
            snap.restore(null);
            m.recordUsage(Blocks.STONE, "placed");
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

    public static boolean annotCamWas;
    public static String resizeResult = "";
    public static int[] resizeWas = {0, 0};
    public static String resizeCollapsed;
    public static Object resizeModalBefore;

    /** The settings modal open on the editor screen, or null. */
    public static BuildPaliSettingsModal openSettings() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        return scr.getModalCoordinator().getSettingsModal();
    }

    public static int settingsPage(BuildPaliSettingsModal modal) {
        return modal == null ? -1 : modal.selectedCategory();
    }

    public static Object modalOverlayBefore;
    public static int modalScaleWas;
    public static int rvTicks, rvPhase, rvScaleWas;
    public static String rvSeen = "";

    /** The export modal's backdrop on the editor screen, or null. */
    public static FlowLayout exportOverlay() {
        if (!(MC.currentScreen instanceof BuildPaliOwoMainScreen scr)) return null;
        // through the getters, not reflection: a private-field lookup found nothing once the coordinator was split
        // (the overlay had moved to another coordinator) and the case reported the modal "closed"
        return scr.getModalCoordinator().tools().getExportOverlay();
    }
    /** views.saved_view_round_trip: 0 = going to A, 1 = saved and going to B, 2 = at B. */
    public static int viewPhase = 0;
    public static boolean viewSaved = false;
    /** views.saved_view_round_trip: whether the editor camera was on before it (it turns it off). */
    public static boolean viewCamWas;

    /** annotations.pin_and_draw: the frame with the note showing; the cloud setting it turned off. */
    public static int[] annotShot = null;
    public static CloudRenderMode cloudsBefore = CloudRenderMode.FANCY;

    /** The current frame's pixels (ABGR), optionally saved as {@code file}; null if it failed. */
    /**
     * The share (percent) of the right dock's background showing magenta, or (bright) near-white —
     * sampled from a screenshot, below the header and above the status bar. Magenta has red and
     * blue high and green low, so the pixel byte order doesn't matter.
     */
    public static int dockShare(boolean bright) {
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

    public static int[] grabPixels(String file) {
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
    public static void pressKey(int keyCode, int modifiers) {
        if (MC.currentScreen == null) {
            LOGGER.warn("[EditorTest] no screen open for key {}", keyCode);
            return;
        }
        MC.currentScreen.keyPressed(keyCode, 0, modifiers);
    }

    /** ui.statusbar_fits_small_screen: the GUI scale and tool before it, its ticks. */
    public static int barScaleWas, barTicks;
    public static String barToolWas;

    /** display.rotate_selection: its ticks, the displays it found. */
    public static int dispRotTicks;

    /** ui.quick_brush_options_only: what the left dock said, for the verdict. */
    public static String quickBrushSeen = "";
    public static int quickBrushTicks;

    /** Every label's and button's text under {@code root}, joined with " | ". */
    public static String allText(Component root) {
        StringBuilder sb = new StringBuilder();
        ArrayDeque<Component> todo = new ArrayDeque<>();
        if (root != null) todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            String t = c instanceof LabelComponent l ? l.text().getString()
                : c instanceof ButtonComponent b ? b.getMessage().getString() : "";
            if (!t.isBlank()) sb.append(t).append(" | ");
            if (c instanceof ParentComponent pc) todo.addAll(pc.children());
        }
        return sb.toString();
    }

    /** ui.quick_tool_options_only: the quick-tool buttons it presses in turn, what the dock said after each. */
    public static final String[] QT_STEPS = { "quick.tool.shape", "select", "quick.brush.sculpt" };
    public static final String[] qtTexts = new String[QT_STEPS.length];
    public static int qtStep, qtTicks;
    public static String qtMissing = "";

    /** Presses the quick tools' button with id quick.tool.{@code name}; notes it when there's none. */
    public static void pressQuickTool(String name) {
        var btn = toolButton(name.contains(".") ? name : "quick.tool." + name);
        if (btn == null) qtMissing += " no " + name + " button";
        else btn.onPress();
    }

    /** The tools dock's button {@code id} ("quick.tool.brush"). */
    public static ButtonComponent toolButton(String id) {
        // scrolled into view first: a press on a button the row does not show is not taken
        LeftToolGlobalActionsView.reveal(id);
        return findById(Component.class, id) instanceof ButtonComponent b ? b : null;
    }

    public static String leftDockText() {
        return MC.currentScreen instanceof BuildPaliOwoMainScreen scr ? allText(scr.getLeftDockContainer()) : "no editor";
    }

    /** ui.brush_picker: its step, ticks in the step, what it saw. */
    public static int bpStep, bpTicks;
    public static String bpSeen = "";

    /** The first component of {@code type} under the open screen's root. */
    public static <T> T firstOf(Class<T> type) {
        var root = uiRoot();
        ArrayDeque<Component> todo = new ArrayDeque<>();
        if (root != null) todo.add(root);
        while (!todo.isEmpty()) {
            var c = todo.poll();
            if (type.isInstance(c)) return type.cast(c);
            if (c instanceof ParentComponent pc) todo.addAll(pc.children());
        }
        return null;
    }

    public static boolean pickerOpen() {
        return MC.currentScreen instanceof BuildPaliOwoMainScreen && findById(Component.class, "picker.sphere") != null
            || findById(Component.class, "picker.erosion") != null;
    }

    /** ui.feature_tool: its step, ticks in the step, what it saw. */
    public static int ftStep, ftTicks;
    public static String ftSeen = "";

    /** How many {@code blockId} blocks the server has in region {@code idx}'s box (up to 14 high). */
    public static int serverCount(int idx, String blockId) {
        BlockPos min = regionMin(idx);
        return onServer(sv -> {
            var w = sv.getOverworld();
            int n = 0;
            for (BlockPos q : BlockPos.iterate(min, min.add(REGION - 1, 14, REGION - 1)))
                if (Registries.BLOCK.getId(w.getBlockState(q).getBlock()).toString().equals(blockId)) n++;
            return n;
        }, -1);
    }

    /** ui.structure_tool / ui.text_tool: step, ticks, what they saw. */
    public static int stStep, stTicks, stMark;
    public static String stSeen = "";

    /** ui.tool_groups: what it saw, step by step. */
    public static String tgSeen = "";
    public static int tgTicks;

    /** Whether the tools dock's button {@code id} lies inside the shown part of its sideways row. */
    public static boolean inToolRow(String id) {
        var b = findById(Component.class, id);
        if (b == null || b.width() <= 0 || b.height() <= 0) return false;
        for (var p = b.parent(); p != null; p = p.parent()) {
            if (p instanceof ScrollContainer<?> sc) {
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
    public static String wkSeen = "", wkHint = "";
    public static int wkTicks;

    /** Types {@code text} into the open command palette. */
    public static void paletteType(String text) {
        if (findById(Component.class, "palette.input") instanceof TextBoxComponent box) {
            box.setText(text);
            box.setCursorToEnd(false);
        }
    }

    /** The palette's hint or error line ("palette.hint", "palette.error"). */
    public static String paletteLabel(String id) {
        return findById(Component.class, id) instanceof LabelComponent l ? l.text().getString() : "";
    }

    /** ui.pattern_bar: step, ticks, what it saw. */
    public static int pbStep, pbTicks;
    public static String pbSeen = "";

    /** palette.pick_block: ticks since it opened the palette. */
    public static int palStep;

    /** ui.material_typed: step, ticks, what it saw. */
    public static int mtStep, mtTicks;
    public static String mtSeen = "";

    /** ui.splitter_keeps_right_bar: ticks, the left dock's width and the right bar's right edge before, what it saw. */
    public static int spTicks, spLeftWas, spBarRightWas, spScaleWas;
    public static String spSeen = "";

    public static void add(List<Case> CASES) {
        UiSettingsStyleCases.add(CASES);
        UiPanelCases.add(CASES);
        UiToolsPaletteCases.add(CASES);
    }
}

