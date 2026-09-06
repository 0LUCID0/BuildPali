package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.buildSliderRow;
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
 * Category 1: 2D IDE 패널 + 3D 월드 커스텀 Hex/팔레트 색상 피커 패널
 */
public final class UiThemeSettingsPanel implements SettingsCategoryPanel {

    private int selectedPreset = 0; // 0: Deep Dark, 1: Cyberpunk, 2: Slate, 3: Light

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 아코디언 섹션 1: 2D IDE GUI 패널 테마 ──
        AccordionSection acc2D = new AccordionSection("2D IDE GUI 패널 테마 & 색상 커스텀", true);
        FlowLayout body2D = acc2D.getBody();

        // 1-1. 테마 프리셋
        body2D.child(Components.label(Text.literal("• 4대 테마 프리셋 (Theme Preset)")).color(Color.ofArgb(0xFFCCCCCC)));
        // 좁은 화면 오버플로 방지: 테마 프리셋 4버튼을 2x2 그리드로 배치.
        FlowLayout themeRow1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow1.gap(4);
        themeRow1.child(w(themeBtn("딥 다크", 0)));
        themeRow1.child(w(themeBtn("사이버펑크", 1)));
        body2D.child(themeRow1);
        FlowLayout themeRow2 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow2.gap(4);
        themeRow2.child(w(themeBtn("미니멀", 2)));
        themeRow2.child(w(themeBtn("라이트", 3)));
        body2D.child(themeRow2);

        // 1-2. 반투명 유리 슬라이더
        body2D.child(buildSliderRow("패널 유리 투명도:", 10, 100, 50, "%", v -> {}));

        // 1-2b. UI 배율 (Axiom globalScale 대응) — 패널/헤더 폭을 라이브로 스케일링
        int minPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.MIN * 100);
        int maxPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.MAX * 100);
        int curPct = Math.round(dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.user() * 100);
        body2D.child(buildSliderRow("UI 배율:", minPct, maxPct, curPct, "%", v -> {
            dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale.setUser((float) (v / 100.0));
            if (mainScreen != null) mainScreen.onUiScaleChanged();
        }));


        // 1-3. 2D GUI 액센트 색상 커스텀 Hex 피커
        CustomColorPicker guiAccentPicker = new CustomColorPicker("2D UI 하이라이트 Hex 색상", 0xFF4A9EFF, color -> {
            // Live update 2D UI accent color
        });
        body2D.child(guiAccentPicker.getLayout());

        panel.child(acc2D.getContainer());

        // ── 아코디언 섹션 2: 3D 월드 뷰포트 오버레이 테마 ──
        AccordionSection acc3D = new AccordionSection("3D 월드 뷰포트 오버레이 색상 커스텀", true);
        FlowLayout body3D = acc3D.getBody();

        // 2-1. 3D 선택 바운딩 박스 색상 피커
        CustomColorPicker boxColorPicker = new CustomColorPicker("3D 선택 영역 바운딩 박스 Hex", 0xFF00E5FF, color -> {
            // Live update 3D bounding box color
        });
        body3D.child(boxColorPicker.getLayout());

        // 2-2. 3D 가상 청사진 홀로그램 색상 피커
        CustomColorPicker hologramColorPicker = new CustomColorPicker("3D 홀로그램 가상 청사진 Hex", 0xFF55FF55, color -> {
            // Live update hologram color
        });
        body3D.child(hologramColorPicker.getLayout());

        body3D.child(Components.label(Text.literal("• 3D 바닥 그리드 평면: 표시 (Visible Grid)")).color(Color.ofArgb(0xFFAAAAAA)));
        body3D.child(Components.label(Text.literal("• 3D 피봇 중심점 스타일: Glowing Sphere")).color(Color.ofArgb(0xFFAAAAAA)));

        panel.child(acc3D.getContainer());

        return panel;
    }

    private ButtonComponent themeBtn(String title, int index) {
        boolean active = selectedPreset == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedPreset = index;
        });
        size(btn, Sizing.fill(50), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }
}
