package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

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
 * 🧱 크리에이티브 인벤토리 수준의 전방위 블록 탐색 & 패턴 편집기 모달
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

        // 기존 WorldEditorPanelState에서 현재 설정된 패턴 복원
        WorldEditorPanelState state = WorldEditorPanelState.get();
        if (state != null) {
            String expr = state.buildPatternExpr();
            if (expr != null && !expr.isBlank()) {
                model.loadFromPatternString(expr);
            }
        }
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

        var closeBtn = Components.button(Text.literal("✖"), b -> closeModal());
        size(closeBtn, Sizing.fixed(20), Sizing.fixed(20));
        closeBtn.renderer(ButtonComponent.Renderer.flat(0xFF2E2E34, 0xFF42424A, 0xFF18181A));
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
        leftCol.child(w(Components.label(Text.translatable("gui.pattern.click_hint"))));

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
        rightCol.surface(Surface.flat(0xFF1E1E24));
        rightCol.padding(Insets.of(8));
        rightCol.gap(6);

        rightCol.child(w(Components.label(Text.translatable("gui.pattern.distribution_breakdown"))));
        rightCol.child(PatternDistributionBarComponent.create(model, 16));

        // wraps: the label and three mode buttons are wider than a half-width column
        FlowLayout modeRow = Containers.ltrTextFlow(Sizing.fill(100), Sizing.content());
        modeRow.gap(4);
        modeRow.child(w(Components.label(Text.translatable("gui.pattern.distribution_label"))));

        for (BlockPatternModel.DistributionMode mode : BlockPatternModel.DistributionMode.values()) {
            boolean isSelected = model.getDistributionMode() == mode;
            var modeBtn = Components.button(mode.getLabel(), b -> {
                model.setDistributionMode(mode);
                playClickSound();
                if (mainScreen != null) mainScreen.rebuildAllDockTabs();
            });
            size(modeBtn, Sizing.content(), Sizing.fixed(16));
            modeBtn.renderer(ButtonComponent.Renderer.flat(
                    isSelected ? 0xFF1D4ED8 : 0xFF282830,
                    isSelected ? 0xFF2563EB : 0xFF3A3A42,
                    0xFF1A1A1E
            ));
            tooltip(modeBtn, Text.empty().append("§e").append(mode.getLabel()).append("§r\n§7").append(mode.getDescription()));
            modeRow.child(w(modeBtn));
        }
        rightCol.child(modeRow);

        entriesListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        entriesListContainer.gap(3);
        rebuildEntriesList();

        var entriesScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), entriesListContainer);
        entriesScroll.padding(Insets.of(2));
        rightCol.child(entriesScroll);

        rightCol.child(toolsExprBar.buildToolRow());
        rightCol.child(presetStorageBar.buildStorageRow());
        rightCol.child(toolsExprBar.buildExpressionRow());

        bodyColumns.child(rightCol);
        card.child(bodyColumns);

        // ── 3. 하단 액션 버튼 행 ──────────────────────────────────
        FlowLayout actions = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        actions.gap(8);
        actions.horizontalAlignment(HorizontalAlignment.RIGHT);

        var cancelBtn = Components.button(Text.translatable("gui.button.cancel"), b -> closeModal());
        size(cancelBtn, Sizing.fixed(70), Sizing.fixed(20));
        cancelBtn.renderer(ButtonComponent.Renderer.flat(0xFF282830, 0xFF3A3A42, 0xFF1A1A1E));
        actions.child(w(cancelBtn));

        var applyBtn = Components.button(Text.translatable("gui.pattern.btn.apply"), b -> applyPattern());
        size(applyBtn, Sizing.fixed(160), Sizing.fixed(20));
        applyBtn.renderer(ButtonComponent.Renderer.flat(0xFF1E3A20, 0xFF2D5A30, 0xFF122014));
        actions.child(w(applyBtn));

        card.child(actions);
        overlay.child(card);

        return overlay;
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
