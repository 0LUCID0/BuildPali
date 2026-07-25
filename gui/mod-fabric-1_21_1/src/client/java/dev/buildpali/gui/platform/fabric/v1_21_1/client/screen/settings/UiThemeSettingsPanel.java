package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;

/**
 * 🎨 UI 반투명 유리 및 화면 테마 전담 패널
 */
public final class UiThemeSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        panel.child(Components.label(Text.literal("🎨 인터페이스 & UI 테마 설정")).color(Color.ofArgb(0xFF4A9EFF)));

        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row1.verticalAlignment(VerticalAlignment.CENTER);
        row1.child(Components.label(Text.literal("• UI 유리 질감 반투명도: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var glassSlider = Components.discreteSlider(Sizing.fixed(140), 10, 90);
        glassSlider.setFromDiscreteValue(50);
        row1.child((io.wispforest.owo.ui.core.Component) glassSlider);
        panel.child(row1);

        panel.child(Components.label(Text.literal("• 액티비티 바 아이콘 스타일: Sleek Modern Dark")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(Components.label(Text.literal("• 조작 효과음: 켜짐 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));

        return panel;
    }
}
