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
 * ⚡ 시스템 & 멀티스레딩 성능 전담 패널 (:core 모듈)
 */
public final class PerformanceSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        int cores = Runtime.getRuntime().availableProcessors();

        panel.child(Components.label(Text.literal("⚡ 시스템 & 워커 스레드 성능 (:core)")).color(Color.ofArgb(0xFF55FF55)));
        panel.child(Components.label(Text.literal("• CPU 논리 코어 수: " + cores + " Cores Detected")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 대형 Voxel 병렬 스레드 풀: " + Math.max(2, cores - 1) + " Worker Threads")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 최대 메모리 Undo 보존 한도: 512 MB")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(Components.label(Text.literal("• 서버 패킷 통신 타임아웃: 10,000 ms")).color(Color.ofArgb(0xFFAAAAAA)));

        return panel;
    }
}
