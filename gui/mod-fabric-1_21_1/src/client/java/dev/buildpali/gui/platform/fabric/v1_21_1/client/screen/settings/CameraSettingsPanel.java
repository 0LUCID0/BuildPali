package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildScaledSliderRow;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
 * Category 2: 3D 뷰포트 시점 & 카메라 제어 정밀 설정 패널 (EditorState 영구 바인딩)
 */
public final class CameraSettingsPanel implements SettingsCategoryPanel {

    private final String[] CAM_MODE_OPTIONS = {
            "FREE_CAM (6-DOF 자유 비행 시점)",
            "ORBIT (3D 피봇 회전 시점)",
            "ISOMETRIC (45도 무한 사시도 시점)",
            "FOCUS (조준 블록 타겟 주행 시점)"
    };

    private final String[] PIVOT_OPTIONS = {
            "선택 영역 중심 (Selection Box Centroid)",
            "조준 블록 타겟 (Target Block Raycast)",
            "연결 클러스터 (Connected Cluster AABB)"
    };

    private final String[] LENS_OPTIONS = {
            "35mm 광각 (Wide Lens 63.4°)",
            "50mm 표준 (Standard Lens 46.8° 권장)",
            "85mm 망원 (Telephoto Lens 28.6°)",
            "직교 투영 (Orthographic CAD Plane)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 비행 & 이동 속도 제어 ──
        AccordionSection accFlight = new AccordionSection("비행 & 자유 이동 속도 감도", true);
        FlowLayout bodyFlight = accFlight.getBody();

        // 1-1. 기본 비행 속도 슬라이더
        var flightSpeedRow = buildScaledSliderRow("자유 비행 기본 속도:", 1, 160, (int) Math.round(state.flightSpeed * 10.0), 0.1, 1, "블록/s", v -> state.flightSpeed = v / 10.0);
        tooltip(flightSpeedRow, Text.literal("에디터 내 자유 비행 이동 기본 속도 (0.1~16.0 블록/초)"));
        bodyFlight.child(flightSpeedRow);

        // 1-2. Shift 가속 멀티플라이어 (실제 바인딩)
        var shiftRow = buildScaledSliderRow("Shift 누름 가속 배율:", 20, 80, (int) Math.round(state.shiftSpeedMultiplier * 10.0), 0.1, 1, "배", v -> state.shiftSpeedMultiplier = v / 10.0);
        tooltip(shiftRow, Text.literal("Shift 키를 누른 상태로 비행 이동할 때의 속도 가속 배율 (2.0~8.0배)"));
        bodyFlight.child(shiftRow);

        // 1-3. Noclip 체크박스
        FlowLayout noclipRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        noclipRow.verticalAlignment(VerticalAlignment.CENTER);
        noclipRow.gap(6);
        var noclipCheck = Components.checkbox(Text.literal("Noclip 벽통과 자유 비행 활성화"));
        noclipCheck.checked(state.noclipActive);
        noclipCheck.onChanged(val -> state.noclipActive = val);
        tooltip(noclipCheck, Text.literal("블록 충돌을 무시하고 벽 및 지형을 관통하여 자유롭게 비행할 수 있습니다."));
        noclipRow.child(w(noclipCheck));
        bodyFlight.child(noclipRow);

        panel.child(accFlight.getContainer());

        // ── 아코디언 섹션 2: 3D 카메라 시점 & 피봇 알고리즘 ──
        AccordionSection accPivot = new AccordionSection("3D 카메라 시점 & 피봇 정밀 계산", true);
        FlowLayout bodyPivot = accPivot.getBody();

        // 2-1. 카메라 시점 모드 (콤보박스)
        FlowLayout camRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        camRow.verticalAlignment(VerticalAlignment.CENTER);
        camRow.gap(6);
        var camLbl = Components.label(Text.literal("• 기본 카메라 시점: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(camLbl, Text.literal("에디터 진입 시 카메라 제어 모드 (6-DOF 자유 시점, 궤도 회전 시점 등)"));
        camRow.child(camLbl);
        var camCombo = createCombobox(CAM_MODE_OPTIONS, state.selectedCamMode, idx -> state.selectedCamMode = idx);
        tooltip(camCombo, Text.literal("자유 비행(FREE_CAM)은 WASD와 마우스로 공간을 유영하는 모드입니다."));
        camRow.child(w(camCombo));
        bodyPivot.child(camRow);

        // 2-2. 3D 피봇 계산 알고리즘 (콤보박스)
        FlowLayout pivotRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        pivotRow.verticalAlignment(VerticalAlignment.CENTER);
        pivotRow.gap(6);
        var pivotLbl = Components.label(Text.literal("• 3D 피봇 정밀 계산: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(pivotLbl, Text.literal("오르빗(궤도 회전) 모드에서 카메라 회전 중심점 계산 기준 (바운딩박스 중심, 시선 충돌면 등)"));
        pivotRow.child(pivotLbl);
        var pivotCombo = createCombobox(PIVOT_OPTIONS, state.selectedPivotAlgo, idx -> state.selectedPivotAlgo = idx);
        tooltip(pivotCombo, Text.literal("선택 영역이 있을 때는 바운딩 박스 중심(Selection AABB)이 가장 자연스럽습니다."));
        pivotRow.child(w(pivotCombo));
        bodyPivot.child(pivotRow);

        // 2-3. 3D 카메라 렌즈 초점 거리 & 원근 조절 (콤보박스)
        FlowLayout lensRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        lensRow.verticalAlignment(VerticalAlignment.CENTER);
        lensRow.gap(6);
        var lensLbl = Components.label(Text.literal("• 3D 렌즈 초점 거리: ")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(lensLbl, Text.literal("3D 뷰포트 시야각(FOV) 및 카메라 왜곡 비율 (광각 / 표준 / 망원)"));
        lensRow.child(lensLbl);
        var lensCombo = createCombobox(LENS_OPTIONS, state.selectedLens, idx -> state.selectedLens = idx);
        tooltip(lensCombo, Text.literal("건축물 전경을 넓게 볼 때는 24mm 광각, 디테일 관찰에는 50mm 표준을 권장합니다."));
        lensRow.child(w(lensCombo));
        bodyPivot.child(lensRow);

        panel.child(accPivot.getContainer());

        // ── 아코디언 섹션 3: 클리핑 평면 & 렌더링 렌즈 ──
        AccordionSection accClip = new AccordionSection("클리핑 평면 & 렌더링 한도", false);
        FlowLayout bodyClip = accClip.getBody();
        var nearLbl = Components.label(Text.literal("• 근거리 클리핑 평면 (Near Plane): 0.05m")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(nearLbl, Text.literal("카메라에 너무 가까운 복셀이 화면을 가리지 않도록 잘라내는 최소 거리입니다."));
        bodyClip.child(nearLbl);
        var farLbl = Components.label(Text.literal("• 원거리 렌더 버퍼 한도 (Far Plane): 512m")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(farLbl, Text.literal("3D 기즈모 및 고스트 오버레이가 렌더링되는 최대 시야 거리입니다."));
        bodyClip.child(farLbl);
        panel.child(accClip.getContainer());

        return panel;
    }

    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
