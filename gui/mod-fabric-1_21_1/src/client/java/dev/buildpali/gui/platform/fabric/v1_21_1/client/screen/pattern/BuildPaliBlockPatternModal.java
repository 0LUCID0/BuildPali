package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.pattern;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.catalog.BlockCatalogFilterBar;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.catalog.BlockCatalogGridView;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Semantic;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;

import net.minecraft.client.MinecraftClient;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternDistributionBarComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BPUI;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 *  크리에이티브 인벤토리 수준의 전방위 블록 탐색 & 패턴 편집기 모달
 *
 * <p>모장의 Creative Inventory와 Bedrock Editor를 결합하여,
 * 하드코딩된 프리셋에 의존하지 않고 마인크래프트 레지스트리의 전체 블록을
 * 카테고리(건축, 자연, 색상, 기능, 전체)와 실시간 검색으로 자유롭게 탐색하여
 * 정밀한 다중 블록 가중치 및 BlockState 속성 패턴을 구성할 수 있는 전문 스튜디오입니다.</p>
 */
public final class BuildPaliBlockPatternModal {

    private final BuildPaliOwoMainScreen mainScreen;
    private final Runnable onClose;
    private final BlockPatternModel model = new BlockPatternModel();

    private final BlockCatalogFilterBar filterBar;
    private final PatternToolsAndExpressionBar toolsExprBar;
    private final PatternPresetStorageBar presetStorageBar;

    /** A catalog click replaces the picked segment's block (else it adds a segment). */
    public static boolean catalogReplace;

    private FlowLayout overlay;
    private FlowLayout entriesListContainer;
    private FlowLayout catalogGridContainer;
    private boolean ignoreFirstBackdropClick = true;

    public BuildPaliBlockPatternModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

        this.filterBar = new BlockCatalogFilterBar(
                cat -> rebuildCatalogGrid(),
                query -> rebuildCatalogGrid(),
                BuildPaliBlockPatternModal::playClickSound
        );
        this.toolsExprBar = new PatternToolsAndExpressionBar(
                model,
                BuildPaliBlockPatternModal::playClickSound,
                this::rebuildEntriesList
        );
        this.presetStorageBar = new PatternPresetStorageBar(
                model,
                BuildPaliBlockPatternModal::playClickSound,
                this::rebuildEntriesList
        );

