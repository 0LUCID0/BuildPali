package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity.BuildPaliActivitySidebar;

import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;

/**
 * BuildPali 메인 화면 레이아웃 트리 구성 빌더 (MainScreenLayoutBuilder)
 */
public final class MainScreenLayoutBuilder {

    private MainScreenLayoutBuilder() {}

    public record LayoutResult(
            FlowLayout bodyContainer,
            FlowLayout centerViewportContainer,
            FlowLayout leftDockContainer,
            FlowLayout rightDockContainer
    ) {}

    public static LayoutResult build(
            FlowLayout root,
            BuildPaliHeaderBar headerBarManager,
            BuildPaliActivitySidebar activitySidebarManager,
            BuildPaliStatusBar statusBarManager
    ) {
        root.surface(Surface.BLANK);
        root.sizing(Sizing.fill(), Sizing.fill());
        root.padding(Insets.of(0));

        // 1. 상단바
        if (headerBarManager != null) {
            root.child(headerBarManager.createHeaderBar());
        }

        // 2. 바디 (좌측 묶음 + 센터뷰포트 + 우측 묶음)
        FlowLayout bodyContainer = Containers.horizontalFlow(Sizing.fill(), Sizing.expand());
        bodyContainer.surface(Surface.BLANK).padding(Insets.of(0));

        FlowLayout leftSidebar = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        leftSidebar.surface(Surface.BLANK).padding(Insets.of(0));
        leftSidebar.child(activitySidebarManager.createLeftActivityBar());
        FlowLayout leftDockContainer = activitySidebarManager.createLeftDockContainer();
        leftSidebar.child(leftDockContainer);
        bodyContainer.child(leftSidebar);

        FlowLayout centerViewportContainer = Containers.verticalFlow(Sizing.fill(), Sizing.fill());
        centerViewportContainer.surface(Surface.BLANK).padding(Insets.of(0));
        bodyContainer.child(centerViewportContainer);

        FlowLayout rightSidebar = Containers.horizontalFlow(Sizing.content(), Sizing.fill());
        rightSidebar.surface(Surface.BLANK).padding(Insets.of(0));
        FlowLayout rightDockContainer = activitySidebarManager.createRightDockContainer();
        rightSidebar.child(rightDockContainer);
        rightSidebar.child(activitySidebarManager.createRightActivityBar());
        bodyContainer.child(rightSidebar);

        root.child(bodyContainer);

        // 3. 하단 상태 표시줄
        if (statusBarManager != null) {
            root.child(statusBarManager.createStatusBar());
        }

        return new LayoutResult(bodyContainer, centerViewportContainer, leftDockContainer, rightDockContainer);
    }
}
