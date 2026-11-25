package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPDropdownBuilder;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGizmoStyleManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionOverlapPolicyManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.LeverComponent;

/**
 * Category 3: 블록 배치, 3D 그리드 스냅 & 브러시 스컬프팅 정밀 패널 (EditorState 영구 바인딩)
 */
public final class BuildingSettingsPanel implements SettingsCategoryPanel {

    public static final String SEC_SNAP = "snap";
    public static final String SEC_GIZMO = "gizmo";
    public static final String SEC_ENGINE = "engine";

    private String focusedSection;

    public void setFocusedSection(String focusedSection) {
        this.focusedSection = (focusedSection == null || focusedSection.isBlank()) ? null : focusedSection;
    }

    public String getFocusedSection() {
        return focusedSection;
    }

    private String[] getSnapOptions() {
        return new String[] {
            Text.translatable("gui.settings.build.snap.opt1").getString(),
            Text.translatable("gui.settings.build.snap.opt2").getString(),
            Text.translatable("gui.settings.build.snap.opt3").getString(),
            Text.translatable("gui.settings.build.snap.opt4").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        boolean openSnap = focusedSection == null || SEC_SNAP.equals(focusedSection) || SEC_GIZMO.equals(focusedSection);
        boolean openGizmo = focusedSection == null || SEC_GIZMO.equals(focusedSection);
        boolean openEngine = focusedSection == null || SEC_ENGINE.equals(focusedSection);

        // ── 아코디언 섹션 1: 블록 배치 & 3D 그리드 스냅 ──
        AccordionSection accSnap = new AccordionSection(Text.translatable("gui.settings.build.sec.snap").getString(), openSnap);
        FlowLayout bodySnap = accSnap.getBody();

        // 1-3. 3D 그리드 스냅 단위 (콤보박스)
        FlowLayout snapRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        var snapLbl = Components.label(Text.translatable("gui.settings.build.snap.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(snapLbl, Text.translatable("gui.settings.build.snap.tip"));
        snapRow.child(snapLbl);
        var snapCombo = BPDropdownBuilder.buildDropdown(getSnapOptions(), state.selectedGridSnap, idx -> state.selectedGridSnap = idx);
        tooltip(snapCombo, Text.translatable("gui.settings.build.snap.combo_tip"));
        snapRow.child(w(snapCombo));
        bodySnap.child(snapRow);

        panel.child(accSnap.getContainer());

        // (brush radius: on the brush panel, the one place it's set)

        // ── 아코디언 섹션 3: 히스토리 & Undo 백업 한도 ──
        AccordionSection accHistory = new AccordionSection(Text.translatable("gui.settings.build.sec.history").getString(), openGizmo);
        FlowLayout bodyHistory = accHistory.getBody();
        
        FlowLayout ghostRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ghostRow.verticalAlignment(VerticalAlignment.CENTER);
        ghostRow.gap(6);
        var ghostCheck = new LeverComponent(Text.translatable("gui.settings.build.ghost.check"),
            () -> state.ghostPreview, val -> {
                state.ghostPreview = val;
            });
        size(ghostCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(ghostCheck, Text.translatable("gui.settings.build.ghost.tip"));
        ghostRow.child(w(ghostCheck));
        bodyHistory.child(ghostRow);

        FlowLayout gizmoStyleRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        gizmoStyleRow.verticalAlignment(VerticalAlignment.CENTER);
        gizmoStyleRow.gap(6);
        var gizmoLbl = Components.label(Text.translatable("gui.settings.build.gizmo.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(gizmoLbl, Text.translatable("gui.settings.build.gizmo.tip"));
        gizmoStyleRow.child(gizmoLbl);
        var gizmoStyles = EditorState.GizmoRenderStyle.values();
        String[] gizmoLabels = new String[gizmoStyles.length];
        for (int i = 0; i < gizmoStyles.length; i++) gizmoLabels[i] = SelectionGizmoStyleManager.label(gizmoStyles[i]);
        var gizmoChips = BPViewBuilder.liveChips(gizmoLabels, () -> state.gizmoRenderStyle.ordinal(), i -> {
            state.gizmoRenderStyle = gizmoStyles[i];
            SelectionGizmoStyleManager.persist(state.gizmoRenderStyle);
        });
        tooltip(gizmoChips, Text.translatable("gui.settings.build.gizmo.btn_tip"));
        gizmoStyleRow.child(gizmoChips);
        bodyHistory.child(gizmoStyleRow);

        FlowLayout overlapRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        overlapRow.verticalAlignment(VerticalAlignment.CENTER);
        overlapRow.gap(6);
        var overlapLbl = Components.label(Text.translatable("gui.settings.build.overlap.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(overlapLbl, Text.translatable("gui.settings.build.overlap.tip"));
        overlapRow.child(overlapLbl);
        var policies = EditorState.OverlapResolutionPolicy.values();
        String[] policyLabels = new String[policies.length];
        for (int i = 0; i < policies.length; i++) policyLabels[i] = SelectionOverlapPolicyManager.label(policies[i]);
        var policyChips = BPViewBuilder.liveChips(policyLabels, () -> state.overlapResolutionPolicy.ordinal(),
            i -> SelectionOverlapPolicyManager.persist(policies[i]));
        tooltip(policyChips, Text.translatable("gui.settings.build.overlap.btn_tip"));
        overlapRow.child(policyChips);
        bodyHistory.child(overlapRow);

        panel.child(accHistory.getContainer());

        // ── 아코디언 섹션 4:  Core 모듈 엔진 & 성능 예산 (Core Engine & Performance) ──
        AccordionSection accCore = new AccordionSection(Text.translatable("gui.settings.core.sec.engine").getString(), openEngine);
        FlowLayout bodyCore = accCore.getBody();
        // what the core and AI modules read from their config files: applied when the settings close
        var fileNote = Components.label(Text.translatable("gui.settings.file_note")).color(Color.ofArgb(EditorStyle.get(Token.TEXT_MUTED)));
        fileNote.horizontalSizing(Sizing.fill(100));
        bodyCore.child(fileNote);

        // 4-1. 완드 도구 아이템 ID (Wand Item ID)
        FlowLayout wandRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        wandRow.gap(4);
        var wandLbl = Components.label(Text.translatable("gui.settings.core.wand_item.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(wandLbl, Text.translatable("gui.settings.core.wand_item.tip"));
        wandRow.child(wandLbl);
        var wandInput = Components.textBox(Sizing.fill(100), state.wandItemId != null ? state.wandItemId : "minecraft:wooden_axe");
        wandInput.onChanged().subscribe(val -> {
            state.wandItemId = val.trim();
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        size(wandInput, Sizing.fill(100), Sizing.fixed(18));
        wandRow.child(w(wandInput));
        bodyCore.child(wandRow);

        // 4-2. 광선 추적 최대 도달 거리 슬라이더 (Ray Trace Distance: 16 ~ 1024m)
        var raySlider = buildSliderRow(Text.translatable("gui.settings.core.ray_distance.label").getString(), 16, 1024, (int) Math.round(state.rayTraceDistance), "m", v -> {
            state.rayTraceDistance = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(raySlider, Text.translatable("gui.settings.core.ray_distance.tip"));
        bodyCore.child(raySlider);

        // 4-3. 유체(물/용암) 타겟팅 포함 여부 체크박스
        FlowLayout fluidRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        fluidRow.verticalAlignment(VerticalAlignment.CENTER);
        fluidRow.gap(6);
        var fluidCheck = new LeverComponent(Text.translatable("gui.settings.core.include_fluids.check"),
            () -> state.includeFluids, val -> {
                state.includeFluids = val;
                EditorConfigPersistenceManager.syncWithCoreBackend(state);
            });
        size(fluidCheck, Sizing.fill(100), Sizing.fixed(18));
        tooltip(fluidCheck, Text.translatable("gui.settings.core.include_fluids.tip"));
        fluidRow.child(w(fluidCheck));
        bodyCore.child(fluidRow);

        // 4-4. 틱당 연산 시간 예산 슬라이더 (Tick Time Budget: 5 ~ 45ms)
        var tickBudgetSlider = buildSliderRow(Text.translatable("gui.settings.core.tick_budget.label").getString(), 5, 45, state.tickTimeBudgetMs, "ms", v -> {
            state.tickTimeBudgetMs = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(tickBudgetSlider, Text.translatable("gui.settings.core.tick_budget.tip"));
        bodyCore.child(tickBudgetSlider);

        // 4-5. 히스토리 최대 스냅샷 개수 슬라이더 (History Max Size: 5 ~ 100)
        var historySizeSlider = buildSliderRow(Text.translatable("gui.settings.core.history_size.label").getString(), 5, 100, state.historyMaxSize, "", v -> {
            state.historyMaxSize = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(historySizeSlider, Text.translatable("gui.settings.core.history_size.tip"));
        bodyCore.child(historySizeSlider);

        // 4-6. 최대 실행 취소 한도 슬라이더 (Max Undo Count: 5 ~ 100)
        var maxUndoSlider = buildSliderRow(Text.translatable("gui.settings.core.undo_count.label").getString(), 5, 100, state.historyMaxUndoCount, "", v -> {
            state.historyMaxUndoCount = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(maxUndoSlider, Text.translatable("gui.settings.core.undo_count.tip"));
        bodyCore.child(maxUndoSlider);

        // 4-7. 히스토리 저장 모드 (Persistence Mode: 콤보박스)
        FlowLayout persistRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        persistRow.gap(4);
        var persistLbl = Components.label(Text.translatable("gui.settings.core.persistence_mode.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(persistLbl, Text.translatable("gui.settings.core.persistence_mode.tip"));
        persistRow.child(persistLbl);
        String[] persistOptions = {
                Text.translatable("gui.settings.core.persistence.hybrid").getString(),
                Text.translatable("gui.settings.core.persistence.memory").getString(),
                Text.translatable("gui.settings.core.persistence.disk").getString()
        };
        var persistCombo = BPDropdownBuilder.buildDropdown(persistOptions, state.historyPersistenceMode, idx -> {
            state.historyPersistenceMode = idx;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        persistRow.child(w(persistCombo));
        bodyCore.child(persistRow);

        // 4-8. 미확인 레거시 블록 매핑 정책 (Unknown Mapping Policy: 콤보박스)
        FlowLayout policyRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        policyRow.gap(4);
        var policyLbl = Components.label(Text.translatable("gui.settings.core.unknown_policy.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(policyLbl, Text.translatable("gui.settings.core.unknown_policy.tip"));
        policyRow.child(policyLbl);
        String[] policyOptions = {
                Text.translatable("gui.settings.core.unknown_policy.warn").getString(),
                Text.translatable("gui.settings.core.unknown_policy.strict").getString(),
                Text.translatable("gui.settings.core.unknown_policy.silent").getString()
        };
        var policyCombo = BPDropdownBuilder.buildDropdown(policyOptions, state.unknownMappingPolicy, idx -> {
            state.unknownMappingPolicy = idx;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        policyRow.child(w(policyCombo));
        bodyCore.child(policyRow);

        // 4-9. 클립보드 최대 블록 용량 슬라이더 (Clipboard Max Blocks: 10k ~ 1M)
        var clipSlider = buildSliderRow(Text.translatable("gui.settings.core.clipboard_max.label").getString(), 10000, 1000000, state.clipboardMaxBlocks, "", v -> {
            state.clipboardMaxBlocks = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(clipSlider, Text.translatable("gui.settings.core.clipboard_max.tip"));
        bodyCore.child(clipSlider);

        // 4-10. 최대 선택 영역 체적 슬라이더 (Max Selection Volume: 100k ~ 50M)
        var volumeSlider = buildSliderRow(Text.translatable("gui.settings.core.max_volume.label").getString(), 100000, 50000000, state.maxSelectionVolume, "", v -> {
            state.maxSelectionVolume = v;
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        tooltip(volumeSlider, Text.translatable("gui.settings.core.max_volume.tip"));
        bodyCore.child(volumeSlider);

        // 4-11. 미확인 블록 대체 블록 ID 텍스트박스
        FlowLayout fallbackRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        fallbackRow.gap(4);
        var fallbackLbl = Components.label(Text.translatable("gui.settings.core.fallback_id.label")).color(Color.ofArgb(EditorStyle.get(Token.TEXT)));
        tooltip(fallbackLbl, Text.translatable("gui.settings.core.fallback_id.tip"));
        fallbackRow.child(fallbackLbl);
        var fallbackInput = Components.textBox(Sizing.fill(100), state.unknownMappingFallback != null ? state.unknownMappingFallback : "minecraft:air");
        fallbackInput.onChanged().subscribe(val -> {
            state.unknownMappingFallback = val.trim();
            EditorConfigPersistenceManager.syncWithCoreBackend(state);
        });
        size(fallbackInput, Sizing.fill(100), Sizing.fixed(18));
        fallbackRow.child(w(fallbackInput));
        bodyCore.child(fallbackRow);


        panel.child(accCore.getContainer());

        return panel;
    }
}
