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

    private String[] getCamModeOptions() {
        return new String[] {
            Text.translatable("gui.settings.cam.mode.opt1").getString(),
            Text.translatable("gui.settings.cam.mode.opt2").getString(),
            Text.translatable("gui.settings.cam.mode.opt3").getString(),
            Text.translatable("gui.settings.cam.mode.opt4").getString()
        };
    }

    private String[] getPivotOptions() {
        return new String[] {
            Text.translatable("gui.settings.cam.pivot.opt1").getString(),
            Text.translatable("gui.settings.cam.pivot.opt2").getString(),
            Text.translatable("gui.settings.cam.pivot.opt3").getString()
        };
    }

    private String[] getLensOptions() {
        return new String[] {
            Text.translatable("gui.settings.cam.lens.opt1").getString(),
            Text.translatable("gui.settings.cam.lens.opt2").getString(),
            Text.translatable("gui.settings.cam.lens.opt3").getString(),
            Text.translatable("gui.settings.cam.lens.opt4").getString()
        };
    }

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 비행 & 이동 속도 제어 ──
        AccordionSection accFlight = new AccordionSection(Text.translatable("gui.settings.cam.sec.flight").getString(), true);
        FlowLayout bodyFlight = accFlight.getBody();

        // 1-1. 기본 비행 속도 슬라이더
        var flightSpeedRow = buildScaledSliderRow(Text.translatable("gui.settings.cam.flight_speed.label").getString(), 1, 160, (int) Math.round(state.flightSpeed * 10.0), 0.1, 1, Text.translatable("gui.settings.cam.flight_speed.unit").getString(), v -> state.flightSpeed = v / 10.0);
        tooltip(flightSpeedRow, Text.translatable("gui.settings.cam.flight_speed.tip"));
        bodyFlight.child(flightSpeedRow);

        // 1-2. Shift 가속 멀티플라이어 (실제 바인딩)
        var shiftRow = buildScaledSliderRow(Text.translatable("gui.settings.cam.shift_mult.label").getString(), 20, 80, (int) Math.round(state.shiftSpeedMultiplier * 10.0), 0.1, 1, Text.translatable("gui.settings.cam.shift_mult.unit").getString(), v -> state.shiftSpeedMultiplier = v / 10.0);
        tooltip(shiftRow, Text.translatable("gui.settings.cam.shift_mult.tip"));
        bodyFlight.child(shiftRow);

        // 1-3. Noclip 체크박스
        FlowLayout noclipRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        noclipRow.verticalAlignment(VerticalAlignment.CENTER);
        noclipRow.gap(6);
        var noclipCheck = Components.checkbox(Text.translatable("gui.settings.cam.noclip.check"));
        noclipCheck.checked(state.noclipActive);
        noclipCheck.onChanged(val -> state.noclipActive = val);
        tooltip(noclipCheck, Text.translatable("gui.settings.cam.noclip.tip"));
        noclipRow.child(w(noclipCheck));
        bodyFlight.child(noclipRow);

        panel.child(accFlight.getContainer());

        // ── 아코디언 섹션 2: 3D 카메라 시점 & 피봇 알고리즘 ──
        AccordionSection accPivot = new AccordionSection(Text.translatable("gui.settings.cam.sec.pivot").getString(), true);
        FlowLayout bodyPivot = accPivot.getBody();

        // 2-1. 카메라 시점 모드 (콤보박스)
        FlowLayout camRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        camRow.verticalAlignment(VerticalAlignment.CENTER);
        camRow.gap(6);
        var camLbl = Components.label(Text.translatable("gui.settings.cam.mode.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(camLbl, Text.translatable("gui.settings.cam.mode.tip"));
        camRow.child(camLbl);
        var camCombo = createCombobox(getCamModeOptions(), state.selectedCamMode, idx -> state.selectedCamMode = idx);
        tooltip(camCombo, Text.translatable("gui.settings.cam.mode.combo_tip"));
        camRow.child(w(camCombo));
        bodyPivot.child(camRow);

        // 2-2. 3D 피봇 계산 알고리즘 (콤보박스)
        FlowLayout pivotRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        pivotRow.verticalAlignment(VerticalAlignment.CENTER);
        pivotRow.gap(6);
        var pivotLbl = Components.label(Text.translatable("gui.settings.cam.pivot.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(pivotLbl, Text.translatable("gui.settings.cam.pivot.tip"));
        pivotRow.child(pivotLbl);
        var pivotCombo = createCombobox(getPivotOptions(), state.selectedPivotAlgo, idx -> state.selectedPivotAlgo = idx);
        tooltip(pivotCombo, Text.translatable("gui.settings.cam.pivot.combo_tip"));
        pivotRow.child(w(pivotCombo));
        bodyPivot.child(pivotRow);

        // 2-3. 3D 카메라 렌즈 초점 거리 & 원근 조절 (콤보박스)
        FlowLayout lensRow = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        lensRow.verticalAlignment(VerticalAlignment.CENTER);
        lensRow.gap(6);
        var lensLbl = Components.label(Text.translatable("gui.settings.cam.lens.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(lensLbl, Text.translatable("gui.settings.cam.lens.tip"));
        lensRow.child(lensLbl);
        var lensCombo = createCombobox(getLensOptions(), state.selectedLens, idx -> state.selectedLens = idx);
        tooltip(lensCombo, Text.translatable("gui.settings.cam.lens.combo_tip"));
        lensRow.child(w(lensCombo));
        bodyPivot.child(lensRow);

        panel.child(accPivot.getContainer());

        // ── 아코디언 섹션 3: 클리핑 평면 & 렌더링 렌즈 ──
        AccordionSection accClip = new AccordionSection(Text.translatable("gui.settings.cam.sec.clip").getString(), false);
        FlowLayout bodyClip = accClip.getBody();
        var nearLbl = Components.label(Text.translatable("gui.settings.cam.near.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(nearLbl, Text.translatable("gui.settings.cam.near.tip"));
        bodyClip.child(nearLbl);
        var farLbl = Components.label(Text.translatable("gui.settings.cam.far.label")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(farLbl, Text.translatable("gui.settings.cam.far.tip"));
        bodyClip.child(farLbl);
        panel.child(accClip.getContainer());

        return panel;
    }

    private io.wispforest.owo.ui.container.FlowLayout createCombobox(String[] options, int currentIndex, Consumer<Integer> onSelect) {
        return dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildDropdown(options, currentIndex, onSelect);
    }
}
