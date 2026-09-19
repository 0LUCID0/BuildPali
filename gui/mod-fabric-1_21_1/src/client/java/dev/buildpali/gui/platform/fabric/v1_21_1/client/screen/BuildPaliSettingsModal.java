package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.BuildPaliKeybindingManager;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * ⚙ BuildPali 2열 IDE 표준 모달 설정창 (Settings Modal Coordinator)
 * SRP 원칙에 따라 카테고리 패널 개별 파일(KeybindingsSettingsPanel 등)로 렌더링을 위임한다.
 */
public final class BuildPaliSettingsModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;
    private FlowLayout modalOverlay;
    private FlowLayout detailPanel;
    private boolean ignoreFirstBackdropClick;
    private int selectedCategory = 0;
    private String searchFilter = "";
    private Map<String, BuildPaliKeybindingManager.KeySnapshot> originalKeySnapshot;
    private final java.util.List<ButtonComponent> catButtons = new java.util.ArrayList<>();

    /** The pages, in the order of the list on the left. */
    public static final int CAT_KEYS = 0, CAT_THEME = 1, CAT_CAMERA = 2, CAT_BUILD = 3, CAT_AI = 4, CAT_BRIDGE = 5,
            CAT_ABOUT = 6;

    private static final String[][] CATEGORY_KEYWORDS = {
            {"keymap", "hotkey", "blender", "worldedit", "vscode", "binding", "onboarding", "keys"},
            {"ui", "theme", "scale", "color", "hex", "dark", "light", "selection", "ghost"},
            {"camera", "speed", "freecam", "flight", "ctrl"},
            {"building", "snap", "brush", "gizmo", "overlap", "ghost", "wand", "history", "undo", "clipboard"},
            {"ai", "agent", "llm", "ollama", "qwen", "claude", "gemini", "gpt", "api", "key", "url", "prompt"},
            {"bridge", "websocket", "external", "editor"},
            {"module", "version", "buildpali", "license", "info", "about"}
    };

    private final SettingsCategoryPanel keybindingsPanel = new KeybindingsSettingsPanel();
    private final SettingsCategoryPanel uiThemePanel = new UiThemeSettingsPanel();
    private final SettingsCategoryPanel cameraPanel = new CameraSettingsPanel();
    private final SettingsCategoryPanel buildingPanel = new BuildingSettingsPanel();
    private final SettingsCategoryPanel aiAgentPanel = new AiAgentSettingsPanel();
    private final SettingsCategoryPanel performancePanel = new PerformanceSettingsPanel();
    private final SettingsCategoryPanel moduleInfoPanel = new ModuleInfoSettingsPanel(this::setCategory);

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen) {
        this(mainScreen, null, 0);
    }

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this(mainScreen, onClose, 0);
    }

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose, int initialCategory) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        this.selectedCategory = Math.max(0, Math.min(initialCategory, CAT_ABOUT));
    }

    /**
     * The modal's UI, for the current window size. Built again when the window is resized: the page,
     * the search, the scroll position, the open sections and the key baseline (what "unsaved key
     * changes" compare against) are this object's and carry over.
     */
    public FlowLayout buildModal() {
        if (originalKeySnapshot == null) originalKeySnapshot = BuildPaliKeybindingManager.get().takeSnapshot();

        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) { sw = win.getScaledWidth(); sh = win.getScaledHeight(); }
        modalOverlay = Containers.verticalFlow(Sizing.fixed(sw), Sizing.fixed(sh));
        modalOverlay.positioning(Positioning.absolute(0, 0));
        modalOverlay.surface(Surface.BLANK);
        modalOverlay.horizontalAlignment(HorizontalAlignment.CENTER);
        modalOverlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        modalOverlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            requestCloseModal();
            return true;
        });

        FlowLayout card = AdaptiveContainer.autoCard(0.80, 0.86, 380, 780, 240, 560);
        card.surface(Surface.flat(0xEE16161A));
        card.padding(Insets.of(12));
        card.gap(10);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 실시간 검색창 + 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.gap(8);

        var titleLabel = Components.label(Text.translatable("gui.settings.title"));
        titleLabel.color(Color.ofArgb(0xFF4A9EFF));
        header.child(titleLabel);

        header.child(Components.label(Text.literal(" ")).sizing(Sizing.fill(), Sizing.content()));

        var searchBox = Components.textBox(Sizing.fixed(130), searchFilter);
        searchBox.setMaxLength(30);
        searchBox.onChanged().subscribe(this::filterCategories);
        tooltip(searchBox, Text.translatable("gui.settings.search_tooltip"));
        header.child(w(searchBox));

        var closeBtn = Components.button(Text.literal("✖"), b -> requestCloseModal());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(closeBtn, Text.translatable("gui.settings.close_tooltip"));
        header.child(w(closeBtn));

        card.child(header);

        FlowLayout sepHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sepHeader.surface(Surface.flat(0xFF2A2A2D));
        card.child(sepHeader);

        // 2. 바디 2열 분할 레이아웃
        FlowLayout bodySplit = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        bodySplit.gap(8);

        FlowLayout catPanel = Containers.verticalFlow(Sizing.fixed(130), Sizing.content());
        catPanel.gap(1);
        catButtons.clear();

        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.keys").getString(), CAT_KEYS)));
        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.theme").getString(), CAT_THEME)));
        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.camera").getString(), CAT_CAMERA)));
        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.build").getString(), CAT_BUILD)));
        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.ai").getString(), CAT_AI)));
        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.perf").getString(), CAT_BRIDGE)));
        catPanel.child(w(catBtn(Text.translatable("gui.settings.cat.about").getString(), CAT_ABOUT)));

        var catScroll = Containers.verticalScroll(Sizing.fixed(130), Sizing.fill(100), catPanel);
        catScroll.scrollStep(24);
        bodySplit.child(catScroll);

        FlowLayout sepVer = Containers.verticalFlow(Sizing.fixed(1), Sizing.fill(100));
        sepVer.surface(Surface.flat(0xFF2A2A2D));
        bodySplit.child(sepVer);

        detailPanel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        rebuildDetailPanel();

        detailScroll = Containers.verticalScroll(Sizing.expand(), Sizing.fill(100), detailPanel);
        detailScroll.scrollStep(24);
        bodySplit.child(detailScroll);
        card.child(bodySplit);

        // 3. 푸터 (좌측: 기본값 복원, 우측: 저장 및 완료)
        FlowLayout footer = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        footer.verticalAlignment(VerticalAlignment.CENTER);

        var resetBtn = Components.button(Text.translatable("gui.settings.reset_btn"), b -> {
            FlowLayout confirmContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            confirmContent.gap(8);
            confirmContent.child(Components.label(Text.translatable("gui.settings.reset_confirm_msg")).color(Color.ofArgb(0xFFCCCCCC)));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
            btnRow.gap(6);

            var cancelBtn = Components.button(Text.translatable("gui.button.cancel"), subB -> subModalHelper.closeSubModal());
            size(cancelBtn, Sizing.fixed(60), Sizing.fixed(18));
            cancelBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
            btnRow.child(w(cancelBtn));

            var doResetBtn = Components.button(Text.translatable("gui.settings.btn_do_reset"), subB -> {
                EditorConfigPersistenceManager.resetSettings();
                originalKeySnapshot = BuildPaliKeybindingManager.get().takeSnapshot();
                MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                EditorState.get().showToast(Text.translatable("gui.settings.toast_reset").getString(), false);
                rebuildDetailPanel();
                subModalHelper.closeSubModal();
            });
            size(doResetBtn, Sizing.fixed(70), Sizing.fixed(18));
            doResetBtn.renderer(ButtonComponent.Renderer.flat(0xFFFF5555, 0xFFCC3333, 0xFF141416));
            btnRow.child(w(doResetBtn));

            confirmContent.child(btnRow);
            openSubModal(Text.translatable("gui.settings.confirm_reset_title").getString(), confirmContent);
        });
        size(resetBtn, Sizing.fixed(90), Sizing.fixed(20));
        resetBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(resetBtn, Text.translatable("gui.settings.tip_reset"));
        footer.child(w(resetBtn));

        footer.child(Components.label(Text.literal(" ")).sizing(Sizing.expand(), Sizing.content()));

        var closeBtnFooter = Components.button(Text.translatable("gui.settings.btn_close"), b -> requestCloseModal());
        size(closeBtnFooter, Sizing.fixed(55), Sizing.fixed(20));
        closeBtnFooter.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF1A1A1A));
        tooltip(closeBtnFooter, Text.translatable("gui.settings.tip_close"));
        footer.child(w(closeBtnFooter));

        var okBtn = Components.button(Text.translatable("gui.settings.btn_save"), b -> saveAndComplete());
        size(okBtn, Sizing.fixed(85), Sizing.fixed(20));
        okBtn.renderer(ButtonComponent.Renderer.flat(0xFF4A9EFF, 0xFF357ABD, 0xFF222224));
        tooltip(okBtn, Text.translatable("gui.settings.tip_save"));
        footer.child(w(okBtn));

        FlowLayout sepFooter = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sepFooter.surface(Surface.flat(0xFF2A2A2D));
        card.child(sepFooter);

        card.child(footer);
        modalOverlay.child(card);
        UIButtonStyler.apply(modalOverlay);
        if (!searchFilter.isEmpty()) filterCategories(searchFilter);   // laid out again mid-search

        return modalOverlay;
    }

    private final BuildPaliSubModal subModalHelper = new BuildPaliSubModal();

    /** The page's scroll container (its position is kept when the modal is laid out again). */
    private io.wispforest.owo.ui.container.ScrollContainer<?> detailScroll;

    /** How far the page is scrolled, or 0. */
    public double detailScrollOffset() {
        try {
            var f = io.wispforest.owo.ui.container.ScrollContainer.class.getDeclaredField("scrollOffset");
            f.setAccessible(true);
            return detailScroll == null ? 0 : f.getDouble(detailScroll);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** Scrolls the page to {@code offset} at once (owo clamps it to the page once laid out). */
    public void restoreDetailScroll(double offset) {
        if (detailScroll == null || offset <= 0) return;
        try {
            for (String name : new String[]{"scrollOffset", "currentScrollPosition"}) {
                var f = io.wispforest.owo.ui.container.ScrollContainer.class.getDeclaredField(name);
                f.setAccessible(true);
                f.setDouble(detailScroll, offset);
            }
        } catch (ReflectiveOperationException ignored) {
            // an owo without these fields: the page starts at the top
        }
    }

    public void openSubModal(String titleText, FlowLayout content) {
        if (modalOverlay != null) {
            subModalHelper.closeSubModal();
            modalOverlay.child(subModalHelper.createSubModal(titleText, content, null));
            UIButtonStyler.apply(modalOverlay);
        }
    }

    private ButtonComponent catBtn(String title, int catIndex) {
        var btn = Components.button(Text.literal(title), b -> setCategory(catIndex));
        size(btn, Sizing.fixed(125), Sizing.fixed(16));
        catButtons.add(btn);
        applyCatHighlight(btn, catIndex);
        return btn;
    }

    private void applyCatHighlight(ButtonComponent btn, int catIndex) {
        boolean active = selectedCategory == catIndex;
        btn.renderer(ButtonComponent.Renderer.flat(
                active ? 0xFF3A3A3C : 0xFF1E1E20,
                0xFF2A2A2D,
                0xFF141416
        ));
    }

    private void filterCategories(String query) {
        this.searchFilter = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        AccordionSection.setExpandAllSearching(!searchFilter.isEmpty());
        if (searchFilter.isEmpty()) {
            for (int i = 0; i < catButtons.size(); i++) {
                applyCatHighlight(catButtons.get(i), i);
            }
            return;
        }

        int firstMatch = -1;
        for (int i = 0; i < catButtons.size(); i++) {
            boolean matches = categoryMatches(i, searchFilter);
            ButtonComponent btn = catButtons.get(i);
            if (matches) {
                if (firstMatch == -1) firstMatch = i;
                btn.renderer(ButtonComponent.Renderer.flat(
                        selectedCategory == i ? 0xFF357ABD : 0xFF25384D,
                        0xFF4A9EFF,
                        0xFF1E2836
                ));
            } else {
                btn.renderer(ButtonComponent.Renderer.flat(
                        0xFF18181A,
                        0xFF222224,
                        0xFF101012
                ));
            }
        }

        if (firstMatch != -1 && !categoryMatches(selectedCategory, searchFilter)) {
            setCategory(firstMatch);
        }
    }

    private boolean categoryMatches(int catIndex, String query) {
        if (catIndex < 0 || catIndex >= CATEGORY_KEYWORDS.length) return false;
        if (catIndex < catButtons.size()) {
            String title = catButtons.get(catIndex).getMessage().getString().toLowerCase(Locale.ROOT);
            if (title.contains(query) || query.contains(title)) return true;
        }
        for (String kw : CATEGORY_KEYWORDS[catIndex]) {
            if (kw.contains(query) || query.contains(kw)) return true;
        }
        return false;
    }

    private void refreshCatHighlights() {
        if (!searchFilter.isEmpty()) {
            filterCategories(searchFilter);
        } else {
            for (int i = 0; i < catButtons.size(); i++) applyCatHighlight(catButtons.get(i), i);
        }
    }

    public void setCategory(int idx) {
        selectedCategory = idx;
        refreshCatHighlights();
        rebuildDetailPanel();
    }

    public void rebuildDetail() { rebuildDetailPanel(); }

    private void rebuildDetailPanel() {
        if (detailPanel == null) return;
        AccordionSection.clearActiveSections();
        detailPanel.clearChildren();

        switch (selectedCategory) {
            case CAT_KEYS -> detailPanel.child(keybindingsPanel.buildPanel(mainScreen));
            case CAT_THEME -> detailPanel.child(uiThemePanel.buildPanel(mainScreen));
            case CAT_CAMERA -> detailPanel.child(cameraPanel.buildPanel(mainScreen));
            case CAT_BUILD -> detailPanel.child(buildingPanel.buildPanel(mainScreen));
            case CAT_AI -> detailPanel.child(aiAgentPanel.buildPanel(mainScreen));
            case CAT_BRIDGE -> detailPanel.child(performancePanel.buildPanel(mainScreen));
            case CAT_ABOUT -> detailPanel.child(moduleInfoPanel.buildPanel(mainScreen));
        }

        if (!searchFilter.isEmpty()) {
            AccordionSection.setExpandAllSearching(true);
        }
    }

    public void requestCloseModal() {
        boolean isDirty = BuildPaliKeybindingManager.get().isDirty(originalKeySnapshot);
        if (!isDirty) {
            EditorConfigPersistenceManager.autoSaveSettings();
            closeModal();
            return;
        }

        FlowLayout content = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        content.gap(8);
        content.child(Components.label(Text.translatable("gui.settings.unsaved_keys_warn")).color(Color.ofArgb(0xFFFFAA00)));
        content.child(Components.label(Text.translatable("gui.settings.unsaved_keys_ask")).color(Color.ofArgb(0xFFCCCCCC)));

        FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
        btnRow.gap(6);

        var cancelBtn = Components.button(Text.translatable("gui.settings.btn_continue_edit"), b -> subModalHelper.closeSubModal());
        size(cancelBtn, Sizing.fixed(65), Sizing.fixed(18));
        cancelBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
        btnRow.child(w(cancelBtn));

        var discardBtn = Components.button(Text.translatable("gui.settings.btn_discard"), b -> {
            BuildPaliKeybindingManager.get().restoreSnapshot(originalKeySnapshot);
            EditorConfigPersistenceManager.autoSaveSettings();
            subModalHelper.closeSubModal();
            closeModal();
        });
        size(discardBtn, Sizing.fixed(65), Sizing.fixed(18));
        discardBtn.renderer(ButtonComponent.Renderer.flat(0xFFFF5555, 0xFFCC3333, 0xFF141416));
        btnRow.child(w(discardBtn));

        var saveBtn = Components.button(Text.translatable("gui.settings.btn_save_close"), b -> {
            subModalHelper.closeSubModal();
            saveAndComplete();
        });
        size(saveBtn, Sizing.fixed(75), Sizing.fixed(18));
        saveBtn.renderer(ButtonComponent.Renderer.flat(0xFF4A9EFF, 0xFF357ABD, 0xFF222224));
        btnRow.child(w(saveBtn));

        content.child(btnRow);
        openSubModal(Text.translatable("gui.settings.title_unsaved").getString(), content);
    }

    private void saveAndComplete() {
        BuildPaliKeybindingManager keyManager = BuildPaliKeybindingManager.get();
        if (keyManager.hasAnyConflict()) {
            List<String> conflicts = keyManager.getConflictDescriptions();
            FlowLayout content = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            content.gap(6);
            content.child(Components.label(Text.translatable("gui.settings.conflict_warn")).color(Color.ofArgb(0xFFFF5555)));
            for (int i = 0; i < Math.min(conflicts.size(), 4); i++) {
                content.child(Components.label(Text.literal(" • " + conflicts.get(i))).color(Color.ofArgb(0xFFFFAA00)));
            }
            if (conflicts.size() > 4) {
                content.child(Components.label(Text.translatable("gui.settings.conflict_more", (conflicts.size() - 4))).color(Color.ofArgb(0xFF888888)));
            }
            content.child(Components.label(Text.translatable("gui.settings.conflict_desc")).color(Color.ofArgb(0xFFCCCCCC)));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
            btnRow.gap(6);

            var fixBtn = Components.button(Text.translatable("gui.settings.btn_fix_conflict"), b -> {
                subModalHelper.closeSubModal();
                KeybindingsSettingsPanel.setShowOnlyConflicts(true);
                setCategory(0);
            });
            size(fixBtn, Sizing.fixed(80), Sizing.fixed(18));
            fixBtn.renderer(ButtonComponent.Renderer.flat(0xFF222224, 0xFF3A3A3C, 0xFF141416));
            btnRow.child(w(fixBtn));

            var forceSaveBtn = Components.button(Text.translatable("gui.settings.btn_force_save"), b -> {
                subModalHelper.closeSubModal();
                executeFinalSave();
            });
            size(forceSaveBtn, Sizing.fixed(70), Sizing.fixed(18));
            forceSaveBtn.renderer(ButtonComponent.Renderer.flat(0xFFFF5555, 0xFFCC3333, 0xFF141416));
            btnRow.child(w(forceSaveBtn));

            content.child(btnRow);
            openSubModal(Text.translatable("gui.settings.title_conflict").getString(), content);
            return;
        }

        executeFinalSave();
    }

    private void executeFinalSave() {
        EditorConfigPersistenceManager.saveSettings();
        originalKeySnapshot = BuildPaliKeybindingManager.get().takeSnapshot();
        MinecraftClient.getInstance().getSoundManager().play(
                PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        EditorState.get().showToast(Text.translatable("gui.settings.toast_saved").getString(), false);
        closeModal();
    }

    public void closeModal() {
        subModalHelper.closeSubModal();
        AccordionSection.clearActiveSections();
        if (modalOverlay != null && modalOverlay.parent() != null) {
            modalOverlay.parent().removeChild(modalOverlay);
        }
        if (onClose != null) {
            onClose.run();
        }
    }
}
