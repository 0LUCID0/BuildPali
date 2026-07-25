package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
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

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🎥 Category 2: 3D 뷰포트 시점 & 카메라 제어 정밀 설정 패널 (아코디언 구조)
 */
public final class CameraSettingsPanel implements SettingsCategoryPanel {

    private int selectedCamMode = 0; // 0: FREE_CAM, 1: ORBIT, 2: ISOMETRIC, 3: FOCUS
    private int selectedPivotAlgo = 0; // 0: Centroid, 1: Raycast Target, 2: Connected Cluster
    private int selectedLens = 1; // 0: 35mm, 1: 50mm, 2: 85mm, 3: Orthographic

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

        // 1-3. Noclip 토글
        bodyFlight.child(Components.label(Text.literal("• Noclip 벽통과 자유 비행: 활성화 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));

        panel.child(accFlight.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 3D 카메라 시점 & 피봇 알고리즘 ──
        AccordionSection accPivot = new AccordionSection("3D 카메라 시점 & 피봇 정밀 계산", true);
        FlowLayout bodyPivot = accPivot.getBody();

        // 2-1. 카메라 시점 모드 버튼
        bodyPivot.child(Components.label(Text.literal("• 기본 카메라 시점 모드 (Camera Mode)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout camModeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        camModeRow.gap(4);
        camModeRow.child(w(camBtn("🛸 FREE_CAM", 0)));
        camModeRow.child(w(camBtn("🔄 ORBIT", 1)));
        camModeRow.child(w(camBtn("📐 ISOMETRIC", 2)));
        camModeRow.child(w(camBtn("🎯 FOCUS", 3)));
        bodyPivot.child(camModeRow);

        // 2-2. 3D 피봇 계산 알고리즘
        bodyPivot.child(Components.label(Text.literal("• 3D 피봇 정밀 계산 알고리즘 (Pivot Calculation)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout pivotRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        pivotRow.gap(4);
        pivotRow.child(w(pivotBtn("선택 영역 중심", 0)));
        pivotRow.child(w(pivotBtn("조준 블록 타겟", 1)));
        pivotRow.child(w(pivotBtn("연결 클러스터", 2)));
        bodyPivot.child(pivotRow);

        // 2-3. 3D 카메라 렌즈 초점 거리 & 원근 조절 (Focal Length / Perspective)
        bodyPivot.child(Components.label(Text.literal("• 3D 뷰포트 렌즈 초점 거리 (Lens Focal Length)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout lensRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        lensRow.gap(4);
        lensRow.child(w(lensBtn("📷 35mm 광각", 0)));
        lensRow.child(w(lensBtn("📷 50mm 표준 (권장)", 1)));
        lensRow.child(w(lensBtn("📷 85mm 망원", 2)));
        lensRow.child(w(lensBtn("📐 직교 (Ortho)", 3)));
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

    private ButtonComponent camBtn(String title, int index) {
        boolean active = selectedCamMode == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedCamMode = index;
        });
        size(btn, Sizing.fixed(75), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }

    private ButtonComponent pivotBtn(String title, int index) {
        boolean active = selectedPivotAlgo == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedPivotAlgo = index;
        });
        return btn;
    }

    private ButtonComponent lensBtn(String title, int index) {
        boolean active = selectedLens == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedLens = index;
        });
        size(btn, Sizing.fixed(80), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFFFFAA00 : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }
}
