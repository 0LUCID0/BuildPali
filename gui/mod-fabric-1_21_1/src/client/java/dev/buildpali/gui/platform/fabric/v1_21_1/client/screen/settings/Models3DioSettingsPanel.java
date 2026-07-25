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
 * 📦 3D 메쉬 & 스키매틱 저장 전담 패널 (:3dio 모듈)
 */
public final class Models3DioSettingsPanel implements SettingsCategoryPanel {

    @Override
    public FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen) {
        FlowLayout panel = Containers.verticalFlow(Sizing.fill(), Sizing.fill(100));
        panel.padding(Insets.of(4));
        panel.gap(8);

        panel.child(Components.label(Text.literal("📦 3D 모델 & 스키매틱 입출력 (:3dio)")).color(Color.ofArgb(0xFF4A9EFF)));
        panel.child(Components.label(Text.literal("• 표준 스키매틱 포맷: .schem (Sponge / WorldEdit)")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 3D 메쉬 추출 품질: High (OBJ / GLTF / FBX)")).color(Color.ofArgb(0xFFCCCCCC)));
        panel.child(Components.label(Text.literal("• 홀로그램 가상 청사진 투명도: 40%")).color(Color.ofArgb(0xFFAAAAAA)));
        panel.child(Components.label(Text.literal("• 저장 폴더: /schematics/buildpali/")).color(Color.ofArgb(0xFFAAAAAA)));

        return panel;
    }
}
