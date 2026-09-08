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
        AccordionSection acc2D = new AccordionSection(Text.translatable("gui.settings.theme.sec.gui").getString(), true);
        FlowLayout body2D = acc2D.getBody();

        // 1-1. 테마 프리셋
        var themeLbl = Components.label(Text.translatable("gui.settings.theme.presets.label")).color(Color.ofArgb(0xFFCCCCCC));
        tooltip(themeLbl, Text.translatable("gui.settings.theme.presets.tip"));
        body2D.child(themeLbl);

        FlowLayout themeRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow1.gap(4);
        themeRow1.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.dark").getString(), 0, state)));
        themeRow1.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.cyber").getString(), 1, state)));
        body2D.child(themeRow1);

        FlowLayout themeRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow2.gap(4);
        themeRow2.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.minimal").getString(), 2, state)));
        themeRow2.child(w(themeBtn(Text.translatable("gui.settings.theme.preset.light").getString(), 3, state)));
        body2D.child(themeRow2);

        // 1-2. 반투명 유리 슬라이더 (실제 panelGlassOpacity 바인딩)
        int initialOpacity = state.panelGlassOpacity > 0 ? state.panelGlassOpacity : 85;
        var opacitySlider = buildSliderRow(Text.translatable("gui.settings.theme.opacity.label").getString(), 10, 100, initialOpacity, Text.translatable("gui.settings.theme.opacity.unit").getString(), v -> state.panelGlassOpacity = v);
        tooltip(opacitySlider, Text.translatable("gui.settings.theme.opacity.tip"));
        body2D.child(opacitySlider);

        // 1-2b. UI 배율 (Axiom globalScale 대응)
        int minPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.MIN * 100);
        int maxPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.MAX * 100);
        int curPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.user() * 100);
        var scaleSlider = buildSliderRow(Text.translatable("gui.settings.theme.scale.label").getString(), minPct, maxPct, curPct, Text.translatable("gui.settings.theme.scale.unit").getString(), v -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.setUser((float) (v / 100.0));
            if (mainScreen != null) mainScreen.onUiScaleChanged();
        });
        tooltip(scaleSlider, Text.translatable("gui.settings.theme.scale.tip"));
        body2D.child(scaleSlider);

        // 1-3. 2D GUI 액센트 색상 커스텀 Hex 피커
        CustomColorPicker guiAccentPicker = new CustomColorPicker(Text.translatable("gui.settings.theme.accent.label").getString(), state.uiAccentColor, color -> {
            state.uiAccentColor = color;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(guiAccentPicker.getLayout(), Text.translatable("gui.settings.theme.accent.tip"));
        body2D.child(guiAccentPicker.getLayout());

        panel.child(acc2D.getContainer());

        // ── 아코디언 섹션 2: 3D 월드 뷰포트 오버레이 테마 ──
        AccordionSection acc3D = new AccordionSection(Text.translatable("gui.settings.theme.sec.world").getString(), true);
        FlowLayout body3D = acc3D.getBody();

        // 2-1. 3D 선택 바운딩 박스 색상 피커
        CustomColorPicker boxColorPicker = new CustomColorPicker(Text.translatable("gui.settings.theme.selbox.label").getString(), state.selectionBoxColor, color -> {
            state.selectionBoxColor = color;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(boxColorPicker.getLayout(), Text.translatable("gui.settings.theme.selbox.tip"));
        body3D.child(boxColorPicker.getLayout());

        // 2-2. 3D 가상 청사진 홀로그램 색상 피커
        CustomColorPicker hologramColorPicker = new CustomColorPicker(Text.translatable("gui.settings.theme.holo.label").getString(), state.hologramColor, color -> {
            state.hologramColor = color;
            dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager.autoSaveSettings();
        });
        tooltip(hologramColorPicker.getLayout(), Text.translatable("gui.settings.theme.holo.tip"));
        body3D.child(hologramColorPicker.getLayout());

        var gridLbl = Components.label(Text.translatable("gui.settings.theme.grid.label")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(gridLbl, Text.translatable("gui.settings.theme.grid.tip"));
        body3D.child(gridLbl);

        var pivotLbl = Components.label(Text.translatable("gui.settings.theme.pivot.label")).color(Color.ofArgb(0xFFAAAAAA));
        tooltip(pivotLbl, Text.translatable("gui.settings.theme.pivot.tip"));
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
        tooltip(btn, Text.translatable("gui.settings.theme.preset.tip", title));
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
