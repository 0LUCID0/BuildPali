package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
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
 *  BuildPali 2열 IDE 표준 모달 설정창 (Settings Modal Coordinator)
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

    public static final String[][] CATEGORY_KEYWORDS = SettingsCategorySearchEngine.CATEGORY_KEYWORDS;

    private final SettingsCategoryPanel keybindingsPanel = new KeybindingsSettingsPanel();
    private final SettingsCategoryPanel uiThemePanel = new UiThemeSettingsPanel();
    private final SettingsCategoryPanel cameraPanel = new CameraSettingsPanel();
    private final BuildingSettingsPanel buildingPanel = new BuildingSettingsPanel();
    private final SettingsCategoryPanel aiAgentPanel = new AiAgentSettingsPanel();
    private final SettingsCategoryPanel performancePanel = new PerformanceSettingsPanel();
    private final SettingsCategoryPanel moduleInfoPanel = new ModuleInfoSettingsPanel((cat, sec) -> setCategory(cat, sec));

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen) {
        this(mainScreen, null, 0, null);
    }

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this(mainScreen, onClose, 0, null);
    }

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose, int initialCategory) {
        this(mainScreen, onClose, initialCategory, null);
    }

    public BuildPaliSettingsModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose, int initialCategory, String sectionFocus) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;
        this.selectedCategory = Math.max(0, Math.min(initialCategory, CAT_ABOUT));
        this.buildingPanel.setFocusedSection(sectionFocus);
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
        modalOverlay = AdaptiveContainer.screenOverlay();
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
        card.surface(EditorStyle.surface(EditorStyle.Token.POPUP_BG));
        card.padding(Insets.of(12));
        card.gap(10);
        card.mouseDown().subscribe((x, y, btn) -> true);

        // 1. 헤더 (타이틀 + 실시간 검색창 + 닫기)
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);
        header.gap(8);

        var titleLabel = Components.label(Text.translatable("gui.settings.title"));
        titleLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        header.child(titleLabel);

        header.child(Components.label(Text.literal(" ")).sizing(Sizing.expand(), Sizing.content()));

        var searchBox = Components.textBox(Sizing.fixed(130), searchFilter);
        searchBox.setMaxLength(30);
        String searchPlaceholder = Text.translatable("gui.settings.search_placeholder").getString();
        searchBox.setSuggestion(searchFilter.isEmpty() ? searchPlaceholder : null);
        searchBox.onChanged().subscribe(val -> {
            searchBox.setSuggestion(val.isEmpty() ? searchPlaceholder : null);
            filterCategories(val);
        });
        tooltip(searchBox, Text.translatable("gui.settings.search_tooltip"));
        header.child(w(searchBox));

        var closeBtn = Components.button(Text.empty(), b -> requestCloseModal());
        size(closeBtn, Sizing.fixed(18), Sizing.fixed(18));
        GuiIconResources.styleThemedIconButton(closeBtn, GuiIconResources.CLOSE);
        tooltip(closeBtn, Text.translatable("gui.settings.close_tooltip"));
        header.child(w(closeBtn));

        card.child(header);

        FlowLayout sepHeader = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sepHeader.surface(EditorStyle.surface(EditorStyle.Token.SEPARATOR));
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
        sepVer.surface(EditorStyle.surface(EditorStyle.Token.SEPARATOR));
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

        var resetBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                GuiIconResources.REFRESH, 22, "settings.reset", Text.translatable("gui.settings.reset_btn"), b -> {
            FlowLayout confirmContent = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
            confirmContent.gap(8);
            confirmContent.child(Components.label(Text.translatable("gui.settings.reset_confirm_msg"))
                .color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.TEXT))));

            FlowLayout btnRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            btnRow.horizontalAlignment(HorizontalAlignment.RIGHT);
            btnRow.gap(6);

            var cancelBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                    GuiIconResources.CLOSE, 22, "settings.reset.cancel", Text.translatable("gui.button.cancel"),
                    subB -> subModalHelper.closeSubModal());
            btnRow.child(w(cancelBtn));

            var doResetBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareSemanticBtn(
                    GuiIconResources.CHECK, 22, "settings.reset.confirm", Text.translatable("gui.settings.btn_do_reset"),
                    Semantic.DANGER, Semantic.DANGER_HOVER, Semantic.DANGER_HOVER, subB -> {
                EditorConfigPersistenceManager.resetSettings();
                originalKeySnapshot = BuildPaliKeybindingManager.get().takeSnapshot();
                MinecraftClient.getInstance().getSoundManager().play(
                        PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                EditorState.get().showToast(Text.translatable("gui.settings.toast_reset").getString(), false);
                rebuildDetailPanel();
                subModalHelper.closeSubModal();
            });
            btnRow.child(w(doResetBtn));

            confirmContent.child(btnRow);
            openSubModal(Text.translatable("gui.settings.confirm_reset_title").getString(), confirmContent);
        });
        footer.child(w(resetBtn));

        footer.child(Components.label(Text.literal(" ")).sizing(Sizing.expand(), Sizing.content()));

        var closeBtnFooter = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareIconBtn(
                GuiIconResources.CLOSE, 22, "settings.close", Text.translatable("gui.settings.btn_close"), b -> requestCloseModal());
        footer.child(w(closeBtnFooter));

        var okBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.squareSemanticBtn(
                GuiIconResources.CHECK, 22, "settings.save", Text.translatable("gui.settings.btn_save"),
                Semantic.SUCCESS, Semantic.SUCCESS_HOVER, Semantic.SUCCESS_HOVER, b -> saveAndComplete());
        footer.gap(6);
        footer.child(w(okBtn));

        FlowLayout sepFooter = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(1));
        sepFooter.surface(EditorStyle.surface(EditorStyle.Token.SEPARATOR));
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
    /** The page shown, one of the {@code CAT_*} constants. */
    public int selectedCategory() {
        return selectedCategory;
    }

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
        SettingsCategorySearchEngine.applyCatHighlight(btn, catIndex, selectedCategory);
        return btn;
    }

    private void filterCategories(String query) {
        this.searchFilter = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        SettingsCategorySearchEngine.filterCategories(this.searchFilter, catButtons, selectedCategory, this::setCategory);
    }

    private void refreshCatHighlights() {
        if (!searchFilter.isEmpty()) {
            filterCategories(searchFilter);
        } else {
            for (int i = 0; i < catButtons.size(); i++) {
                SettingsCategorySearchEngine.applyCatHighlight(catButtons.get(i), i, selectedCategory);
            }
        }
    }

    public void setCategory(int idx) {
        setCategory(idx, null);
    }

    public void setCategory(int idx, String sectionFocus) {
        selectedCategory = Math.max(0, Math.min(idx, CAT_ABOUT));
        buildingPanel.setFocusedSection(sectionFocus);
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
        SettingsSaveConfirmationHandler.requestCloseModal(
                originalKeySnapshot,
                subModalHelper,
                req -> openSubModal(req.title(), req.content()),
                this::saveAndComplete,
                this::closeModal
        );
    }

    private void saveAndComplete() {
        SettingsSaveConfirmationHandler.saveAndComplete(
                subModalHelper,
                req -> openSubModal(req.title(), req.content()),
                this::setCategory,
                this::executeFinalSave
        );
    }

    private void executeFinalSave() {
        SettingsSaveConfirmationHandler.executeFinalSave(
                this::closeModal,
                snap -> this.originalKeySnapshot = snap
        );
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
