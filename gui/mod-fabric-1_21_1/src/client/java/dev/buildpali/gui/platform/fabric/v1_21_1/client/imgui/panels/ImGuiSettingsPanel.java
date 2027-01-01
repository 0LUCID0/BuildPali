package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.KeymapPresetManager.Preset;
import dev.buildpali.core.logic.edit.operation.EditTickBudget;
import dev.buildpali.gui.common.camera.ViewportBindings;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.EditorWorkspaceLayout.ShortcutItem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiFit;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.ImGuiThemeBridge;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.SettingRows.Act;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ControlDensity;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorSettingsState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tutorial.EditorTutorialManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorGuiScale;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.LargeNumberFormatter;
import imgui.ImGui;
import imgui.ImVec2;
import imgui.type.ImBoolean;
import imgui.type.ImString;
import net.minecraft.client.MinecraftClient;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.tr;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/** The settings window: which settings there are, on which page and under which heading; {@link SettingRows} draws them. */
public final class ImGuiSettingsPanel {

    /** What a setting is before the user changes it. */
    private static final EditorSettingsState STANDARD = new EditorSettingsState();

    private static final String[][] PAGES = {
        {"build", "tools", "gui.settings.cat.build"},
        {"camera", "camera", "gui.settings.cat.camera"},
        {"keybinds", "keyboard", "gui.settings.cat.keys"},
        {"theme", "palette", "gui.settings.cat.theme"},
        {"layout", "layers", "gui.settings.cat.layout"},
        {"ai", "sparkles", "gui.settings.cat.ai"},
        {"perf", "fps", "gui.settings.cat.perf"},
        {"about", "info", "gui.settings.cat.about"}
    };

    /** Canonical ordered list of settings page IDs (single source of truth for screen routing and layout tests). */
    public static String[] pageIds() {
        String[] ids = new String[PAGES.length];
        for (int i = 0; i < PAGES.length; i++) ids[i] = PAGES[i][0];
        return ids;
    }

    /** Resolves a numeric settings page index to its canonical page ID, defaulting to {@code "build"}. */
    public static String pageIdForIndex(int idx) {
        return (idx >= 0 && idx < PAGES.length) ? PAGES[idx][0] : PAGES[0][0];
    }

    /** What the window that shows the settings lends them. */
    public record Host(boolean sectionOpenAsPopup, Consumer<Boolean> setSectionOpenAsPopup, EditorWorkspaceLayout layout,
                       Consumer<EditorWorkspaceLayout> setLayout, Runnable saveLayout, Runnable close) {}

    private final ImGuiOverlayPanels overlays;
    private final SettingRows rows = new SettingRows();
    private final ImString search = new ImString("", 64);
    private boolean changedOnly;
    private String importError = "";

    ImGuiSettingsPanel(ImGuiOverlayPanels overlays) {
        this.overlays = overlays;
    }

    /** Draws the window's content and returns the page that is open now. */
    public String draw(EditorState st, String openPage, Host host) {
        String page = openPage;
        String only = tr("gui.settings.changed_only");
        float onlyW = ImGui.getFrameHeight() + ImGui.getStyle().getItemInnerSpacingX() + ImGui.calcTextSize(only).x;
        ImGui.setNextItemWidth(Math.max(80f, ImGui.getContentRegionAvailX() - onlyW - 8f));
        ImGui.inputTextWithHint("##settings_search", tr("gui.settings.search"), search);
        ImGui.sameLine(0, 8f);
        ImBoolean changed = new ImBoolean(changedOnly);
        if (ImGuiWidgets.checkbox(only + "##settings_changed", changed)) changedOnly = changed.get();

        rows.begin(search.get(), changedOnly);
        float height = Math.max(48f, ImGui.getContentRegionAvailY());
        String clicked = drawPageList(page, Math.min(138f, ImGui.getContentRegionAvailX() * 0.28f), height);
        if (clicked != null) {
            page = clicked;
            search.set("");
            changedOnly = false;
            rows.begin("", false);
        }
        ImGui.sameLine();
        ImGui.beginChild("##settings_content_" + (rows.filtering() ? "search" : page), 0f, height, true);
        if (rows.filtering()) page = drawFound(st, page, host);
        else drawPage(st, page, host);
        ImGuiFit.endChild();
        if (!"keybinds".equals(page)) overlays.cancelKeybindCapture();
        return page;
    }

