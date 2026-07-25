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
 * 🤖 AI 자연어 멀티스텝 청사진 파라미터 전담 패널 (:ai 모듈)
 */
public final class AiAgentSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        panel.child(Components.label(Text.literal("🤖 AI 모델 & LLM 에이전트 파라미터 (:ai)")).color(Color.ofArgb(0xFFFF55FF)));
        panel.child(Components.label(Text.literal("• AI 엔진 공급자: Local LLM / Cloud Endpoint")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 청사진 다단계 수립 신중도: 높음 (High Precision)")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• AI 건축 히스토리 백업: 50단계 자동 보존")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(Components.label(Text.literal("• 3D 가상 청사진 미리보기: 활성화 (ON)")).color(Color.ofArgb(0xFFAAAAAA)));

        return panel;
    }
}
