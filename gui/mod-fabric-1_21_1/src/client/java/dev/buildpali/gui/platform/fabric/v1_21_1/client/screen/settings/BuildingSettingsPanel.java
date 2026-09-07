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

    private final String[] MODE_OPTIONS = {
            "표면 조준 (Surface Raycast - 기본)",
            "허공 고정 거리 (Fixed Depth Reach)"
    };

    private final String[] SNAP_OPTIONS = {
            "1 Block (표준 그리드 스냅)",
            "0.5 Block (서브 복셀 하프 그리드)",
            "2 Blocks (더블 그리드 스냅)",
            "4 Blocks (청크 서브 그리드 스냅)"
    };

    private final String[] PATTERN_OPTIONS = {
            "단일 블록 (Single Material)",
            "비율 혼합 (Percentage Random Mix)",
            "노이즈 확산 (Perlin Noise Distribution)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 블록 배치 & 3D 그리드 스냅 ──
        AccordionSection accSnap = new AccordionSection("블록 설치 & 3D 그리드 스냅 규격", true);
        FlowLayout bodySnap = accSnap.getBody();

        // 1-1. 기본 배치 방식 토글 (콤보박스)
        FlowLayout modeRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        modeRow.verticalAlignment(VerticalAlignment.CENTER);
        modeRow.gap(6);
        var modeLbl = Components.label(Text.literal("• 기본 블록 배치 모드: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(modeLbl, Text.literal("블록 배치 기준 위치: 마우스 조준 표면(Raycast) vs 시선 방향 고정 거리(Reach)"));
        modeRow.child(modeLbl);
        var modeCombo = createCombobox(MODE_OPTIONS, state.selectedBuildMode, idx -> state.selectedBuildMode = idx);
        tooltip(modeCombo, Text.literal("허공(공중) 건축 시 '허공 고정 거리' 모드가 편리합니다."));
        modeRow.child(w(modeCombo));
        bodySnap.child(modeRow);

        // 1-2. 고정 설치 거리 슬라이더
        var reachRow = buildSliderRow("허공 고정 설치 Reach 깊이:", 1, 50, (int) Math.round(state.fixedPlaceDistance), "블록", v -> state.fixedPlaceDistance = v);
        tooltip(reachRow, Text.literal("허공 고정 거리 모드에서 플레이어 눈높이로부터 블록이 생성될 거리(1~50블록)"));
        bodySnap.child(reachRow);

        // 1-3. 3D 그리드 스냅 단위 (콤보박스)
        FlowLayout snapRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        snapRow.verticalAlignment(VerticalAlignment.CENTER);
        snapRow.gap(6);
        var snapLbl = Components.label(Text.literal("• 3D 그리드 스냅 단위: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(snapLbl, Text.literal("블록 설치 및 선택 좌표가 스냅되는 최소 격자 단위 (0.5=반블록, 1=기본, 2=짝수)"));
        snapRow.child(snapLbl);
        var snapCombo = createCombobox(SNAP_OPTIONS, state.selectedGridSnap, idx -> state.selectedGridSnap = idx);
        tooltip(snapCombo, Text.literal("정밀 정렬 건축 시 1 블록 스냅을 권장합니다."));
        snapRow.child(w(snapCombo));
        bodySnap.child(snapRow);

        panel.child(accSnap.getContainer());

        // ── 아코디언 섹션 2: 스컬프팅 브러시 & 패턴 채우기 ──
        AccordionSection accBrush = new AccordionSection("스컬프팅 브러시 & 패턴 혼합 모드", true);
        FlowLayout bodyBrush = accBrush.getBody();

        // 2-1. 브러시 반경 크기 슬라이더 (실제 brushRadius 바인딩)
        int initialBrushSize = state.brushRadius > 0 ? state.brushRadius : 5;
        var brushSlider = buildSliderRow("3D 스컬프팅 브러시 반경:", 1, 32, initialBrushSize, "블록", v -> state.brushRadius = v);
        tooltip(brushSlider, Text.literal("지형 조각 및 브러시 도구 사용 시 구형 영향 반경(1~32블록)"));
        bodyBrush.child(brushSlider);

        // 2-2. 패턴 채우기 모드 (콤보박스)
        FlowLayout patternRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        patternRow.verticalAlignment(VerticalAlignment.CENTER);
        patternRow.gap(6);
        var patternLbl = Components.label(Text.literal("• 블록 패턴 혼합 모드: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(patternLbl, Text.literal("블록 배치 및 채우기 시 적용될 재질 패턴 (단일 재질 / 무작위 혼합 / 펄린 노이즈 분포)"));
        patternRow.child(patternLbl);
        var patternCombo = createCombobox(PATTERN_OPTIONS, state.selectedPattern, idx -> state.selectedPattern = idx);
        tooltip(patternCombo, Text.literal("자연스러운 지형에는 노이즈 확산 패턴을 권장합니다."));
        patternRow.child(w(patternCombo));
        bodyBrush.child(patternRow);

        panel.child(accBrush.getContainer());

        // ── 아코디언 섹션 3: 히스토리 & Undo 백업 한도 ──
        AccordionSection accHistory = new AccordionSection("히스토리 & Undo 실행 취소 한도", false);
        FlowLayout bodyHistory = accHistory.getBody();
        var undoLbl = Components.label(Text.literal("• 최대 Undo 실행 취소 단계: 50 단계 (Auto-Backup)")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(undoLbl, Text.literal("메모리 절약을 위해 최근 50개의 트랜잭션이 보관되며, /bp undo 또는 Ctrl+Z로 되돌릴 수 있습니다."));
        bodyHistory.child(undoLbl);
        
        FlowLayout ghostRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        ghostRow.verticalAlignment(VerticalAlignment.CENTER);
        ghostRow.gap(6);
        var ghostCheck = Components.checkbox(Text.literal("실시간 3D 가상 청사진 고스트 미리보기"));
        ghostCheck.checked(state.ghostPreview);
        ghostCheck.onChanged(val -> state.ghostPreview = val);
        tooltip(ghostCheck, Text.literal("블록, 브러시, 클립보드 배치 직전 반투명 가상 블록 오버레이를 월드에 미리 표시합니다."));
        ghostRow.child(w(ghostCheck));
        bodyHistory.child(ghostRow);

        FlowLayout gizmoStyleRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        gizmoStyleRow.verticalAlignment(VerticalAlignment.CENTER);
        gizmoStyleRow.gap(6);
        var gizmoLbl = Components.label(Text.literal("• 기즈모 렌더 스타일: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(gizmoLbl, Text.literal("3D 선택 영역 조작 핸들: 3축 화살표(ARROW) vs 복셀 윤곽선(VOXEL)"));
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
        tooltip(gizmoStyleBtn, Text.literal("클릭하여 화살표/복셀 기즈모 스타일을 전환합니다."));
        gizmoStyleRow.child(w(gizmoStyleBtn));
        bodyHistory.child(gizmoStyleRow);

        FlowLayout overlapRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        overlapRow.verticalAlignment(VerticalAlignment.CENTER);
        overlapRow.gap(6);
        var overlapLbl = Components.label(Text.literal("• 객체 겹침 처리 기본값: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(overlapLbl, Text.literal("기존 블록과 충돌 시 정책: 확인 팝업(ASK), 무조건 허용(ALLOW), 무조건 취소(CANCEL)"));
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
        tooltip(overlapPolicyBtn, Text.literal("클릭하여 겹침 정책을 전환합니다."));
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