    private String drawPageList(String page, float width, float height) {
        String clicked = null;
        if (ImGui.beginChild("##settings_categories", width, height, true)) {
            for (String[] entry : PAGES) {
                ImVec2 pos = ImGui.getCursorScreenPos();
                String name = tr(entry[2]);
                float rowH = Math.max(20f, ImGui.getFrameHeight());
                if (ImGui.selectable("##scat_" + entry[0], entry[0].equals(page) && !rows.filtering(), 0, 0f, rowH)) clicked = entry[0];
                int color = EditorStyle.get(EditorStyle.Token.TEXT);
                ImGuiWidgets.drawIcon(ImGui.getWindowDrawList(), GuiIconResources.icon16(entry[1]), pos.x, pos.y, rowH, rowH, color);
                ImGui.getWindowDrawList().addText(pos.x + rowH + 4f, pos.y + (rowH - ImGui.getTextLineHeight()) * 0.5f,
                    ImGuiThemeBridge.abgr(color), ImGuiWidgets.firstLine(name, width - rowH - 16f));
                if (ImGui.isItemHovered()) ImGuiWidgets.tooltip(name, null);
            }
        }
        ImGuiFit.endChild();
        return clicked;
    }

    /** The rows of every page that match; the shortcuts have a search of their own, which this one can hand over to. */
    private String drawFound(EditorState st, String page, Host host) {
        for (String[] entry : PAGES) {
            if (!"keybinds".equals(entry[0])) drawPage(st, entry[0], host);
        }
        String sought = search.get().trim();
        if (rows.shown() == 0) ImGuiWidgets.note(tr(sought.isEmpty() ? "gui.settings.none_changed" : "gui.settings.none_found"));
        if (sought.isEmpty()) return page;
        ImGui.dummy(0f, 4f);
        if (!ImGuiWidgets.smallButton(tr("gui.settings.find_keys", sought) + "##settings_keys")) return page;
        overlays.searchKeybinds(sought);
        search.set("");
        changedOnly = false;
        return "keybinds";
    }

    private void drawPage(EditorState st, String page, Host host) {
        for (String[] entry : PAGES) if (entry[0].equals(page)) rows.page(tr(entry[2]));
        switch (page) {
            case "build" -> drawBuilding(st);
            case "camera" -> drawCamera(st);
            case "keybinds" -> overlays.drawKeybindSheet(true);
            case "theme" -> drawLook(st);
            case "layout" -> drawLayout(st, host);
            case "ai" -> drawAi(st);
            case "perf" -> drawPerformance(st);
            default -> drawAbout(st, host);
        }
    }

    private void drawBuilding(EditorState st) {
        rows.group(tr("gui.settings.group.preview"));
        rows.toggle("ghost", tr("gui.settings.build.ghost"), tr("gui.settings.build.ghost.tip"),
            st.ghostPreview, STANDARD.ghostPreview, v -> st.ghostPreview = v);
        rows.toggle("overwrite", tr("gui.settings.build.ghost_overwrite"), tr("gui.settings.help.ghost_overwrite"),
            st.ghostHighlightOverwrite, STANDARD.ghostHighlightOverwrite, v -> st.ghostHighlightOverwrite = v);
        rows.number("ghost_limit", tr("gui.settings.build.ghost_limit"), tr("gui.settings.help.ghost_limit"),
            Math.max(500, Math.min(50000, st.ghostSimplifyThreshold)), STANDARD.ghostSimplifyThreshold, 500, 50000, v -> st.ghostSimplifyThreshold = v);
        rows.group(tr("gui.settings.group.placing"));
        rows.number("snap", tr("gui.settings.build.grid_snap"), tr("gui.settings.help.grid_snap"),
            st.selectedGridSnap, STANDARD.selectedGridSnap, 0, 16, v -> st.selectedGridSnap = v);
    }

    private void drawCamera(EditorState st) {
        rows.group(tr("gui.settings.group.flight"));
        rows.decimal("flight", tr("gui.settings.cam.flight"), null, st.flightSpeed, STANDARD.flightSpeed, 0.2f, 5f, "%.2f", v -> st.flightSpeed = v);
        rows.decimal("sprint", tr("gui.settings.cam.sprint"), tr("gui.settings.help.sprint"),
            st.shiftSpeedMultiplier, STANDARD.shiftSpeedMultiplier, 1.5f, 8f, "%.1f", v -> st.shiftSpeedMultiplier = v);
        rows.group(tr("gui.settings.mouse.header"));
        Preset scheme = Preset.of(st.controlScheme);
        rows.choice("scheme", tr("gui.controls.header"), tr(scheme.descKey) + " " + tr("gui.controls.replaces"),
            java.util.Arrays.stream(Preset.values()).map(v -> v.id).toArray(String[]::new), scheme.id, STANDARD.controlScheme,
            v -> tr(Preset.of(v).titleKey), v -> KeymapPresetManager.applyControls(st, Preset.of(v)));
        rows.toggle("swap", tr("gui.controls.swap"), tr("gui.controls.swap.tip"),
            ViewportBindings.swapped(st.controlScheme, st.viewportBindings), false,
            v -> st.viewportBindings = ViewportBindings.swap(st.controlScheme, st.viewportBindings));
        for (ViewportBindings.Action action : ViewportBindings.Action.values()) drawMouseAction(st, action);
        rows.toggle("invert_x", tr("gui.settings.cam.invert_x"), null, st.mouseInvertX, STANDARD.mouseInvertX, v -> st.mouseInvertX = v);
        rows.toggle("invert_y", tr("gui.settings.cam.invert_y"), null, st.mouseInvertY, STANDARD.mouseInvertY, v -> st.mouseInvertY = v);
    }

