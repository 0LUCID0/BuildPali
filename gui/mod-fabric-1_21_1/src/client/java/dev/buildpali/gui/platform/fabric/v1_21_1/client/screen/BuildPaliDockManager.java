package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.TabStateManager;

import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.List;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * 독 탭 관리자 (Dock Tab & Panel Manager)
 * 독 탭 분할, 탭바 생성, 패널 콘텐츠 임베딩을 전담하여 MainScreen의 복잡도를 분산한다.
 */
public class BuildPaliDockManager {

    private static final int LEFT_W = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private static final int RIGHT_W = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    private static final int TAB_H = 22;
    private static final int C_TAB_BAR = 0xFF121212;
    private static final int C_SPLIT   = 0xFF2A2A2A;

    private final BuildPaliOwoMainScreen mainScreen;

    public BuildPaliDockManager(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public void rebuildAllDockTabs(TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (tabStateManager == null || leftDockContainer == null || rightDockContainer == null) return;

        TabManager left        = tabStateManager.getTabManager("left");
        TabManager leftTop     = tabStateManager.getTabManager("leftTop");
        TabManager leftBottom  = tabStateManager.getTabManager("leftBottom");
        TabManager right       = tabStateManager.getTabManager("right");
        TabManager rightTop    = tabStateManager.getTabManager("rightTop");
        TabManager rightBottom = tabStateManager.getTabManager("rightBottom");

        // ── 좌측 독 내용 재구성 ──
        leftDockContainer.clearChildren();
        boolean isLeftSplit = !leftTop.getTabs().isEmpty() || !leftBottom.getTabs().isEmpty();
        if (!isLeftSplit) {
            FlowLayout leftTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            leftTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            leftDockContainer.child(leftTabBarContainer);

            FlowLayout leftContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            leftContentArea.surface(Surface.BLANK);
            leftContentArea.padding(Insets.of(4));
            leftContentArea.gap(3);
            leftDockContainer.child(leftContentArea);

            populateTabBar(leftTabBarContainer, left, LEFT_W, tabStateManager, leftDockContainer, rightDockContainer);
            embedPanelContent(leftContentArea, left, tabStateManager, leftDockContainer, rightDockContainer);
        } else {
            FlowLayout topSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(55));
            topSection.surface(Surface.BLANK);

            FlowLayout leftTopTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            leftTopTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            topSection.child(leftTopTabBarContainer);

            FlowLayout leftTopContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            leftTopContentArea.surface(Surface.BLANK);
            leftTopContentArea.padding(Insets.of(4));
            leftTopContentArea.gap(3);
            topSection.child(leftTopContentArea);
            leftDockContainer.child(topSection);

            FlowLayout splitLine = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(2));
            splitLine.surface(Surface.flat(C_SPLIT));
            leftDockContainer.child(splitLine);

            FlowLayout bottomSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(45));
            bottomSection.surface(Surface.BLANK);

            FlowLayout leftBottomTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            leftBottomTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            bottomSection.child(leftBottomTabBarContainer);

            FlowLayout leftBottomContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            leftBottomContentArea.surface(Surface.BLANK);
            leftBottomContentArea.padding(Insets.of(4));
            leftBottomContentArea.gap(3);
            bottomSection.child(leftBottomContentArea);
            leftDockContainer.child(bottomSection);

