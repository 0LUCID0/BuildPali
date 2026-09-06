package dev.buildpali.gui.platform.fabric.v1_21_1.client.view;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import io.wispforest.owo.ui.container.FlowLayout;

/**
 * 🎨 AXIOM 스타일 순수 UI 패널 뷰 (BPPanelView)
 * Screen을 상속하지 않는 순수 경량 함수형 UI 컴포넌트 빌더 인터페이스.
 */
@FunctionalInterface
public interface BPPanelView {
    void build(FlowLayout container, BuildPaliOwoMainScreen mainScreen, Runnable onRebuildRequested);
}
