package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;

/**
 * ⛰️ 지형 노이즈 & 침식 알고리즘 전담 패널 (:terrain 모듈)
 */
public final class TerrainSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        panel.child(Components.label(Text.literal("⛰️ 지형 & 노이즈 엔진 설정 (:terrain)")).color(Color.ofArgb(0xFFFFAA00)));
        panel.child(Components.label(Text.literal("• 기본 노이즈 알고리즘: Perlin / Simplex")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 노이즈 시드(Seed): Random / Fixed")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 지형 침식(Erosion) 강도: 0.65")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(Components.label(Text.literal("• 해수면 기준 높이(Sea Level): Y=63")).color(Color.ofArgb(0xFFAAAAAA)));

        return panel;
    }
}