            populateTabBar(leftTopTabBarContainer, leftTop, LEFT_W, tabStateManager, leftDockContainer, rightDockContainer);
            populateTabBar(leftBottomTabBarContainer, leftBottom, LEFT_W, tabStateManager, leftDockContainer, rightDockContainer);
            embedPanelContent(leftTopContentArea, leftTop, tabStateManager, leftDockContainer, rightDockContainer);
            embedPanelContent(leftBottomContentArea, leftBottom, tabStateManager, leftDockContainer, rightDockContainer);
        }

        // ── 우측 독 내용 재구성 ──
        rightDockContainer.clearChildren();
        boolean isRightSplit = !rightTop.getTabs().isEmpty() || !rightBottom.getTabs().isEmpty();
        if (!isRightSplit) {
            FlowLayout rightTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            rightTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            rightDockContainer.child(rightTabBarContainer);

            FlowLayout rightContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            rightContentArea.surface(Surface.BLANK);
            rightContentArea.padding(Insets.of(4));
            rightContentArea.gap(3);
            rightDockContainer.child(rightContentArea);

            populateTabBar(rightTabBarContainer, right, RIGHT_W, tabStateManager, leftDockContainer, rightDockContainer);
            embedPanelContent(rightContentArea, right, tabStateManager, leftDockContainer, rightDockContainer);
        } else {
            FlowLayout topSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(55));
            topSection.surface(Surface.BLANK);

            FlowLayout rightTopTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            rightTopTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            topSection.child(rightTopTabBarContainer);

            FlowLayout rightTopContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            rightTopContentArea.surface(Surface.BLANK);
            rightTopContentArea.padding(Insets.of(4));
            rightTopContentArea.gap(3);
            topSection.child(rightTopContentArea);
            rightDockContainer.child(topSection);

            FlowLayout splitLine = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(2));
            splitLine.surface(Surface.flat(C_SPLIT));
            rightDockContainer.child(splitLine);

            FlowLayout bottomSection = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(45));
            bottomSection.surface(Surface.BLANK);

            FlowLayout rightBottomTabBarContainer = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(TAB_H));
            rightBottomTabBarContainer.surface(Surface.flat(C_TAB_BAR)).padding(Insets.of(0));
            bottomSection.child(rightBottomTabBarContainer);

            FlowLayout rightBottomContentArea = Containers.verticalFlow(Sizing.fill(100), Sizing.fill(100));
            rightBottomContentArea.surface(Surface.BLANK);
            rightBottomContentArea.padding(Insets.of(4));
            rightBottomContentArea.gap(3);
            bottomSection.child(rightBottomContentArea);
            rightDockContainer.child(bottomSection);

            populateTabBar(rightTopTabBarContainer, rightTop, RIGHT_W, tabStateManager, leftDockContainer, rightDockContainer);
            populateTabBar(rightBottomTabBarContainer, rightBottom, RIGHT_W, tabStateManager, leftDockContainer, rightDockContainer);
            embedPanelContent(rightTopContentArea, rightTop, tabStateManager, leftDockContainer, rightDockContainer);
            embedPanelContent(rightBottomContentArea, rightBottom, tabStateManager, leftDockContainer, rightDockContainer);
        }
    }

    private void embedPanelContent(FlowLayout contentArea, TabManager manager, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (contentArea == null || manager == null) return;
        contentArea.clearChildren();

        int idx = manager.getActiveTabIndex();
        if (idx < 0 || idx >= manager.getTabs().size()) return;
        TabManager.Tab tab = manager.getTabs().get(idx);
        if (tab == null || tab.disabled || tab.panel == null) return;

        BaseOwoEditorPanel owoPanel = createOwoPanelFor(tab.panel.panelType);
        if (owoPanel != null) {
            tab.panel.skipWorldEditorContent = true;
            owoPanel.buildContentEmbedded(contentArea, () -> rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer));
        } else {
            tab.panel.skipWorldEditorContent = false;
        }
    }

    private BaseOwoEditorPanel createOwoPanelFor(DockablePanel.PanelType type) {
        if (type == null) return null;
        return switch (type) {
            case SHAPE       -> new OwoShapeScreen(mainScreen);
            case SELECTION   -> new OwoSelectionScreen(mainScreen);
            case CLIPBOARD   -> new OwoClipboardScreen(mainScreen);
            case HISTORY     -> new OwoHistoryScreen(mainScreen);
            case TERRAIN     -> new OwoTerrainScreen(mainScreen);
            case AI          -> new OwoAiScreen(mainScreen);
            case IO          -> new OwoIoScreen(mainScreen);
            case SETTINGS    -> new OwoSettingsScreen(mainScreen);
            case OPERATIONS  -> new OwoOperationsScreen(mainScreen);
            case BRUSH       -> new OwoBrushScreen(mainScreen);
            case MASK        -> new OwoMaskScreen(mainScreen);
            case PATTERN     -> new OwoPatternScreen(mainScreen);
            case REGION_INFO -> new OwoRegionInfoScreen(mainScreen);
            case GENERATE    -> new OwoGenerateScreen(mainScreen);
            case BIOME       -> new OwoBiomeScreen(mainScreen);
            default          -> null;
        };
    }

    private void populateTabBar(FlowLayout container, TabManager manager, int dockWidth, TabStateManager tabStateManager, FlowLayout leftDockContainer, FlowLayout rightDockContainer) {
        if (container == null || manager == null) return;
        container.clearChildren();

        List<TabManager.Tab> tabs = manager.getTabs();
        if (tabs.isEmpty()) return;

        int numTabs = tabs.size();
        int tabW    = Math.max(30, (dockWidth - 2) / numTabs);

        for (int i = 0; i < numTabs; i++) {
            final int idx      = i;
            final TabManager manager_ = manager;
            TabManager.Tab tab = tabs.get(i);

            boolean active   = manager.getActiveTabIndex() == i;
            boolean disabled = tab.disabled;

            String lbl = disabled ? "🔒" + shorten(tab.name, 5)
                        : (active ? "●" + shorten(tab.name, 6)
                                  : shorten(tab.name, 7));

            var btn = Components.button(Text.literal(lbl), b -> {
                if (disabled) {
                    String mod = tab.requiredModule != null ? tab.requiredModule : "알 수 없음";
                    MinecraftClient client = MinecraftClient.getInstance();
                    if (client != null && client.player != null)
                        client.player.sendMessage(Text.translatable("gui.module.required", mod), true);
                } else {
                    manager_.setActiveTab(idx);
                    rebuildAllDockTabs(tabStateManager, leftDockContainer, rightDockContainer);
                }
            });

            size(btn, Sizing.fixed(tabW), Sizing.fixed(TAB_H));
            tooltip(btn, Text.literal(disabled ? "🔒 " + tab.name + " — " + tab.requiredModule + " 필요" : tab.name));
            container.child(w(btn));
        }
    }

    private String shorten(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 1) + "…";
    }
}
