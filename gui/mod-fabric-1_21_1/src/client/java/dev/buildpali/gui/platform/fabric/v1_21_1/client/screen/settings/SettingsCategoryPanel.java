package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.settings;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.container.FlowLayout;

/**
 * ⚙ 설정창 개별 카테고리 패널 인터페이스 (SRP)
 */
public interface SettingsCategoryPanel {
    FlowLayout buildPanel(BuildPaliOwoMainScreen mainScreen);
}
