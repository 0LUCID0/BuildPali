package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.block.Blocks;
import net.minecraft.util.Identifier;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockCatalogRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.BlockPatternModel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pattern.PatternDistributionBarComponent;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlockColorHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.AdaptiveContainer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.BPUI;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.*;
import net.minecraft.block.Block;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;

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

    private FlowLayout overlay;
    private FlowLayout entriesListContainer;
    private FlowLayout catalogGridContainer;
    private TextBoxComponent exprBox;
    private TextBoxComponent searchBox;
    private boolean ignoreFirstBackdropClick = true;

    private BlockCatalogRegistry.Category selectedCategory = BlockCatalogRegistry.Category.BUILDING;
    private String searchQuery = "";

    public BuildPaliBlockPatternModal(BuildPaliOwoMainScreen mainScreen, Runnable onClose) {
        this.mainScreen = mainScreen;
        this.onClose = onClose;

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
        overlay = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
        overlay.surface(Surface.flat(0x88000000)); // 반투명 딤 백드롭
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

        // 반응형 와이드 모달 카드 (화면 해상도 대응: 680~860px 너비, 440~620px 높이)
        FlowLayout card = AdaptiveContainer.autoCard(0.85, 0.85, 680, 860, 440, 620);
        card.surface(Surface.flat(0xFA19191D));
        card.padding(Insets.of(10));
        card.gap(6);
        card.mouseDown().subscribe((x, y, btn) -> true);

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

        // ────── 좌측 열: 크리에이티브 블록 탐색기 (50% 너비) ───────
        FlowLayout leftCol = Containers.verticalFlow(Sizing.fill(50), Sizing.fill(100));
        leftCol.surface(Surface.flat(0xFF1E1E24));
        leftCol.padding(Insets.of(8));
        leftCol.gap(6);

        // 카테고리 탭 버튼 행
        FlowLayout catRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        catRow.gap(3);
        for (BlockCatalogRegistry.Category cat : BlockCatalogRegistry.Category.values()) {
            boolean isSel = cat == selectedCategory;
            var catBtn = Components.button(cat.getLabel(), b -> {
                selectedCategory = cat;
                playClickSound();
                rebuildCatalogGrid();
                rebuildLeftCol(leftCol);
            });
            size(catBtn, Sizing.content(), Sizing.fixed(18));
            catBtn.renderer(ButtonComponent.Renderer.flat(
                    isSel ? 0xFF1D4ED8 : 0xFF282830,
                    isSel ? 0xFF2563EB : 0xFF383842,
                    0xFF1A1A1E
            ));
            tooltip(catBtn, Text.empty().append("§e").append(cat.getLabel()).append("§r\n§7").append(cat.getDescription()));
            catRow.child(w(catBtn));
        }
        leftCol.child(catRow);

        // 검색 필터 행
        FlowLayout searchRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        searchRow.verticalAlignment(VerticalAlignment.CENTER);
        searchRow.gap(4);

        searchBox = Components.textBox(Sizing.expand(), searchQuery);
        searchBox.setSuggestion(Text.translatable("gui.pattern.search_placeholder").getString());
        searchBox.onChanged().subscribe(val -> {
            this.searchQuery = val == null ? "" : val.trim();
            rebuildCatalogGrid();
        });
        searchRow.child(w(searchBox));

        var clearSearchBtn = Components.button(Text.translatable("gui.button.clear"), b -> {
            searchBox.setText("");
            this.searchQuery = "";
            rebuildCatalogGrid();
        });
        size(clearSearchBtn, Sizing.content(), Sizing.fixed(18));
        clearSearchBtn.renderer(ButtonComponent.Renderer.flat(0xFF282830, 0xFF383842, 0xFF18181E));
        searchRow.child(w(clearSearchBtn));
        leftCol.child(searchRow);

        leftCol.child(w(Components.label(Text.translatable("gui.pattern.click_hint"))));

        // 크리에이티브 블록 그리드 (스크롤 가능)
        catalogGridContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        catalogGridContainer.gap(3);
        rebuildCatalogGrid();

        var catalogScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), catalogGridContainer);
        catalogScroll.padding(Insets.of(2));
        leftCol.child(catalogScroll);

        bodyColumns.child(leftCol);

        // ────── 우측 열: 패턴 컴포지션 & 가중치 슬라이더 (50% 너비) ─
        FlowLayout rightCol = Containers.verticalFlow(Sizing.fill(50), Sizing.fill(100));
        rightCol.surface(Surface.flat(0xFF1E1E24));
        rightCol.padding(Insets.of(8));
        rightCol.gap(6);

        // 1. 시각적 세그먼트 가중치 비율 분포 바
        rightCol.child(w(Components.label(Text.translatable("gui.pattern.distribution_breakdown"))));
        rightCol.child(PatternDistributionBarComponent.create(model, 16));

        // 2. 분배 방식 칩
        FlowLayout modeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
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

        // 3. 구성된 블록 목록 (스크롤 가능)
        entriesListContainer = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        entriesListContainer.gap(3);
        rebuildEntriesList();

        var entriesScroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), entriesListContainer);
        entriesScroll.padding(Insets.of(2));
        rightCol.child(entriesScroll);

        // 4. 비율 조율 버튼 행 (정규화 / 균등분배 / 비우기)
        FlowLayout toolRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        toolRow.gap(4);

        var normBtn = Components.button(Text.translatable("gui.pattern.btn.normalize"), b -> {
            model.normalize();
            playClickSound();
            rebuildEntriesList();
        });
        size(normBtn, Sizing.content(), Sizing.fixed(18));
        normBtn.renderer(ButtonComponent.Renderer.flat(0xFF282830, 0xFF3A3A42, 0xFF1A1A1E));
        tooltip(normBtn, Text.translatable("gui.pattern.tip.normalize"));
        toolRow.child(w(normBtn));

        var eqBtn = Components.button(Text.translatable("gui.pattern.btn.equalize"), b -> {
            model.equalize();
            playClickSound();
            rebuildEntriesList();
        });
        size(eqBtn, Sizing.content(), Sizing.fixed(18));
        eqBtn.renderer(ButtonComponent.Renderer.flat(0xFF282830, 0xFF3A3A42, 0xFF1A1A1E));
        tooltip(eqBtn, Text.translatable("gui.pattern.tip.equalize"));
        toolRow.child(w(eqBtn));

        var clearBtn = Components.button(Text.translatable("gui.pattern.btn.reset"), b -> {
            model.clear();
            playClickSound();
            rebuildEntriesList();
        });
        size(clearBtn, Sizing.content(), Sizing.fixed(18));
        clearBtn.renderer(ButtonComponent.Renderer.flat(0xFF382020, 0xFF4A2A2A, 0xFF1E1414));
        tooltip(clearBtn, Text.translatable("gui.pattern.tip.reset"));
        toolRow.child(w(clearBtn));

        rightCol.child(toolRow);

        // 5. 수식 텍스트 필드
        FlowLayout exprRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        exprRow.verticalAlignment(VerticalAlignment.CENTER);
        exprRow.gap(3);

        exprRow.child(w(Components.label(Text.translatable("gui.pattern.expr_label"))));
        exprBox = Components.textBox(Sizing.expand(), model.toPatternString());
        exprRow.child(w(exprBox));

        var parseBtn = Components.button(Text.translatable("gui.pattern.btn.load"), b -> {
            String text = exprBox.getText();
            if (model.loadFromPatternString(text)) {
                playClickSound();
                rebuildEntriesList();
                EditorState.get().showToast(Text.translatable("gui.pattern.toast.loaded").getString(), false);
            } else {
                EditorState.get().showToast(Text.translatable("gui.pattern.toast.invalid").getString(), true);
            }
        });
        size(parseBtn, Sizing.content(), Sizing.fixed(18));
        parseBtn.renderer(ButtonComponent.Renderer.flat(0xFF282830, 0xFF3A3A42, 0xFF1A1A1E));
        exprRow.child(w(parseBtn));

        rightCol.child(exprRow);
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

        // 모델 변경 시 수식 상자 자동 동기화
        model.addListener(() -> {
            if (exprBox != null) {
                exprBox.setText(model.toPatternString());
            }
        });

        return overlay;
    }

    private void rebuildLeftCol(FlowLayout leftCol) {
        // 탭 전환 시 UI 다시 갱신
        if (overlay != null && mainScreen != null) {
            // 카탈로그 그리드만 즉각 갱신
            rebuildCatalogGrid();
        }
    }

    /**
     * 좌측 크리에이티브 블록 카탈로그 그리드 빌드
     */
    private void rebuildCatalogGrid() {
        if (catalogGridContainer == null) return;
        catalogGridContainer.clearChildren();

        List<BlockCatalogRegistry.BlockCatalogEntry> entries =
                BlockCatalogRegistry.query(selectedCategory, searchQuery);

        if (entries.isEmpty()) {
            catalogGridContainer.child(w(Components.label(Text.translatable("gui.pattern.no_match"))));
            return;
        }

        // 5열씩 배치하여 깔끔한 크리에이티브 인벤토리 그리드 구성
        final int COLUMNS = 5;
        FlowLayout currentRow = null;

        for (int i = 0; i < entries.size(); i++) {
            if (i % COLUMNS == 0) {
                currentRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
                currentRow.gap(3);
                catalogGridContainer.child(currentRow);
            }

            final BlockCatalogRegistry.BlockCatalogEntry entry = entries.get(i);
            var itemBtn = Components.button(Text.literal("■"), b -> {
                // 클릭 시 우측 패턴 리스트에 추가
                model.addEntry(entry.id(), 20.0);
                model.normalize();
                playClickSound();
                rebuildEntriesList();
                EditorState.get().showToast(Text.translatable("gui.pattern.toast.added", entry.displayName()).getString(), false);
            });
            int blockColor = entry.color();
            size(itemBtn, Sizing.fill(18), Sizing.fixed(20));
            itemBtn.renderer(ButtonComponent.Renderer.flat(blockColor, 0xFF4A9EFF, 0xFF16161A));
            tooltip(itemBtn, Text.empty().append("§e").append(entry.displayName()).append("§r\n§7minecraft:").append(entry.id()).append("\n").append(Text.translatable("gui.pattern.tip.click_to_add")));

            if (currentRow != null) {
                currentRow.child(w(itemBtn));
            }
        }
    }

    /**
     * 우측 패턴 항목 리스트 빌드
     */
    private void rebuildEntriesList() {
        if (entriesListContainer == null) return;
        entriesListContainer.clearChildren();

        List<BlockPatternModel.PatternEntry> entries = model.getEntries();
        for (int i = 0; i < entries.size(); i++) {
            final int index = i;
            final BlockPatternModel.PatternEntry entry = entries.get(i);

            FlowLayout row = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
            row.surface(Surface.flat(0xFF22222A));
            row.padding(Insets.of(2, 4, 2, 4));
            row.verticalAlignment(VerticalAlignment.CENTER);
            row.gap(4);

            // 색상 인디케이터
            FlowLayout colorDot = Containers.horizontalFlow(Sizing.fixed(12), Sizing.fixed(12));
            colorDot.surface(Surface.flat(BlockColorHelper.getColor(entry.getBlockId())));
            row.child(colorDot);

            // 블록 이름 라벨
            String cleanId = entry.getBlockId();
            String displayName = cleanId;
            try {
                Block block = Registries.BLOCK.get(Identifier.of("minecraft", cleanId));
                if (block != null && block != Blocks.AIR) {
                    displayName = block.getName().getString();
                }
            } catch (Exception ignored) {}

            var nameLabel = Components.label(Text.literal(displayName));
            tooltip(nameLabel, Text.literal("§7ID: " + cleanId));
            size(nameLabel, Sizing.fixed(80), Sizing.content());
            row.child(w(nameLabel));

            // 슬라이더 (0~100%)
            FlowLayout sliderRow = BPViewBuilder.buildSteppedSliderRow(
                    "", 0, 100, (int) Math.round(entry.getWeight()), 1, "%",
                    newVal -> {
                        entry.setWeight(newVal);
                        model.notifyChanged();
                    }
            );
            row.child(sliderRow);

            // BlockState 속성 토글 버튼 (속성이 있는 블록인 경우)
            try {
                Block block = Registries.BLOCK.get(Identifier.of("minecraft", cleanId));
                if (block != null && !block.getDefaultState().getProperties().isEmpty()) {
                    var propBtn = Components.button(Text.translatable("gui.pattern.btn.properties"), b -> cycleBlockProperty(entry, block));
                    size(propBtn, Sizing.content(), Sizing.fixed(16));
                    propBtn.renderer(ButtonComponent.Renderer.flat(0xFF2C3E50, 0xFF34495E, 0xFF1A252F));
                    tooltip(propBtn, Text.translatable("gui.pattern.tip.properties"));
                    row.child(w(propBtn));
                }
            } catch (Exception ignored) {}

            // 삭제 버튼 (항목이 2개 이상일 때만 허용)
            if (entries.size() > 1) {
                var delBtn = Components.button(Text.literal("✖"), b -> {
                    model.removeEntry(index);
                    playClickSound();
                    rebuildEntriesList();
                });
                size(delBtn, Sizing.fixed(16), Sizing.fixed(16));
                delBtn.renderer(ButtonComponent.Renderer.flat(0xFF402020, 0xFF602828, 0xFF281414));
                tooltip(delBtn, Text.translatable("gui.pattern.tip.remove"));
                row.child(w(delBtn));
            }

            entriesListContainer.child(row);
        }

        if (exprBox != null) {
            exprBox.setText(model.toPatternString());
        }
    }

    /**
     * 블록의 BlockState 속성을 순환 변경하여 패턴 식에 반영
     */
    private void cycleBlockProperty(BlockPatternModel.PatternEntry entry, Block block) {
        if (entry == null || block == null) return;
        var properties = block.getDefaultState().getProperties();
        if (properties.isEmpty()) return;

        Property<?> prop = properties.iterator().next();
        String currentId = entry.getBlockId();

        // 기존 속성이 지정되어 있는지 확인
        if (!currentId.contains("[")) {
            // 첫 번째 속성 부여
            Object firstVal = prop.getValues().iterator().next();
            entry.setBlockId(currentId + "[" + prop.getName() + "=" + firstVal + "]");
        } else {
            // 속성 해제 (기본 블록으로 복원)
            String baseId = currentId.substring(0, currentId.indexOf('['));
            entry.setBlockId(baseId);
        }

        playClickSound();
        model.notifyChanged();
        rebuildEntriesList();
    }

    private void applyPattern() {
        String patternStr = model.toPatternString();

        // 1. WorldEditorPanelState에 동기화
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

        // 2. 토스트 피드백 표시
        EditorState.get().showToast(Text.translatable("gui.pattern.toast.applied", patternStr).getString(), false);

        // 3. 모달 닫기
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