        // the material the tools build with
        model.loadFromPatternString(dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get());
        dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected = 0;
        // one block: a click in the catalog picks another (as a palette does); several: it adds one
        catalogReplace = model.getEntries().size() == 1;
    }

    public FlowLayout buildModal() {
        int sw = 854, sh = 480;
        var win = MinecraftClient.getInstance().getWindow();
        if (win != null) { sw = win.getScaledWidth(); sh = win.getScaledHeight(); }
        overlay = AdaptiveContainer.screenOverlay();
        overlay.positioning(Positioning.absolute(0, 0));
        overlay.surface(Surface.BLANK);
        overlay.horizontalAlignment(HorizontalAlignment.CENTER);
        overlay.verticalAlignment(VerticalAlignment.CENTER);
        ignoreFirstBackdropClick = true;

        overlay.mouseDown().subscribe((x, y, btn) -> {
            if (ignoreFirstBackdropClick) {
                ignoreFirstBackdropClick = false;
                return true;
            }
            closeModal();
            return true;
        });

        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 680, 860, 440, 620);
        card.surface(Surface.flat(0xFF19191D));
        card.padding(Insets.of(10));
        card.gap(6);
        card.mouseDown().subscribe((x, y, btn) -> true);
        card.keyPress().subscribe((keyCode, scanCode, modifiers) -> {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeModal();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                applyPattern();
                return true;
            }
            return false;
        });

        // ── 1. 상단 헤더 ──────────────────────────────────────────
        FlowLayout header = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        header.verticalAlignment(VerticalAlignment.CENTER);

        var titleLabel = Components.label(Text.translatable("gui.pattern.modal_title"));
        header.child(w(titleLabel));

        FlowLayout spacer = Containers.horizontalFlow(Sizing.expand(), Sizing.fixed(1));
        header.child(spacer);

        var closeBtn = dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources.styleCloseButton(
            Components.button(Text.empty(), b -> closeModal())
        );
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        header.child(w(closeBtn));
        card.child(header);

        card.child(BPUI.separator(0xFF2E2E34));

        // ── 2. 메인 바디: 좌우 2열 분할 레이아웃 ──────────────────
        FlowLayout bodyColumns = Containers.horizontalFlow(Sizing.fill(100), Sizing.expand());
        bodyColumns.gap(8);

        // 좌측 열: 크리에이티브 블록 탐색기 (50% 너비)
        // halves of what the gap leaves (fill(50) twice and a gap ran past the card)
        FlowLayout leftCol = Containers.verticalFlow(Sizing.expand(50), Sizing.fill(100));
        leftCol.surface(Surface.flat(0xFF1E1E24));
        leftCol.padding(Insets.of(8));
        leftCol.gap(6);

        leftCol.child(filterBar.buildCategoryRow());
        leftCol.child(filterBar.buildSearchRow());
        leftCol.child(catalogModeRow());

        catalogGridContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        catalogGridContainer.gap(3);
        rebuildCatalogGrid();

        var catalogScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), catalogGridContainer);
        catalogScroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
        catalogScroll.padding(Insets.of(2));
        leftCol.child(catalogScroll);
        bodyColumns.child(leftCol);

        // 우측 열: 패턴 컴포지션 & 가중치 슬라이더 (50% 너비)
        FlowLayout rightCol = Containers.verticalFlow(Sizing.expand(50), Sizing.fill(100));
        rightCol.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.surface(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.PANEL_HEADER_BG));
        rightCol.padding(Insets.of(8));
        rightCol.gap(6);

        FlowLayout rightInner = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        rightInner.gap(6);
        rightInner.child(w(Components.label(Text.translatable("gui.pattern.distribution_breakdown"))));
        var bar = dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.editable(model, 24, this::rebuildEntriesList);
        bar.id("pattern.bar");
        rightInner.child(bar);
        rightInner.child(barControls());
        entriesListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        entriesListContainer.gap(3);
        rebuildEntriesList();
        rightInner.child(entriesListContainer);

        // wraps: the label and three mode buttons are wider than a half-width column
        FlowLayout modeRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        modeRow.gap(4);
        modeRow.child(w(Components.label(Text.translatable("gui.pattern.distribution_label"))));

        for (BlockPatternModel.DistributionMode mode : BlockPatternModel.DistributionMode.values()) {
            net.minecraft.util.Identifier mIcon = switch (mode) {
                case RANDOM_NOISE -> GuiIconResources.NOISE;
                case VERTICAL_GRADIENT -> GuiIconResources.GRADIENT;
                case LAYERED -> GuiIconResources.LAYERS;
            };
            var modeBtn = BPViewBuilder.squareToggleBtn(mIcon, 20, "pattern.dist." + mode.name().toLowerCase(java.util.Locale.ROOT),
                    Text.empty()
                        .append(mode.getLabel().copy().styled(s -> s.withColor(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.ACCENT))))
                        .append("\n")
                        .append(mode.getDescription().copy().styled(s -> s.withColor(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.get(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token.TEXT_MUTED)))),
                    () -> model.getDistributionMode() == mode,
                    b -> {
                model.setDistributionMode(mode);
                playClickSound();
                if (mainScreen != null) mainScreen.rebuildAllDockTabs();
            });
            modeRow.child(w(modeBtn));
        }
        rightInner.child(modeRow);


        rightInner.child(toolsExprBar.buildToolRow());
        rightInner.child(presetStorageBar.buildStorageRow());
        rightInner.child(builtInPresets());
        rightInner.child(toolsExprBar.buildExpressionRow());

        var rightScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), rightInner);
        rightScroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
        rightCol.child(rightScroll);
        bodyColumns.child(rightCol);
        card.child(bodyColumns);

        // ── 3. 하단 액션 버튼 행 ──────────────────────────────────
        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        actions.gap(6);
        actions.horizontalAlignment(HorizontalAlignment.RIGHT);

        var cancelBtn = BPViewBuilder.squareIconBtn(GuiIconResources.CLOSE, 22, "pattern.cancel",
                Text.translatable("gui.button.cancel"), b -> closeModal());
        actions.child(w(cancelBtn));

        var applyBtn = BPViewBuilder.squareSemanticBtn(GuiIconResources.CHECK, 22, "pattern.apply",
                Text.translatable("gui.pattern.btn.apply"),
                Semantic.SUCCESS, Semantic.SUCCESS_HOVER, Semantic.SUCCESS_HOVER, b -> applyPattern());
        actions.child(w(applyBtn));

        card.child(actions);
        overlay.child(card);

        return overlay;
    }

    private FlowLayout catalogModeHolder;

    /** Over the catalog: what a click on a block does - add a segment, or replace the picked one. */
    private FlowLayout catalogModeRow() {
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        row.child(w(Components.label(Text.translatable("gui.pattern.catalog_click"))));
        for (boolean replace : new boolean[]{ false, true }) {
            var chip = BPViewBuilder.squareToggleBtn(replace ? GuiIconResources.REPLACE : GuiIconResources.PLUS,
                    18, replace ? "catalog.mode_replace" : "catalog.mode_add",
                    Text.translatable(replace ? "gui.pattern.catalog.replace" : "gui.pattern.catalog.add"),
                    () -> catalogReplace == replace, b -> {
                catalogReplace = replace;
                playClickSound();
                var parent = (FlowLayout) catalogModeHolder.parent();
                int at = parent.children().indexOf(catalogModeHolder);
                parent.removeChild(catalogModeHolder);
                parent.child(at, catalogModeRow());
            });
            row.child(w(chip));
        }
        catalogModeHolder = row;
        return row;
    }

    /** Ready-made patterns: a click puts one in the bar. */
    private FlowLayout builtInPresets() {
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(3);
        row.child(w(Components.label(Text.translatable("gui.pattern.presets"))));
        for (var preset : dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.PalettePresetsPanelView.PALETTE_PRESETS) {
            var chip = Components.button(Text.translatable("gui.palette_preset." + preset.key()), b -> {
                model.loadFromPatternString(preset.formula());
                if (BlockPatternModel.integerMode) model.toIntegerMode();
                dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected = 0;
                playClickSound();
                rebuildEntriesList();
            });
            size(chip, Sizing.content(), Sizing.fixed(16));
            chip.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.chip(false));
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler.markCustomRenderer(chip);
            tooltip(chip, Text.literal(preset.formula()));
            row.child(w(chip));
        }
        return row;
    }

    /** Under the bar: + (another of the picked block), - (the picked segment), and whole numbers / percent. */
    private FlowLayout barControls() {
        FlowLayout row = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        row.gap(4);
        var add = BPViewBuilder.squareIconBtn(GuiIconResources.PLUS, 18, "pattern.add",
                Text.translatable("gui.pattern.tip.add"), b -> {
            int sel = dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected;
            var entries = model.getEntries();
            model.addShare(sel >= 0 && sel < entries.size() ? entries.get(sel).getBlockId() : "stone");
            dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected = model.getEntries().size() - 1;
            playClickSound();
            rebuildEntriesList();
        });
        row.child(w(add));
        var remove = BPViewBuilder.squareIconBtn(GuiIconResources.MINUS, 18, "pattern.remove",
                Text.translatable("gui.pattern.tip.remove"), b -> {
            int sel = dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected;
            if (sel >= 0 && sel < model.getEntries().size() && model.getEntries().size() > 1) {
                model.removeEntry(sel);
                dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternBar.selected = Math.min(sel, model.getEntries().size() - 1);
                playClickSound();
                rebuildEntriesList();
            }
        });
        row.child(w(remove));
        row.child(Containers.horizontalFlow(Sizing.fixed(6), Sizing.fixed(1)));
        for (boolean ints : new boolean[]{ true, false }) {
            boolean on = BlockPatternModel.integerMode == ints;
            var modeText = Text.translatable(ints ? "gui.pattern.mode.int" : "gui.pattern.mode.float");
            var mode = Components.button(modeText, b -> {
                if (ints && !BlockPatternModel.integerMode) model.toIntegerMode();
                else if (!ints && BlockPatternModel.integerMode) model.toPercentMode();
                playClickSound();
                if (mainScreen != null) mainScreen.rebuildAllDockTabs();
                rebuildEntriesList();
                rebuildModeRow();
            });
            var tr = MinecraftClient.getInstance().textRenderer;
            int modeW = tr == null ? 56 : Math.max(44, tr.getWidth(modeText) + 12);
            size(mode, Sizing.fixed(modeW), Sizing.fixed(16));
            mode.renderer(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.chip(on));
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler.markCustomRenderer(mode);
            ((Component) (Object) mode).id(ints ? "pattern.mode_int" : "pattern.mode_float");
            row.child(w(mode));
        }
        if (BlockPatternModel.integerMode && model.approx) {
            var approx = Components.label(Text.translatable("gui.pattern.approx"));
            approx.color(io.wispforest.owo.ui.core.Color.ofArgb(0xFFFBBF24));
            row.child(w(approx));
        }
        modeRowHolder = row;
        return row;
    }

    private FlowLayout modeRowHolder;

    /** The controls again (the mode lit, the "≈" note), in place. */
    private void rebuildModeRow() {
        if (modeRowHolder == null || modeRowHolder.parent() == null) return;
        var parent = (FlowLayout) modeRowHolder.parent();
        int at = parent.children().indexOf(modeRowHolder);
        parent.removeChild(modeRowHolder);
        parent.child(at, barControls());
    }

    private void rebuildCatalogGrid() {
        BlockCatalogGridView.populateCatalogGrid(
                catalogGridContainer,
                filterBar.getSelectedCategory(),
                filterBar.getSearchQuery(),
                model,
                () -> {
                    playClickSound();
                    rebuildEntriesList();
                }
        );
    }

    private void rebuildEntriesList() {
        BlockPatternEntryListView.populateEntriesList(
                entriesListContainer, model, this::rebuildEntriesList, BuildPaliBlockPatternModal::playClickSound
        );
        toolsExprBar.syncExpressionText();
    }

    private void applyPattern() {
        String patternStr = model.toPatternString();
        dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.set(patternStr);

        WorldEditorPanelState state = WorldEditorPanelState.get();
        if (state != null) {
            List<BlockPatternModel.PatternEntry> entries = model.getEntries();
            for (int i = 0; i < 9; i++) {
                if (i < entries.size()) {
                    state.patternSlots[i] = entries.get(i).getBlockId();
                    state.patternWeights[i] = entries.get(i).getWeight();
                } else {
                    state.patternSlots[i] = "";
                    state.patternWeights[i] = 0;
                }
            }
        }

        EditorState est = EditorState.get();
        if ("line".equals(est.activeTool)) {
            est.linePattern = patternStr;
        } else if ("catenary".equals(est.activeTool)) {
            est.catenaryPattern = patternStr;
        }

        est.showToast(Text.translatable("gui.pattern.toast.applied", patternStr).getString(), false);
        closeModal();

        if (mainScreen != null) {
            mainScreen.rebuildAllDockTabs();
        }
    }

    public void closeModal() {
        if (onClose != null) {
            onClose.run();
        }
    }

    private static void playClickSound() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getSoundManager() != null) {
            client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