    /** The button and keys of one viewport drag or wheel turn; only the ones no other action has are offered. */
    private void drawMouseAction(EditorState st, ViewportBindings.Action action) {
        int chord = ViewportBindings.get(st.controlScheme, st.viewportBindings, action);
        int usual = ViewportBindings.get(st.controlScheme, null, action);
        String[] free = java.util.stream.IntStream.range(0, 32)
            .filter(c -> ((c & 3) == 3) == ViewportBindings.isWheelAction(action))
            .filter(c -> c == chord || ViewportBindings.available(st.controlScheme, st.viewportBindings, action, c))
            .mapToObj(Integer::toString).toArray(String[]::new);
        rows.list("mouse_" + action.name(), tr(action.langKey), null, free, Integer.toString(chord), Integer.toString(usual),
            v -> ImGuiOverlayPanels.mouseChordLabel(Integer.parseInt(v)), v -> {
                int next = Integer.parseInt(v);
                // the usual one may have gone to another action meanwhile; then all go back to the usual
                st.viewportBindings = ViewportBindings.available(st.controlScheme, st.viewportBindings, action, next)
                    ? ViewportBindings.bind(st.controlScheme, st.viewportBindings, action, next) : null;
            });
    }

    private void drawLook(EditorState st) {
        rows.group(tr("gui.settings.group.size"));
        double applied = MinecraftClient.getInstance().getWindow().getScaleFactor();
        boolean auto = st.editorGuiScale <= 0.0;
        rows.toggle("scale_auto", tr("gui.settings.theme.ui_scale_auto"), tr("gui.settings.help.scale_auto"), auto, true, v -> {
            st.editorGuiScale = v ? 0.0 : EditorGuiScale.quantize(applied);
            EditorGuiScale.apply();
        });
        // under auto the slider shows the size auto chose; moving it is choosing one's own
        double scale = auto ? applied : st.editorGuiScale;
        rows.decimal("scale", tr("gui.settings.theme.ui_scale"), null, scale, scale, 1f, 4f, "%.2f", v -> {
            st.editorGuiScale = Math.round(v * 4.0) / 4.0;
            EditorGuiScale.apply();
        });

        rows.group(tr("gui.settings.group.colors"));
        rows.choice("theme", tr("gui.settings.theme.presets.label"), null, EditorStyle.PRESET_KEYS, EditorStyle.PRESET_KEYS[EditorStyle.preset()],
            EditorStyle.PRESET_KEYS[STANDARD.selectedThemePreset], v -> tr("gui.settings.theme.preset." + v), v -> {
                EditorStyle.setPreset(Arrays.asList(EditorStyle.PRESET_KEYS).indexOf(v));
                ImGuiThemeBridge.markDirty();
            });
        for (EditorStyle.Token t : new EditorStyle.Token[]{EditorStyle.Token.ACCENT, EditorStyle.Token.TEXT, EditorStyle.Token.WINDOW_BG,
            EditorStyle.Token.TOOLBAR_BG, EditorStyle.Token.BUTTON}) {
            rows.color(t.key, tr("gui.settings.color." + t.key), EditorStyle.get(t), EditorStyle.presetColor(t), v -> {
                EditorStyle.setOverride(t, v);
                ImGuiThemeBridge.markDirty();
            }, () -> {
                EditorStyle.clearOverride(t);
                ImGuiThemeBridge.markDirty();
            });
        }
        rows.number("opacity", tr("gui.settings.panel_opacity"), tr("gui.settings.help.panel_opacity"),
            st.panelGlassOpacity, STANDARD.panelGlassOpacity, 30, 100, v -> {
                st.panelGlassOpacity = v;
                EditorStyle.setOpacity(v);
            });
        var keyboard = MinecraftClient.getInstance().keyboard;
        rows.actions("style", tr("gui.settings.share_style"), importError.isEmpty() ? tr("gui.settings.help.share") : importError,
            new Act(tr("gui.settings.copy"), () -> { keyboard.setClipboard(EditorStyle.export()); importError = ""; }),
            new Act(tr("gui.settings.paste"), () -> {
                String error = EditorStyle.importStyle(keyboard.getClipboard());
                importError = error == null ? "" : error;
                ImGuiThemeBridge.markDirty();
                EditorConfigPersistenceManager.autoSaveSettings();
            }));

        rows.group(tr("gui.settings.group.motion"));
        rows.choice("animation", tr("gui.layout.animation_speed"), null, new String[]{"0.0", "0.5", "1.0", "2.0"},
            Float.toString(EditorSettingsState.validAnimationSpeed(st.uiAnimationSpeed)), Float.toString(STANDARD.uiAnimationSpeed),
            v -> v.equals("0.0") ? tr("options.off") : v.replace(".0", "") + "x", v -> st.uiAnimationSpeed = Float.parseFloat(v));
        drawNumbers(st);
    }

