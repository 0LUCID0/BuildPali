package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.CheckboxComponent;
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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🎥 Category 2: 3D 뷰포트 시점 & 카메라 제어 정밀 설정 패널 (체크박스 UI 적용)
 */
public final class CameraSettingsPanel implements SettingsCategoryPanel {

    private int selectedCamMode = 0; // 0: FREE_CAM, 1: ORBIT, 2: ISOMETRIC, 3: FOCUS
    private int selectedPivotAlgo = 0; // 0: Centroid, 1: Raycast Target, 2: Connected Cluster
    private int selectedLens = 1; // 0: 35mm 광각, 1: 50mm 표준(권장), 2: 85mm 망원, 3: Orthographic 직교
    private boolean noclipActive = true;

    private final String[] CAM_MODE_OPTIONS = {
            "🛸 FREE_CAM (6-DOF 자유 비행 시점)",
            "🔄 ORBIT (3D 피봇 회전 시점)",
            "📐 ISOMETRIC (45도 무한 사시도 시점)",
            "🎯 FOCUS (조준 블록 타겟 주행 시점)"
    };

    private final String[] PIVOT_OPTIONS = {
            "🎯 선택 영역 중심 (Selection Box Centroid)",
            "🧱 조준 블록 타겟 (Target Block Raycast)",
            "🔮 연결 클러스터 (Connected Cluster AABB)"
    };

    private final String[] LENS_OPTIONS = {
            "📷 35mm 광각 (Wide Lens 63.4°)",
            "📷 50mm 표준 (Standard Lens 46.8° 권장)",
            "📷 85mm 망원 (Telephoto Lens 28.6°)",
            "📐 직교 투영 (Orthographic CAD Plane)"
    };

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 🅰️ 아코디언 섹션 1: 비행 & 이동 속도 제어 ──
        AccordionSection accFlight = new AccordionSection("비행 & 자유 이동 속도 감도", true);
        FlowLayout bodyFlight = accFlight.getBody();

        // 1-1. 기본 비행 속도 슬라이더
        FlowLayout speedRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        speedRow.verticalAlignment(VerticalAlignment.CENTER);
        speedRow.child(Components.label(Text.literal("• 자유 비행 기본 속도: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var speedSlider = Components.discreteSlider(Sizing.fixed(130), 1, 160);
        speedSlider.setFromDiscreteValue((int) Math.round(state.flightSpeed * 10.0));
        speedSlider.onChanged().subscribe(v -> state.flightSpeed = v / 10.0);
        speedRow.child((io.wispforest.owo.ui.core.Component) speedSlider);
        bodyFlight.child(speedRow);

        // 1-2. Shift 가속 멀티플라이어
        FlowLayout boostRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        boostRow.verticalAlignment(VerticalAlignment.CENTER);
        boostRow.child(Components.label(Text.literal("• Shift 누름 가속 배율: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var boostSlider = Components.discreteSlider(Sizing.fixed(130), 20, 80);
        boostSlider.setFromDiscreteValue(40);
        boostRow.child((io.wispforest.owo.ui.core.Component) boostSlider);
        bodyFlight.child(boostRow);

        // 1-3. Noclip 체크박스
        FlowLayout noclipRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        noclipRow.verticalAlignment(VerticalAlignment.CENTER);
        noclipRow.gap(6);
        var noclipCheck = Components.checkbox(Text.literal("Noclip 벽통과 자유 비행 활성화"));
        noclipCheck.checked(noclipActive);
        noclipCheck.onChanged(val -> noclipActive = val);
        noclipRow.child((io.wispforest.owo.ui.core.Component) noclipCheck);
        bodyFlight.child(noclipRow);

        panel.child(accFlight.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 3D 카메라 시점 & 피봇 알고리즘 ──
        AccordionSection accPivot = new AccordionSection("3D 카메라 시점 & 피봇 정밀 계산", true);
        FlowLayout bodyPivot = accPivot.getBody();

        // 2-1. 카메라 시점 모드 (콤보박스)
        FlowLayout camRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        camRow.verticalAlignment(VerticalAlignment.CENTER);
        camRow.gap(6);
        camRow.child(Components.label(Text.literal("• 기본 카메라 시점: ")).color(Color.ofArgb(0xFFCCCCCC)));
        camRow.child(w(createCombobox(CAM_MODE_OPTIONS, selectedCamMode, idx -> selectedCamMode = idx)));
        bodyPivot.child(camRow);

        // 2-2. 3D 피봇 계산 알고리즘 (콤보박스)
        FlowLayout pivotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        pivotRow.verticalAlignment(VerticalAlignment.CENTER);
        pivotRow.gap(6);
        pivotRow.child(Components.label(Text.literal("• 3D 피봇 정밀 계산: ")).color(Color.ofArgb(0xFFCCCCCC)));
        pivotRow.child(w(createCombobox(PIVOT_OPTIONS, selectedPivotAlgo, idx -> selectedPivotAlgo = idx)));
        bodyPivot.child(pivotRow);

        // 2-3. 3D 카메라 렌즈 초점 거리 & 원근 조절 (콤보박스)
        FlowLayout lensRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        lensRow.verticalAlignment(VerticalAlignment.CENTER);
        lensRow.gap(6);
        lensRow.child(Components.label(Text.literal("• 3D 렌즈 초점 거리: ")).color(Color.ofArgb(0xFFCCCCCC)));
        lensRow.child(w(createCombobox(LENS_OPTIONS, selectedLens, idx -> selectedLens = idx)));
        bodyPivot.child(lensRow);

        panel.child(accPivot.getContainer());

        // ── 🅲 아코디언 섹션 3: 클리핑 평면 & 렌더링 렌즈 ──
        AccordionSection accClip = new AccordionSection("클리핑 평면 & 렌더링 한도", false);
        FlowLayout bodyClip = accClip.getBody();
        bodyClip.child(Components.label(Text.literal("• 근거리 클리핑 평면 (Near Plane): 0.05m")).color(Color.ofArgb(0xFFCCCCCC)));
        bodyClip.child(Components.label(Text.literal("• 원거리 렌더 버퍼 한도 (Far Plane): 512m")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(accClip.getContainer());

        return panel;
    }

    private ButtonComponent createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        String currentLabel = options[currentIndex] + "  ▼";
        var btn = Components.button(Text.literal(currentLabel), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            int nextIdx = (currentIndex + 1) % options.length;
            onSelect.accept(nextIdx);
            b.setMessage(Text.literal(options[nextIdx] + "  ▼"));
        });
        size(btn, Sizing.fixed(200), Sizing.fixed(20));
        btn.renderer(ButtonComponent.Renderer.flat(0xFF222226, 0xFF3D3D42, 0xFF141416));
        return btn;
    }
}
