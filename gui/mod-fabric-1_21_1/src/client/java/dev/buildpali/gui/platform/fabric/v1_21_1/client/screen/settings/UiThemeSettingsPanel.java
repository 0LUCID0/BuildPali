package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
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

import java.util.ArrayList;
import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Category 1: 2D IDE 패널 + 3D 월드 커스텀 Hex/팔레트 색상 피커 패널
 */
public final class UiThemeSettingsPanel implements SettingsCategoryPanel {

    private final List<ButtonComponent> presetButtons = new ArrayList<>();

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);
        presetButtons.clear();

        EditorState state = EditorState.get();

        // ── 아코디언 섹션 1: 2D IDE GUI 패널 테마 ──
        AccordionSection acc2D = new AccordionSection("2D IDE GUI 패널 테마 & 색상 커스텀", true);
        FlowLayout body2D = acc2D.getBody();

        // 1-1. 테마 프리셋
        var themeLbl = Components.label(Text.literal("• 4대 테마 프리셋 (Theme Preset)")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(themeLbl, Text.literal("BuildPali 전역 2D 테마 배색 프리셋"));
        body2D.child(themeLbl);

        FlowLayout themeRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow1.gap(4);
        themeRow1.child(w(themeBtn("딥 다크", 0, state)));
        themeRow1.child(w(themeBtn("사이버펑크", 1, state)));
        body2D.child(themeRow1);

        FlowLayout themeRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow2.gap(4);
        themeRow2.child(w(themeBtn("미니멀", 2, state)));
        themeRow2.child(w(themeBtn("라이트", 3, state)));
        body2D.child(themeRow2);

        // 1-2. 반투명 유리 슬라이더 (실제 panelGlassOpacity 바인딩)
        int initialOpacity = state.panelGlassOpacity > 0 ? state.panelGlassOpacity : 85;
        var opacitySlider = buildSliderRow("패널 유리 투명도:", 10, 100, initialOpacity, "%", v -> state.panelGlassOpacity = v);
        tooltip(opacitySlider, Text.literal("에디터 창 및 서브패널 배경의 아크릴 투명도 (10% ~ 100%)"));
        body2D.child(opacitySlider);

        // 1-2b. UI 배율 (Axiom globalScale 대응)
        int minPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.MIN * 100);
        int maxPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.MAX * 100);
        int curPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.user() * 100);
        var scaleSlider = buildSliderRow("UI 배율:", minPct, maxPct, curPct, "%", v -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.setUser((float) (v / 100.0));
            if (mainScreen != null) mainScreen.onUiScaleChanged();
        });
        tooltip(scaleSlider, Text.literal("전체 에디터 인터페이스 크기 배율 (75% ~ 150%)"));
        body2D.child(scaleSlider);

        // 1-3. 2D GUI 액센트 색상 커스텀 Hex 피커
        CustomColorPicker guiAccentPicker = new CustomColorPicker("2D UI 하이라이트 Hex 색상", state.uiAccentColor, color -> {
            state.uiAccentColor = color;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(guiAccentPicker.getLayout(), Text.literal("버튼, 선택 탭 테두리 등에 적용되는 포인트 액센트 색상"));
        body2D.child(guiAccentPicker.getLayout());

        panel.child(acc2D.getContainer());

        // ── 아코디언 섹션 2: 3D 월드 뷰포트 오버레이 테마 ──
        AccordionSection acc3D = new AccordionSection("3D 월드 뷰포트 오버레이 색상 커스텀", true);
        FlowLayout body3D = acc3D.getBody();

        // 2-1. 3D 선택 바운딩 박스 색상 피커
        CustomColorPicker boxColorPicker = new CustomColorPicker("3D 선택 영역 바운딩 박스 Hex", state.selectionBoxColor, color -> {
            state.selectionBoxColor = color;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(boxColorPicker.getLayout(), Text.literal("3D 뷰포트에서 블록 영역 선택 시 표시되는 박스 와이어프레임 색상"));
        body3D.child(boxColorPicker.getLayout());

        // 2-2. 3D 가상 청사진 홀로그램 색상 피커
        CustomColorPicker hologramColorPicker = new CustomColorPicker("3D 홀로그램 가상 청사진 Hex", state.hologramColor, color -> {
            state.hologramColor = color;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(hologramColorPicker.getLayout(), Text.literal("스키매틱 붙여넣기 및 브러시 도구의 가상 홀로그램 프리뷰 색상"));
        body3D.child(hologramColorPicker.getLayout());

        var gridLbl = Components.label(Text.literal("• 3D 바닥 그리드 평면: 표시 (Visible Grid)")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(gridLbl, Text.literal("월드 좌표계 Y=0 또는 커스텀 작업 평면 그리드 가이드라인 표시"));
        body3D.child(gridLbl);

        var pivotLbl = Components.label(Text.literal("• 3D 피봇 중심점 스타일: Glowing Sphere")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(pivotLbl, Text.literal("회전 및 변형 작업 시 기준 피봇 중심점 렌더 스타일"));
        body3D.child(pivotLbl);

        panel.child(acc3D.getContainer());

        return panel;
    }

    private ButtonComponent themeBtn(String title, int index, EditorState state) {
        boolean active = state.selectedThemePreset == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            state.selectedThemePreset = index;
            refreshPresetHighlights(state);
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        size(btn, Sizing.fill(50), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        tooltip(btn, Text.literal(title + " 테마 프리셋을 즉시 적용합니다."));
        presetButtons.add(btn);
        return btn;
    }

    private void refreshPresetHighlights(EditorState state) {
        for (int i = 0; i < presetButtons.size(); i++) {
            boolean active = state.selectedThemePreset == i;
            presetButtons.get(i).renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        }
    }
}