    private void drawNumbers(EditorState st) {
        String sep = LargeNumberFormatter.normalizeSep(st.numberFormatDecimalSep);
        int decimals = LargeNumberFormatter.clampDecimals(st.numberFormatDecimals);
        rows.group(tr("gui.settings.numfmt.header"));
        rows.list("num_style", tr("gui.settings.numfmt.style"), tr("gui.settings.numfmt.preview", LargeNumberFormatter.format(1_234L) + "  |  "
                + LargeNumberFormatter.format(1_234_567L) + "  |  " + LargeNumberFormatter.format(9_876_543_210L)),
            LargeNumberFormatter.ALL_STYLES, LargeNumberFormatter.normalizeStyle(st.numberFormatStyle), STANDARD.numberFormatStyle,
            v -> txt(tr(LargeNumberFormatter.styleLangKey(v)) + " (" + LargeNumberFormatter.format(1_234_567L, v, decimals, st.numberFormatTrimZeros, sep, 0) + ")"),
            v -> st.numberFormatStyle = v);
        rows.choice("num_sep", tr("gui.settings.numfmt.sep"), null, LargeNumberFormatter.ALL_SEPS, sep, STANDARD.numberFormatDecimalSep,
            v -> LargeNumberFormatter.format(1234.56, LargeNumberFormatter.STYLE_COMMA, 2, false, v, 0), v -> st.numberFormatDecimalSep = v);
        rows.number("num_dec", tr("gui.settings.numfmt.decimals"), null, decimals, STANDARD.numberFormatDecimals, 0, 4, v -> st.numberFormatDecimals = v);
        rows.toggle("num_trim", tr("gui.settings.numfmt.trim_zeros"), null, st.numberFormatTrimZeros, STANDARD.numberFormatTrimZeros, v -> st.numberFormatTrimZeros = v);
        rows.typedNumber("num_from", tr("gui.settings.numfmt.threshold"), tr("gui.settings.help.threshold"),
            Math.max(0, st.numberFormatThreshold), STANDARD.numberFormatThreshold, 0, 1_000_000_000, v -> st.numberFormatThreshold = v);
    }

