package dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.cases.ui;

import com.google.gson.JsonParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.palette.PaletteCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.BrushToolLogic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.LeftToolCatalog;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.QuickToolRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.ToolIcons;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness;
import net.minecraft.block.Blocks;
import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.EditorInteractionTestHarness.*;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessWorld.*;

/**
 * Editor harness cases: Editor UI panels, modals, settings, keys, window resize, palette, hotbar history, annotations.
 * <p>Cases are defined here and run in {@link EditorInteractionTestHarness#RUN_ORDER}.</p>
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

    /** The icons16 names requested by code and tool/palette catalogs. */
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
        for (String[] entry : QuickToolRegistry.iconUses()) {
            names.add(entry[3]);
        }
        names.addAll(PaletteCatalog.toolIconNames());
        for (var item : LeftToolCatalog.ITEMS) names.add(item.iconName());
        for (String brush : BrushToolLogic.INTERACTIVE_BRUSHES) names.add(ToolIcons.brush(brush));
        for (EditorScreenId screen : EditorScreenId.values()) names.add(PanelIcons.forScreen(screen));
        return names;
    }

    public static String sideSeen = "";
    public static String dockTabSeen = "";
    public static double sideScaleWas;

    public static final List<String> openProblems = new ArrayList<>();
    public static double paletteScaleWas;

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
     * settings.ai_provider_key: verifies AI provider config persistence, key isolation from editor settings,
     * and local endpoint normalization.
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
            st.selectedAiModel = 2; // Claude
            st.useLocalLlm = false;
            st.aiBaseUrl = "https://api.anthropic.com/v1/chat/completions";
            st.aiModel = "claude-sonnet-4-20250514";
            String key = "sk-ant-api03-" + "x".repeat(91) + "TAIL";
            st.aiApiKey = key;
            EditorConfigPersistenceManager.syncWithAiBackend(st);

            var ai = JsonParser.parseString(Files.readString(aiFile)).getAsJsonObject();
            if (!key.equals(ai.get("openAiApiKey").getAsString())) bad.append(" AI config key differs;");
            if (!ai.get("baseUrl").getAsString().equals("https://api.anthropic.com/v1/chat/completions")) bad.append(" baseUrl ").append(ai.get("baseUrl")).append(';');
            if (!ai.has("model") || !ai.get("model").getAsString().startsWith("claude-")) bad.append(" model ").append(ai.get("model")).append(';');
            if (ai.get("useLocalLlm").getAsBoolean()) bad.append(" still local;");

            EditorConfigPersistenceManager.saveSettings();
            if (Files.readString(editorFile).contains("TAIL")) bad.append(" the editor settings file holds the key;");

            String ollama = EditorConfigPersistenceManager.localEndpoint("http://localhost:11434");
            String lmStudio = EditorConfigPersistenceManager.localEndpoint("http://localhost:1234/");
            String given = EditorConfigPersistenceManager.localEndpoint("http://box:8080/api/chat");
            if (!ollama.equals("http://localhost:11434/api/chat") || !lmStudio.equals("http://localhost:1234/v1/chat/completions")
                    || !given.equals("http://box:8080/api/chat")) {
                bad.append(" local endpoints ").append(ollama).append(", ").append(lmStudio).append(", ").append(given).append(';');
            }
            return bad.length() == 0
                ? "PASS Claude config wrote Anthropic endpoint, claude- model, and full 108-char key to AI config without leaking into editor settings"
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

    /** settings.pages_apply first step: syncs historyMaxSize=37 into buildpali-core.json. */
    public static String settingsPagesCheck() {
        var core = Paths.get("config", "buildpali-core.json");
        coreConfigWas = readOrNull(core);
        var st = EditorState.get();
        historyMaxWas = st.historyMaxSize;
        st.historyMaxSize = 37;
        EditorConfigPersistenceManager.syncWithCoreBackend(st);
        try {
            if (!Files.readString(core).contains("\"historyMaxSize\": 37")) return "FAIL the core config file doesn't say 37";
            return "PASS synced historyMaxSize=37";
        } catch (IOException e) {
            return "FAIL no core config file";
        }
    }

    /** settings.pages_apply last step: verifies server reload read 37, then restores. */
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
        dev.buildpali.gui.platform.fabric.v1_21_1.client.util.testing.HarnessPlayer.runCommand("system reload");
        boolean pagesOk = settingsApplyResult.startsWith("PASS");
        return pagesOk && onServer == 37
            ? settingsApplyResult + "; after /bp system reload, server config reads 37"
            : "FAIL pages: " + settingsApplyResult + "; server history limit " + onServer + " (want 37)";
    }

    public static String hotbarHistoryResult = "FAIL not run";

    /** creative.hotbar_history: BlockHistoryManager's hotbar snapshots. */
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
            var snap = new BlockHistoryManager.HotbarSnapshot(new ItemStack[]{E, null}, "Test");
            ItemStack[] target = new ItemStack[2];
            snap.restore(target);
            if (target[0] != E || target[1] != E) bad.append(" restore left ").append(Arrays.toString(target)).append(';');
            snap.restore(null);
            m.recordUsage(Blocks.STONE, "placed");
            m.clearHistory();
            m.clearHotbarHistory();
            if (!m.getAllHistory().isEmpty() || m.getHotbarSnapshotCount() != 0 || m.getCurrentSnapshot() != null) bad.append(" clear;");
            return bad.length() == 0
                ? "PASS hotbar snapshots save, undo, redo and cut the redo branch; restore fills nulls with EMPTY; clear empties both"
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

    public static Object modalOverlayBefore;
    public static double modalScaleWas;
    public static int rvTicks, rvPhase;
    public static double rvScaleWas;
    public static String rvSeen = "";

    public static int viewPhase = 0;
    public static boolean viewSaved = false;
    public static boolean viewCamWas;

    public static int[] annotShot = null;
    public static CloudRenderMode cloudsBefore = CloudRenderMode.FANCY;

    /** Percentage of the right dock area matching magenta or near-white in the framebuffer. */
    public static int dockShare(boolean bright) {
        if (!(MC.currentScreen instanceof EditorUiSurface scr) || !(MC.currentScreen instanceof net.minecraft.client.gui.screen.Screen s)) {
            return -1;
        }
        int[] px = grabPixels(null);
        int fw = MC.getFramebuffer().textureWidth, fh = MC.getFramebuffer().textureHeight;
        if (px == null || px.length != fw * fh) return -1;
        double k = fw / (double) s.width;
        int rw = Math.max(40, scr.rightDockWidth());
        int x0 = (int) ((s.width - rw + 3) * k), x1 = (int) ((s.width - 3) * k);
        int y0 = (int) (40 * k), y1 = (int) ((s.height - 24) * k);
        int n = 0, hit = 0;
        for (int y = y0; y < y1; y += 3) for (int x = x0; x < x1; x += 3) {
            if (x < 0 || x >= fw || y < 0 || y >= fh) continue;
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

    public static double barScaleWas;
    public static int barTicks;
    public static String barToolWas;
    public static int dispRotTicks;
    public static String quickBrushSeen = "";
    public static int quickBrushTicks;

    public static final String[] QT_STEPS = { "quick.tool.shape", "quick.tool.select", "quick.brush.sculpt" };
    public static final String[] qtTexts = new String[QT_STEPS.length];
    public static int qtStep, qtTicks;
    public static String qtMissing = "";

    public static void pressQuickTool(String name) {
        String id = name.contains(".") ? name : "quick.tool." + name;
        if (!(MC.currentScreen instanceof EditorUiSurface scr) || !scr.invokeAction(id)) {
            qtMissing += " no " + name + " button";
        }
    }

    public static int bpStep, bpTicks;
    public static String bpSeen = "";

    public static int ftStep, ftTicks;
    public static String ftSeen = "";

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

    public static int stStep, stTicks, stMark;
    public static String stSeen = "";
    public static String tgSeen = "";
    public static int tgTicks;

    public static String wkSeen = "", wkHint = "";
    public static int wkTicks;

    public static void paletteType(String text) {
        if (MC.currentScreen instanceof EditorUiSurface scr) {
            scr.setControlText("palette.input", text);
        }
    }

    public static String paletteLabel(String id) {
        return MC.currentScreen instanceof EditorUiSurface scr ? scr.controlText(id) : "";
    }

    public static int pbStep, pbTicks;
    public static String pbSeen = "";
    public static int palStep;
    public static int mtStep, mtTicks;
    public static String mtSeen = "";

    public static int spTicks, spLeftWas, spBarRightWas;
    public static double spScaleWas;
    public static String spSeen = "";

    public static void add(List<Case> CASES) {
        UiSettingsStyleCases.add(CASES);
        UiPanelCases.add(CASES);
        UiToolsPaletteCases.add(CASES);
    }
}
