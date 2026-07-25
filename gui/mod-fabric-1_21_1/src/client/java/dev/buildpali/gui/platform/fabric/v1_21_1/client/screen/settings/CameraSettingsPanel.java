package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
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
 * 🎥 3D 뷰포트 시점 & 카메라 감도 전담 패널
 */
public final class CameraSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        EditorState state = EditorState.get();

        panel.child(Components.label(Text.literal("🎥 3D 뷰포트 카메라 & 감도 설정")).color(Color.ofArgb(0xFF55FF55)));

        FlowLayout row1 = Containers.horizontalFlow(Sizing.fill(100), Sizing.content());
        row1.verticalAlignment(VerticalAlignment.CENTER);
        row1.child(Components.label(Text.literal("• 비행 기본 속도: ")).color(Color.ofArgb(0xFFCCCCCC)));

        var speedSlider = Components.discreteSlider(Sizing.fixed(140), 1, 160);
        speedSlider.setFromDiscreteValue((int) Math.round(state.flightSpeed * 10.0));
        speedSlider.onChanged().subscribe(v -> state.flightSpeed = v / 10.0);
        row1.child((io.wispforest.owo.ui.core.Component) speedSlider);
        panel.child(row1);

        panel.child(Components.label(Text.literal("• 3D 피봇 정밀 계산: AABB Selection Center")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(Components.label(Text.literal("• Noclip 벽통과 비행: 활성화 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));

        return panel;
    }
}