    private void drawLayout(EditorState st, Host host) {
        rows.group(tr("gui.settings.group.panels"));
        String[] densities = Arrays.stream(ControlDensity.values()).map(Enum::name).toArray(String[]::new);
        rows.choice("density", tr("gui.density.title"), null, densities, st.controlDensity.name(), STANDARD.controlDensity.name(),
            v -> tr(ControlDensity.valueOf(v).langKey), v -> st.controlDensity = ControlDensity.valueOf(v));
        rows.toggle("show_all", tr("gui.settings.build.always_show_all"), tr("gui.settings.help.show_all"),
            st.alwaysShowAllOptions, STANDARD.alwaysShowAllOptions, v -> st.alwaysShowAllOptions = v);
        rows.toggle("popup", tr("gui.settings.build.section_popup"), tr("gui.settings.help.section_popup"),
            host.sectionOpenAsPopup(), STANDARD.sectionOpenAsPopup, v -> { host.setSectionOpenAsPopup().accept(v); st.sectionOpenAsPopup = v; });
        rows.toggle("reopen", tr("gui.settings.theme.reopen_windows"), null, st.reopenWindowsOnOpen, STANDARD.reopenWindowsOnOpen, v -> st.reopenWindowsOnOpen = v);
        rows.group(tr("gui.settings.group.bars"));
        rows.toggle("classic", tr("gui.header.classic"), tr("gui.settings.help.classic"), st.classicMenuBar, STANDARD.classicMenuBar, v -> st.classicMenuBar = v);
        rows.toggle("view_tabs", tr("gui.settings.view_tabs"), tr("gui.settings.help.view_tabs"), st.savedViewTabs, STANDARD.savedViewTabs, v -> st.savedViewTabs = v);
        rows.toggle("show_cmd", tr("gui.settings.build.show_cmd"), null, st.showCommandInStatusBar, STANDARD.showCommandInStatusBar, v -> st.showCommandInStatusBar = v);
        rows.toggle("fps", tr("gui.settings.show_fps"), null, st.showFps, STANDARD.showFps, v -> st.showFps = v);
        rows.toggle("updates", tr("gui.settings.updates"), tr("gui.settings.help.updates"), st.checkUpdates, STANDARD.checkUpdates, v -> st.checkUpdates = v);
        rows.group(tr("gui.settings.group.workspace"));
        rows.actions("arrange", tr("gui.layout.edit_workspace"), tr("gui.settings.help.arrange"),
            new Act(tr("gui.settings.open"), () -> overlays.editingWorkspace = true));
        var keyboard = MinecraftClient.getInstance().keyboard;
        rows.actions("layout", tr("gui.settings.share_layout"), tr("gui.settings.help.share"),
            new Act(tr("gui.settings.copy"), () -> keyboard.setClipboard(host.layout().toJson())),
            new Act(tr("gui.settings.paste"), () -> {
                host.setLayout().accept(EditorWorkspaceLayout.fromJson(keyboard.getClipboard()));
                host.saveLayout().run();
            }),
            new Act(tr("gui.layout.reset"), () -> { host.layout().resetDefaults(); host.saveLayout().run(); }));
        rows.group(tr("gui.layout.shortcuts_title"));
        for (ShortcutItem item : List.copyOf(host.layout().shortcuts())) {
            rows.actions("shortcut_" + item.id(), item.label(), item.target(), new Act(tr("gui.panel.io.delete"), () -> {
                host.layout().removeShortcutByTarget(item.target());
                host.saveLayout().run();
            }));
        }
    }

    private void drawAi(EditorState st) {
        rows.group(tr("gui.settings.group.model"));
        rows.text("ai_model", tr("gui.settings.ai.local_model"), tr("gui.settings.ai.model_name.tip"), st.localLlmModel, STANDARD.localLlmModel, v -> st.localLlmModel = v);
        rows.text("ai_url", tr("gui.settings.ai.local_url"), tr("gui.settings.ai.url.tip"), st.localLlmUrl, STANDARD.localLlmUrl, v -> st.localLlmUrl = v);
        rows.decimal("ai_temp", tr("gui.settings.ai.temp"), tr("gui.settings.help.temp"), st.aiTemperature, STANDARD.aiTemperature, 0f, 1.5f, "%.2f", v -> st.aiTemperature = v);
        rows.group(tr("gui.settings.group.running"));
        rows.toggle("ai_auto", tr("gui.settings.ai.auto_run"), tr("gui.settings.ai.auto_exec.tip"), st.aiAutoExecute, STANDARD.aiAutoExecute, v -> st.aiAutoExecute = v);
    }

    private void drawPerformance(EditorState st) {
        rows.group(tr("gui.settings.group.editing"));
        rows.number("budget", tr("gui.settings.perf.tick_budget"), tr("gui.settings.help.tick_budget"),
            st.tickTimeBudgetMs, STANDARD.tickTimeBudgetMs, EditTickBudget.MIN_MS, EditTickBudget.MAX_MS, v -> st.tickTimeBudgetMs = v);
        rows.number("history", tr("gui.settings.perf.history_max"), tr("gui.settings.help.history"),
            st.historyMaxSize, STANDARD.historyMaxSize, 5, 200, v -> st.historyMaxSize = v);
    }

    private void drawAbout(EditorState st, Host host) {
        if (!rows.filtering()) {
            ImGuiWidgets.paragraph(tr("gui.settings.about.imgui_desc"));
            ImGui.dummy(0f, 4f);
        }
        rows.group(tr("gui.settings.group.help"));
        rows.actions("wizard", tr("gui.onboarding.reopen"), null, new Act(tr("gui.settings.open"), () -> {
            st.onboardingCompleted = Boolean.FALSE;
            EditorConfigPersistenceManager.autoSaveSettings();
            host.close().run();
        }));
        rows.actions("tutorial", tr("gui.tutorial.open_btn"), null, new Act(tr("gui.settings.open"), () -> {
            EditorTutorialManager.openPartList();
            host.close().run();
        }));
    }
}
