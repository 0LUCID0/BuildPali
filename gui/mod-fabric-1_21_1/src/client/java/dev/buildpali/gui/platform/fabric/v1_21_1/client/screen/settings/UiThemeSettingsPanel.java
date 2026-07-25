package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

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
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 🎨 Category 1: 2D IDE 패널 + 3D 월드 오버레이 테마 전담 패널 (아코디언 구조)
 */
public final class UiThemeSettingsPanel implements SettingsCategoryPanel {

    private int selectedPreset = 0; // 0: Deep Dark, 1: Cyberpunk, 2: Slate, 3: Light
    private int selectedAccent = 0; // 0: Blue, 1: Emerald, 2: Purple, 3: Gold

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(2));
        panel.gap(6);

        // ── 🅰️ 아코디언 섹션 1: 2D IDE GUI 패널 테마 ──
        AccordionSection acc2D = new AccordionSection("2D IDE GUI 패널 테마", true);
        FlowLayout body2D = acc2D.getBody();

        // 1-1. 테마 프리셋
        body2D.child(Components.label(Text.literal("• 4대 테마 프리셋 (Theme Preset)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout themeRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        themeRow.gap(4);
        themeRow.child(w(themeBtn("🌙 딥 다크", 0)));
        themeRow.child(w(themeBtn("✨ 사이버펑크", 1)));
        themeRow.child(w(themeBtn("🧊 미니멀", 2)));
        themeRow.child(w(themeBtn("☀️ 라이트", 3)));
        body2D.child(themeRow);

        // 1-2. 반투명 유리 슬라이더
        FlowLayout glassRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        glassRow.verticalAlignment(VerticalAlignment.CENTER);
        glassRow.child(Components.label(Text.literal("• 패널 유리 투명도: ")).color(Color.ofArgb(0xFFCCCCCC)));
        var glassSlider = Components.discreteSlider(Sizing.fixed(130), 10, 100);
        glassSlider.setFromDiscreteValue(50);
        glassRow.child((io.wispforest.owo.ui.core.Component) glassSlider);
        body2D.child(glassRow);

        // 1-3. 액센트 하이라이트 색상
        body2D.child(Components.label(Text.literal("• 포인트 하이라이트 색상 (Accent Color)")).color(Color.ofArgb(0xFFCCCCCC)));
        FlowLayout accentRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        accentRow.gap(4);
        accentRow.child(w(accentBtn("🟦 블루", 0)));
        accentRow.child(w(accentBtn("🟩 에메랄드", 1)));
        accentRow.child(w(accentBtn("🟪 퍼플", 2)));
        accentRow.child(w(accentBtn("🟨 골드", 3)));
        body2D.child(accentRow);

        panel.child(acc2D.getContainer());

        // ── 🅱️ 아코디언 섹션 2: 3D 월드 뷰포트 오버레이 테마 ──
        AccordionSection acc3D = new AccordionSection("3D 월드 뷰포트 오버레이 테마", true);
        FlowLayout body3D = acc3D.getBody();

        body3D.child(Components.label(Text.literal("• 3D 선택 바운딩 박스 와이어프레임: Neon Aqua")).color(Color.ofArgb(0xFFCCCCCC)));
        body3D.child(Components.label(Text.literal("• 3D 홀로그램 가상 청사진 투명도: 40% (Cyan Tint)")).color(Color.ofArgb(0xFFCCCCCC)));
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
        size(btn, Sizing.fixed(75), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF4A9EFF : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }

    private ButtonComponent accentBtn(String title, int index) {
        boolean active = selectedAccent == index;
        var btn = Components.button(Text.literal(title), b -> {
            net.minecraft.client.MinecraftClient.getInstance().getSoundManager().play(
                    PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            selectedAccent = index;
        });
        size(btn, Sizing.fixed(75), Sizing.fixed(18));
        btn.renderer(ButtonComponent.Renderer.flat(active ? 0xFF55FF55 : 0xFF2D2D32, 0xFF357ABD, 0xFF18181A));
        return btn;
    }
}
