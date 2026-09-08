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
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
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
