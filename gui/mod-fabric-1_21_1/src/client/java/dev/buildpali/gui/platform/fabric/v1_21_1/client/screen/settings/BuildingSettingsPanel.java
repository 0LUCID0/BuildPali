package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoStyleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Category 3: 블록 배치, 3D 그리드 스냅 & 브러시 스컬프팅 정밀 패널 (EditorState 영구 바인딩)
 */
public final class BuildingSettingsPanel implements SettingsCategoryPanel {

    private String[] getModeOptions() {
        return new String[] {
            Text.translatable("gui.settings.build.mode.opt1").getString(),
            Text.translatable("gui.settings.build.mode.opt2").getString()
        };
    }

    private String[] getSnapOptions() {
        return new String[] {
            Text.translatable("gui.settings.build.snap.opt1").getString(),
            Text.translatable("gui.settings.build.snap.opt2").getString(),
            Text.translatable("gui.settings.build.snap.opt3").getString(),
            Text.translatable("gui.settings.build.snap.opt4").getString()
        };
    }

    private String[] getPatternOptions() {
        return new String[] {
            Text.translatable("gui.settings.build.pattern.opt1").getString(),
            Text.translatable("gui.settings.build.pattern.opt2").getString(),
            Text.translatable("gui.settings.build.pattern.opt3").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 블록 배치 & 3D 그리드 스냅 ──
        AccordionSection accSnap = new AccordionSection(Text.translatable("gui.settings.build.sec.snap").getString(), true);
        FlowLayout bodySnap = accSnap.getBody();

        // 1-1. 기본 배치 방식 토글 (콤보박스)
        FlowLayout modeRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
        modeRow.gap(6);
        var modeLbl = Components.label(Text.translatable("gui.settings.build.mode.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(modeLbl, Text.translatable("gui.settings.build.mode.tip"));
        modeRow.child(modeLbl);
        var modeCombo = createCombobox(getModeOptions(), state.selectedBuildMode, idx -> state.selectedBuildMode = idx);
        tooltip(modeCombo, Text.translatable("gui.settings.build.mode.combo_tip"));
        modeRow.child(w(modeCombo));
        bodySnap.child(modeRow);

        // 1-2. 고정 설치 거리 슬라이더
        var reachRow = buildSliderRow(Text.translatable("gui.settings.build.reach.label").getString(), 1, 50, (int) Math.round(state.fixedPlaceDistance), Text.translatable("gui.settings.build.reach.unit").getString(), v -> state.fixedPlaceDistance = v);
        tooltip(reachRow, Text.translatable("gui.settings.build.reach.tip"));
        bodySnap.child(reachRow);

        // 1-3. 3D 그리드 스냅 단위 (콤보박스)
        FlowLayout snapRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        var snapLbl = Components.label(Text.translatable("gui.settings.build.snap.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(snapLbl, Text.translatable("gui.settings.build.snap.tip"));
        snapRow.child(snapLbl);
        var snapCombo = createCombobox(getSnapOptions(), state.selectedGridSnap, idx -> state.selectedGridSnap = idx);
        tooltip(snapCombo, Text.translatable("gui.settings.build.snap.combo_tip"));
        snapRow.child(w(snapCombo));
        bodySnap.child(snapRow);

        panel.child(accSnap.getContainer());

        // ── 아코디언 섹션 2: 스컬프팅 브러시 & 패턴 채우기 ──
        AccordionSection accBrush = new AccordionSection(Text.translatable("gui.settings.build.sec.brush").getString(), true);
        FlowLayout bodyBrush = accBrush.getBody();

        // 2-1. 브러시 반경 크기 슬라이더 (실제 brushRadius 바인딩)
        int initialBrushSize = state.brushRadius > 0 ? state.brushRadius : 5;
        var brushSlider = buildSliderRow(Text.translatable("gui.settings.build.brush_radius.label").getString(), 1, 32, initialBrushSize, Text.translatable("gui.settings.build.reach.unit").getString(), v -> state.brushRadius = v);
        tooltip(brushSlider, Text.translatable("gui.settings.build.brush_radius.tip"));
        bodyBrush.child(brushSlider);

        // 2-2. 패턴 채우기 모드 (콤보박스)
        FlowLayout patternRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        patternRow.verticalAlignment(VerticalAlignment.CENTER);
        patternRow.gap(6);
        var patternLbl = Components.label(Text.translatable("gui.settings.build.pattern.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(patternLbl, Text.translatable("gui.settings.build.pattern.tip"));
        patternRow.child(patternLbl);
        var patternCombo = createCombobox(getPatternOptions(), state.selectedPattern, idx -> state.selectedPattern = idx);
        tooltip(patternCombo, Text.translatable("gui.settings.build.pattern.combo_tip"));
        patternRow.child(w(patternCombo));
        bodyBrush.child(patternRow);

        panel.child(accBrush.getContainer());

        // ── 아코디언 섹션 3: 히스토리 & Undo 백업 한도 ──
        AccordionSection accHistory = new AccordionSection(Text.translatable("gui.settings.build.sec.history").getString(), false);
        FlowLayout bodyHistory = accHistory.getBody();
        var undoLbl = Components.label(Text.translatable("gui.settings.build.undo.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(undoLbl, Text.translatable("gui.settings.build.undo.tip"));
        bodyHistory.child(undoLbl);
        
        FlowLayout ghostRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ghostRow.verticalAlignment(VerticalAlignment.CENTER);
        ghostRow.gap(6);
        var ghostCheck = Components.checkbox(Text.translatable("gui.settings.build.ghost.check"));
        ghostCheck.checked(state.ghostPreview);
        ghostCheck.onChanged(val -> state.ghostPreview = val);
        tooltip(ghostCheck, Text.translatable("gui.settings.build.ghost.tip"));
        ghostRow.child(w(ghostCheck));
        bodyHistory.child(ghostRow);

        FlowLayout gizmoStyleRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        gizmoStyleRow.verticalAlignment(VerticalAlignment.CENTER);
        gizmoStyleRow.gap(6);
        var gizmoLbl = Components.label(Text.translatable("gui.settings.build.gizmo.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(gizmoLbl, Text.translatable("gui.settings.build.gizmo.tip"));
        gizmoStyleRow.child(gizmoLbl);
        var gizmoStyleBtn = Components.button(
                Text.literal(gizmoStyleLabel(state.gizmoRenderStyle)),
                b -> {
                    state.gizmoRenderStyle = SelectionGizmoStyleManager.next(state.gizmoRenderStyle);
                    SelectionGizmoStyleManager.persist(state.gizmoRenderStyle);
                    b.setMessage(Text.literal(gizmoStyleLabel(state.gizmoRenderStyle)));
                }
        );
        size(gizmoStyleBtn, Sizing.fill(100), Sizing.fixed(20));
        gizmoStyleBtn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        tooltip(gizmoStyleBtn, Text.translatable("gui.settings.build.gizmo.btn_tip"));
        gizmoStyleRow.child(w(gizmoStyleBtn));
        bodyHistory.child(gizmoStyleRow);

        FlowLayout overlapRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        overlapRow.verticalAlignment(VerticalAlignment.CENTER);
        overlapRow.gap(6);
        var overlapLbl = Components.label(Text.translatable("gui.settings.build.overlap.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(overlapLbl, Text.translatable("gui.settings.build.overlap.tip"));
        overlapRow.child(overlapLbl);
        var overlapPolicyBtn = Components.button(
                Text.literal(policyLabel(state.overlapResolutionPolicy)),
                b -> {
                    state.overlapResolutionPolicy = SelectionOverlapPolicyManager.next(state.overlapResolutionPolicy);
                    SelectionOverlapPolicyManager.persist(state.overlapResolutionPolicy);
                    b.setMessage(Text.literal(policyLabel(state.overlapResolutionPolicy)));
                }
        );
        size(overlapPolicyBtn, Sizing.fill(100), Sizing.fixed(20));
        overlapPolicyBtn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        tooltip(overlapPolicyBtn, Text.translatable("gui.settings.build.overlap.btn_tip"));
        overlapRow.child(w(overlapPolicyBtn));
        bodyHistory.child(overlapRow);

        panel.child(accHistory.getContainer());

        // ── 아코디언 섹션 4: 🧩 Core 모듈 엔진 & 성능 예산 (Core Engine & Performance) ──
        AccordionSection accCore = new AccordionSection(Text.translatable("gui.settings.core.sec.engine").getString(), true);
        FlowLayout bodyCore = accCore.getBody();

        // 4-1. 완드 도구 아이템 ID (Wand Item ID)
        FlowLayout wandRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        wandRow.gap(4);
        var wandLbl = Components.label(Text.translatable("gui.settings.core.wand_item.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(wandLbl, Text.translatable("gui.settings.core.wand_item.tip"));
        wandRow.child(wandLbl);
        var wandInput = Components.textBox(Sizing.fill(100), state.wandItemId != null ? state.wandItemId : "minecraft:wooden_axe");
        wandInput.onChanged().subscribe(val -> {
            state.wandItemId = val.trim();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        size(wandInput, Sizing.fill(100), Sizing.fixed(18));
        wandRow.child(w(wandInput));
        bodyCore.child(wandRow);

        // 4-2. 광선 추적 최대 도달 거리 슬라이더 (Ray Trace Distance: 16 ~ 1024m)
        var raySlider = buildSliderRow(Text.translatable("gui.settings.core.ray_distance.label").getString(), 16, 1024, (int) Math.round(state.rayTraceDistance), "m", v -> {
            state.rayTraceDistance = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(raySlider, Text.translatable("gui.settings.core.ray_distance.tip"));
        bodyCore.child(raySlider);

        // 4-3. 유체(물/용암) 타겟팅 포함 여부 체크박스
        FlowLayout fluidRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fluidRow.verticalAlignment(VerticalAlignment.CENTER);
        fluidRow.gap(6);
        var fluidCheck = Components.checkbox(Text.translatable("gui.settings.core.include_fluids.check"));
        fluidCheck.checked(state.includeFluids);
        fluidCheck.onChanged(val -> {
            state.includeFluids = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(fluidCheck, Text.translatable("gui.settings.core.include_fluids.tip"));
        fluidRow.child(w(fluidCheck));
        bodyCore.child(fluidRow);

        // 4-4. 틱당 연산 시간 예산 슬라이더 (Tick Time Budget: 5 ~ 45ms)
        var tickBudgetSlider = buildSliderRow(Text.translatable("gui.settings.core.tick_budget.label").getString(), 5, 45, state.tickTimeBudgetMs, "ms", v -> {
            state.tickTimeBudgetMs = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(tickBudgetSlider, Text.translatable("gui.settings.core.tick_budget.tip"));
        bodyCore.child(tickBudgetSlider);

        // 4-5. 히스토리 최대 스냅샷 개수 슬라이더 (History Max Size: 5 ~ 100)
        var historySizeSlider = buildSliderRow(Text.translatable("gui.settings.core.history_size.label").getString(), 5, 100, state.historyMaxSize, "", v -> {
            state.historyMaxSize = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(historySizeSlider, Text.translatable("gui.settings.core.history_size.tip"));
        bodyCore.child(historySizeSlider);

        // 4-6. 최대 실행 취소 한도 슬라이더 (Max Undo Count: 5 ~ 100)
        var maxUndoSlider = buildSliderRow(Text.translatable("gui.settings.core.undo_count.label").getString(), 5, 100, state.historyMaxUndoCount, "", v -> {
            state.historyMaxUndoCount = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(maxUndoSlider, Text.translatable("gui.settings.core.undo_count.tip"));
        bodyCore.child(maxUndoSlider);

        // 4-7. 히스토리 저장 모드 (Persistence Mode: 콤보박스)
        FlowLayout persistRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        persistRow.gap(4);
        var persistLbl = Components.label(Text.translatable("gui.settings.core.persistence_mode.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(persistLbl, Text.translatable("gui.settings.core.persistence_mode.tip"));
        persistRow.child(persistLbl);
        String[] persistOptions = {
                Text.translatable("gui.settings.core.persistence.hybrid").getString(),
                Text.translatable("gui.settings.core.persistence.memory").getString(),
                Text.translatable("gui.settings.core.persistence.disk").getString()
        };
        var persistCombo = createCombobox(persistOptions, state.historyPersistenceMode, idx -> {
            state.historyPersistenceMode = idx;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        persistRow.child(w(persistCombo));
        bodyCore.child(persistRow);

        // 4-8. 미확인 레거시 블록 매핑 정책 (Unknown Mapping Policy: 콤보박스)
        FlowLayout policyRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        policyRow.gap(4);
        var policyLbl = Components.label(Text.translatable("gui.settings.core.unknown_policy.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(policyLbl, Text.translatable("gui.settings.core.unknown_policy.tip"));
        policyRow.child(policyLbl);
        String[] policyOptions = {
                Text.translatable("gui.settings.core.unknown_policy.warn").getString(),
                Text.translatable("gui.settings.core.unknown_policy.strict").getString(),
                Text.translatable("gui.settings.core.unknown_policy.silent").getString()
        };
        var policyCombo = createCombobox(policyOptions, state.unknownMappingPolicy, idx -> {
            state.unknownMappingPolicy = idx;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        policyRow.child(w(policyCombo));
        bodyCore.child(policyRow);

        // 4-9. 클립보드 최대 블록 용량 슬라이더 (Clipboard Max Blocks: 10k ~ 1M)
        var clipSlider = buildSliderRow(Text.translatable("gui.settings.core.clipboard_max.label").getString(), 10000, 1000000, state.clipboardMaxBlocks, "", v -> {
            state.clipboardMaxBlocks = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(clipSlider, Text.translatable("gui.settings.core.clipboard_max.tip"));
        bodyCore.child(clipSlider);

        // 4-10. 최대 선택 영역 체적 슬라이더 (Max Selection Volume: 100k ~ 50M)
        var volumeSlider = buildSliderRow(Text.translatable("gui.settings.core.max_volume.label").getString(), 100000, 50000000, state.maxSelectionVolume, "", v -> {
            state.maxSelectionVolume = v;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(volumeSlider, Text.translatable("gui.settings.core.max_volume.tip"));
        bodyCore.child(volumeSlider);

        // 4-11. 미확인 블록 대체 블록 ID 텍스트박스
        FlowLayout fallbackRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fallbackRow.gap(4);
        var fallbackLbl = Components.label(Text.translatable("gui.settings.core.fallback_id.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(fallbackLbl, Text.translatable("gui.settings.core.fallback_id.tip"));
        fallbackRow.child(fallbackLbl);
        var fallbackInput = Components.textBox(Sizing.fill(100), state.unknownMappingFallback != null ? state.unknownMappingFallback : "minecraft:air");
        fallbackInput.onChanged().subscribe(val -> {
            state.unknownMappingFallback = val.trim();
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        size(fallbackInput, Sizing.fill(100), Sizing.fixed(18));
        fallbackRow.child(w(fallbackInput));
        bodyCore.child(fallbackRow);

        // 4-12 ~ 4-14. 작업 피드백 체크박스 그룹
        FlowLayout progRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        progRow.verticalAlignment(VerticalAlignment.CENTER);
        progRow.gap(6);
        var progCheck = Components.checkbox(Text.translatable("gui.settings.core.progress_bar.check"));
        progCheck.checked(state.showProgressBar);
        progCheck.onChanged(val -> {
            state.showProgressBar = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(progCheck, Text.translatable("gui.settings.core.progress_bar.tip"));
        progRow.child(w(progCheck));
        bodyCore.child(progRow);

        FlowLayout actionRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        actionRow.verticalAlignment(VerticalAlignment.CENTER);
        actionRow.gap(6);
        var actionCheck = Components.checkbox(Text.translatable("gui.settings.core.actionbar.check"));
        actionCheck.checked(state.showActionBarProgress);
        actionCheck.onChanged(val -> {
            state.showActionBarProgress = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(actionCheck, Text.translatable("gui.settings.core.actionbar.tip"));
        actionRow.child(w(actionCheck));
        bodyCore.child(actionRow);

        FlowLayout soundRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        soundRow.verticalAlignment(VerticalAlignment.CENTER);
        soundRow.gap(6);
        var soundCheck = Components.checkbox(Text.translatable("gui.settings.core.sound.check"));
        soundCheck.checked(state.playSoundOnComplete);
        soundCheck.onChanged(val -> {
            state.playSoundOnComplete = val;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(soundCheck, Text.translatable("gui.settings.core.sound.tip"));
        soundRow.child(w(soundCheck));
        bodyCore.child(soundRow);

        panel.child(accCore.getContainer());

        return panel;
    }

    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }

    private static String policyLabel(EditorState.OverlapResolutionPolicy policy) {
        return SelectionOverlapPolicyManager.label(policy) + "  ▼";
    }

    private static String gizmoStyleLabel(EditorState.GizmoRenderStyle style) {
        return SelectionGizmoStyleManager.label(style) + "  ▼";
    }
}
