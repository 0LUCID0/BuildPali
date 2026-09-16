package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIImageButtonFactory;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Component;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UiScale;
import net.minecraft.text.Text;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

/**
 * 사이드바 UI 관리자 (Activity Sidebar & Dock Manager)
 * 좌/우 26px 액티비티 바 및 접이식 독을 관리한다.
 * 
 * 중요: 독 크기는 collapse 상태에 따라 동적으로 결정된다.
 * - 펼쳐짐: ACTIVITY_W + DOCK_W
 * - 접힘: COLLAPSED_ACTIVITY_W + 0
 */
public class BuildPaliActivitySidebar {

    public enum RightActivity {
        INSPECTOR("gui.activity.inspector", GuiIconResources.CUBE, DockablePanel.PanelType.PROPERTIES,
            DockablePanel.PanelType.PROPERTIES, DockablePanel.PanelType.BLOCK_VIEWPORT_3D,
            DockablePanel.PanelType.BLOCK_STATE_INSPECTOR, DockablePanel.PanelType.BLOCK_HISTORY,
            DockablePanel.PanelType.REGION_INFO, DockablePanel.PanelType.NBT_EDITOR),
        PALETTE("gui.activity.palette", GuiIconResources.PALETTE, DockablePanel.PanelType.INVENTORY,
            DockablePanel.PanelType.INVENTORY, DockablePanel.PanelType.CREATIVE,
            DockablePanel.PanelType.PALETTE_MANAGER, DockablePanel.PanelType.COLOR_FILTER,
            DockablePanel.PanelType.CUSTOM_COLLECTION, DockablePanel.PanelType.PROPERTY_FILTER),
        STUDIO("gui.activity.studio", GuiIconResources.BRUSH, DockablePanel.PanelType.OPERATIONS,
            DockablePanel.PanelType.OPERATIONS, DockablePanel.PanelType.BRUSH,
            DockablePanel.PanelType.SHAPE, DockablePanel.PanelType.SELECTION,
            DockablePanel.PanelType.GENERATE, DockablePanel.PanelType.GRADIENT_BUILDER,
            DockablePanel.PanelType.PATTERN, DockablePanel.PanelType.MASK,
            DockablePanel.PanelType.BIOME, DockablePanel.PanelType.ENTITY_MANAGER,
            DockablePanel.PanelType.RECIPE_VIEWER),
        MONITORING("gui.activity.monitoring", GuiIconResources.MONITORING, DockablePanel.PanelType.MONITORING,
            DockablePanel.PanelType.MONITORING),
        LIBRARY("gui.activity.library", GuiIconResources.WORLD, DockablePanel.PanelType.IO,
            DockablePanel.PanelType.IO, DockablePanel.PanelType.CLIPBOARD,
            DockablePanel.PanelType.HISTORY, DockablePanel.PanelType.WORLD,
            DockablePanel.PanelType.OBJECT, DockablePanel.PanelType.TERRAIN),
        AI("gui.activity.ai", GuiIconResources.AI, DockablePanel.PanelType.AI,
            DockablePanel.PanelType.AI);

        public final String titleKey;
        public final Identifier icon;
        public final DockablePanel.PanelType primaryPanel;
        private final Set<DockablePanel.PanelType> panelTypes;

        RightActivity(String titleKey, Identifier icon, DockablePanel.PanelType primaryPanel, DockablePanel.PanelType... types) {
            this.titleKey = titleKey;
            this.icon = icon;
            this.primaryPanel = primaryPanel;
            this.panelTypes = new HashSet<>(Arrays.asList(types));
        }

        public boolean matches(DockablePanel.PanelType type) {
            return type != null && panelTypes.contains(type);
        }

        public List<DockablePanel.PanelType> getPanelTypes() {
            List<DockablePanel.PanelType> list = new ArrayList<>();
            list.add(primaryPanel);
            for (DockablePanel.PanelType t : panelTypes) {
                if (t != primaryPanel) list.add(t);
            }
            return list;
        }

        public static RightActivity fromPanelType(DockablePanel.PanelType type) {
            if (type != null) {
                for (RightActivity act : values()) {
                    if (act.matches(type)) return act;
                }
            }
            return INSPECTOR;
        }
    }

    private static final int LEFT_ACTIVITY_W = 26; // 26px 슬림 액티비티 레일
    private static final int RIGHT_ACTIVITY_W = 26; // 26px IDE 우측 액티비티 레일
    private static final int COLLAPSED_ACTIVITY_W = 0;
    public static final int MIN_DOCK_WIDTH = 130;
    public static final int MAX_DOCK_WIDTH = 360;

    // 사용자가 선호하는(리사이즈로 지정한) 독 폭. 창이 다시 넓어지면 이 값으로 복원된다.
    private int currentLeftWidth = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private int currentRightWidth = GuiLayoutConstants.RIGHT_PANEL_WIDTH;

    // 반응형: 화면 폭에 맞춰 실제로 렌더링되는 독 폭. fitToScreenWidth()가 갱신한다.
    private int effectiveLeftWidth = GuiLayoutConstants.LEFT_PANEL_WIDTH;
    private int effectiveRightWidth = GuiLayoutConstants.RIGHT_PANEL_WIDTH;
    // 3D 뷰포트 최소 보장 비율 (어떤 해상도에서도 중앙 뷰포트 65% 이상 사수)
    private static final float MIN_CENTER_RATIO = 0.65f;
    private static final int MIN_CENTER_WIDTH = 120;
    private int lastScreenWidth = 0;

    private static final int C_TAB_BAR = 0xFF121212;
    private static final int C_BG_DARK = 0xFF161616;

    private final BuildPaliOwoMainScreen mainScreen;
    private FlowLayout leftActivityBar;
    private FlowLayout rightActivityBar;
    private FlowLayout leftDockContainer;
    private FlowLayout rightDockContainer;
    private boolean isLeftSidebarCollapsed = false;
    private boolean isRightSidebarCollapsed = false;
    private boolean isLeftDockCollapsed = false;
    private boolean isRightDockCollapsed = false;

    public BuildPaliActivitySidebar(BuildPaliOwoMainScreen mainScreen) {
        this.mainScreen = mainScreen;
    }

    public FlowLayout createLeftActivityBar() {
        int initialWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        leftActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftActivityBar.surface(EditorStyle.surface(EditorStyle.Token.ACTIVITY_BAR));
        rebuildLeftActivityBar();
        return leftActivityBar;
    }

    public FlowLayout createRightActivityBar() {
        int initialWidth = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
        rightActivityBar = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightActivityBar.surface(EditorStyle.surface(EditorStyle.Token.ACTIVITY_BAR));
        rebuildRightActivityBar();
        return rightActivityBar;
    }

    /**
     * 좌측 독 컨테이너 생성
     * 크기는 collapse 상태에 따라 동적으로 결정됨
     */
    public FlowLayout createLeftDockContainer() {
        int initialWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
        leftDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        leftDockContainer.surface(EditorStyle.surface(EditorStyle.Token.WINDOW_BG)).padding(Insets.of(0));
        return leftDockContainer;
    }

    /**
     * 우측 독 컨테이너 생성
     * 크기는 collapse 상태에 따라 동적으로 결정됨
     */
    public FlowLayout createRightDockContainer() {
        // 초기값: collapse 상태에 따라 크기 결정
        int initialWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
        rightDockContainer = Containers.verticalFlow(Sizing.fixed(initialWidth), Sizing.fill());
        rightDockContainer.surface(EditorStyle.surface(EditorStyle.Token.WINDOW_BG)).padding(Insets.of(0));
        return rightDockContainer;
    }

    public void toggleLeftDock() {
        if (isLeftSidebarCollapsed) {
            isLeftSidebarCollapsed = false;
        }
        isLeftDockCollapsed = !isLeftDockCollapsed;
        updateLeftDockSize();
        if (mainScreen != null) {
            mainScreen.updateBodyLayoutWidths();
            mainScreen.rebuildAllDockTabs();
        }
        rebuildLeftActivityBar();
    }

    public void toggleRightDock() {
        if (isRightSidebarCollapsed) {
            isRightSidebarCollapsed = false;
        }
        isRightDockCollapsed = !isRightDockCollapsed;
        updateRightDockSize();
        if (mainScreen != null) {
            mainScreen.updateBodyLayoutWidths();
            mainScreen.rebuildAllDockTabs();
        }
        rebuildRightActivityBar();
    }

    public void toggleLeftSidebarCollapse() {
        isLeftSidebarCollapsed = !isLeftSidebarCollapsed;
        if (isLeftSidebarCollapsed) {
            isLeftDockCollapsed = true;
        } else {
            isLeftDockCollapsed = false;
        }
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void toggleRightSidebarCollapse() {
        isRightSidebarCollapsed = !isRightSidebarCollapsed;
        if (isRightSidebarCollapsed) {
            isRightDockCollapsed = true;
        } else {
            isRightDockCollapsed = false;
        }
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    public void setCollapsedState(boolean leftCollapsed, boolean rightCollapsed) {
        isLeftSidebarCollapsed = leftCollapsed;
        isRightSidebarCollapsed = rightCollapsed;
        isLeftDockCollapsed = isLeftSidebarCollapsed;
        isRightDockCollapsed = isRightSidebarCollapsed;
        updateLeftDockSize();
        updateRightDockSize();
        rebuildLeftActivityBar();
        rebuildRightActivityBar();
    }

    public boolean isLeftDockCollapsed() {
        return isLeftSidebarCollapsed || isLeftDockCollapsed;
    }

    public boolean isRightDockCollapsed() {
        return isRightSidebarCollapsed || isRightDockCollapsed;
    }

    public boolean isLeftSidebarCollapsed() {
        return isLeftSidebarCollapsed;
    }

    public boolean isRightSidebarCollapsed() {
        return isRightSidebarCollapsed;
    }

    public void ensureLeftDockVisible() {
        isLeftSidebarCollapsed = false;
        isLeftDockCollapsed = false;
        updateLeftDockSize();
        rebuildLeftActivityBar();
    }

    public void ensureRightDockVisible() {
        isRightSidebarCollapsed = false;
        isRightDockCollapsed = false;
        updateRightDockSize();
        rebuildRightActivityBar();
    }

    /**
     * 독이 차지하는 실제 픽셀 폭
     * (액티비티 바 + 독 패널)
     */
    public int getLeftReservedWidth() {
        int actW = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        int dockW = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
        return actW + dockW;
    }

    public int getRightReservedWidth() {
        int actW = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
        int dockW = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
        return actW + dockW;
    }

    public int getLeftActivityWidth() {
        return isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
    }

    public int getRightActivityWidth() {
        return isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
    }

    public int getLeftDockWidth() {
        return (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
    }

    public int getRightDockWidth() {
        return (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
    }

    public void setLeftDockWidth(int width) {
        this.currentLeftWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveLeftWidth = this.currentLeftWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateLeftDockSize();
    }

    public void setRightDockWidth(int width) {
        this.currentRightWidth = Math.max(MIN_DOCK_WIDTH, Math.min(MAX_DOCK_WIDTH, width));
        this.effectiveRightWidth = this.currentRightWidth;
        if (lastScreenWidth > 0) fitToScreenWidth(lastScreenWidth);
        else updateRightDockSize();
    }

    /**
     * 화면 폭에 맞춰 좌/우 독 폭을 반응형으로 축소한다.
     * 사용자 선호폭(currentLeft/RightWidth)은 보존하므로 창이 넓어지면 원래 폭으로 복원된다.
     * 두 독이 함께 화면을 넘칠 경우 선호폭 비율대로 축소하고, 그래도 부족하면 독을 숨긴다.
     */
    public void fitToScreenWidth(int screenWidth) {
        this.lastScreenWidth = screenWidth;

        float uiScale = UiScale.effective();
        boolean leftOn  = !(isLeftSidebarCollapsed || isLeftDockCollapsed);
        boolean rightOn = !(isRightSidebarCollapsed || isRightDockCollapsed);
        int leftAct  = isLeftSidebarCollapsed  ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
        int rightAct = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;

        // 초소형 화면 (가상 너비 340 미만)인 경우에만 뷰포트 확보를 위해 기본 접힘 처리
        if (screenWidth < 340 && !isLeftSidebarCollapsed && !isRightSidebarCollapsed) {
            this.isLeftSidebarCollapsed = true;
            this.isLeftDockCollapsed = true;
            this.isRightSidebarCollapsed = true;
            this.isRightDockCollapsed = true;
            leftOn = false;
            rightOn = false;
            leftAct = COLLAPSED_ACTIVITY_W;
            rightAct = COLLAPSED_ACTIVITY_W;
        }

        // 선호 폭 (기본 150px 좌우 완전 대칭)
        int prefLeft  = leftOn  ? Math.round(currentLeftWidth  * uiScale) : 0;
        int prefRight = rightOn ? Math.round(currentRightWidth * uiScale) : 0;

        // 중앙 뷰포트 최소 보장 폭 (최소 60px)
        int minCenter = Math.max(60, Math.round(Math.min(MIN_CENTER_WIDTH, screenWidth * 0.15f) * uiScale));

        int budget = screenWidth - leftAct - rightAct - minCenter;
        int effLeft = prefLeft;
        int effRight = prefRight;

        if (leftOn && rightOn) {
            // 두 독이 모두 열려 있을 때는 무조건 동일한 크기로 대칭 분배
            int maxPerDock = Math.max(MIN_DOCK_WIDTH, budget / 2);
            effLeft = Math.min(prefLeft, maxPerDock);
            effRight = Math.min(prefRight, maxPerDock);
            if (effLeft + effRight > budget) {
                int equalShare = Math.max(MIN_DOCK_WIDTH, budget / 2);
                effLeft = equalShare;
                effRight = equalShare;
            }
        } else if (leftOn) {
            effLeft = Math.max(MIN_DOCK_WIDTH, Math.min(prefLeft, budget));
            effRight = 0;
        } else if (rightOn) {
            effLeft = 0;
            effRight = Math.max(MIN_DOCK_WIDTH, Math.min(prefRight, budget));
        }

        this.effectiveLeftWidth = leftOn ? Math.max(0, effLeft) : 0;
        this.effectiveRightWidth = rightOn ? Math.max(0, effRight) : 0;
        updateLeftDockSize();
        updateRightDockSize();
    }

    public void updateLeftDockSize() {
        if (leftDockContainer != null) {
            int newWidth = (isLeftSidebarCollapsed || isLeftDockCollapsed) ? 0 : effectiveLeftWidth;
            leftDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (leftActivityBar != null) {
            int newWidth = isLeftSidebarCollapsed ? COLLAPSED_ACTIVITY_W : LEFT_ACTIVITY_W;
            leftActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    public void updateRightDockSize() {
        if (rightDockContainer != null) {
            int newWidth = (isRightSidebarCollapsed || isRightDockCollapsed) ? 0 : effectiveRightWidth;
            rightDockContainer.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
        if (rightActivityBar != null) {
            int newWidth = isRightSidebarCollapsed ? COLLAPSED_ACTIVITY_W : RIGHT_ACTIVITY_W;
            rightActivityBar.sizing(Sizing.fixed(newWidth), Sizing.fill());
        }
    }

    private void rebuildLeftActivityBar() {
        if (leftActivityBar == null) return;
        leftActivityBar.clearChildren();
        leftActivityBar.padding(isLeftSidebarCollapsed ? Insets.of(2) : Insets.of(4, 4, 1, 1));
        leftActivityBar.gap(isLeftSidebarCollapsed ? 2 : 4);

        if (isLeftSidebarCollapsed) {
            return;
        }

        boolean isLeftActive = !isLeftDockCollapsed;
        ButtonComponent btn = Components.button(Text.empty(), b -> {
            if (mainScreen != null) {
                mainScreen.toggleLeftDock();
            } else {
                toggleLeftDock();
            }
        });
        size(btn, Sizing.fixed(24), Sizing.fixed(24));
        btn.textShadow(false);
        btn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg;
            if (isLeftActive) {
                bg = button.isHovered() ? 0xFF2563EB : 0xFF1E3A8A;
            } else {
                bg = button.isHovered() ? 0xFF2D2D35 : 0x00000000;
            }
            if (bg != 0) {
                context.fill(x, y, x + w, y + h, bg);
            }
            if (isLeftActive) {
                context.fill(x + w - 2, y + 2, x + w, y + h - 2, 0xFF60A5FA);
            }

            int iconX = x + (w - 12) / 2;
            int iconY = y + (h - 12) / 2;
            context.drawTexture(GuiIconResources.TOOLS, iconX, iconY, 0, 0, 12, 12, 16, 16);
        });
        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.translatable("gui.activity.tools"));
        leftActivityBar.child(w(btn));
    }

    public void rebuildRightActivityBar() {
        if (rightActivityBar == null) return;
        rightActivityBar.clearChildren();
        rightActivityBar.padding(isRightSidebarCollapsed ? Insets.of(0) : Insets.of(4, 4, 1, 1));
        rightActivityBar.gap(2);

        if (isRightSidebarCollapsed) {
            return;
        }

        DockablePanel.PanelType currentRightType = mainScreen != null ? mainScreen.getActiveRightPanelType() : null;

        for (RightActivity activity : RightActivity.values()) {
            boolean isActive = !isRightDockCollapsed && activity.matches(currentRightType);
            ButtonComponent btn = Components.button(Text.empty(), b -> {
                boolean isThisActive = !isRightDockCollapsed && activity.matches(mainScreen != null ? mainScreen.getActiveRightPanelType() : null);
                if (isThisActive) {
                    toggleRightDock();
                } else {
                    if (isRightDockCollapsed) {
                        ensureRightDockVisible();
                    }
                    if (mainScreen != null) {
                        mainScreen.activateRightPanel(activity.primaryPanel);
                    }
                    rebuildRightActivityBar();
                }
            });
            size(btn, Sizing.fixed(24), Sizing.fixed(24));
            btn.textShadow(false);
            btn.renderer((context, button, delta) -> {
                int x = button.getX();
                int y = button.getY();
                int w = button.getWidth();
                int h = button.getHeight();

                int bg;
                if (isActive) {
                    bg = button.isHovered() ? 0xFF2563EB : 0xFF1E3A8A;
                } else {
                    bg = button.isHovered() ? 0xFF2D2D35 : 0x00000000;
                }
                if (bg != 0) {
                    context.fill(x, y, x + w, y + h, bg);
                }
                if (isActive) {
                    context.fill(x, y + 2, x + 2, y + h - 2, 0xFF60A5FA);
                }

                int iconX = x + (w - 12) / 2;
                int iconY = y + (h - 12) / 2;
                context.drawTexture(activity.icon, iconX, iconY, 0, 0, 12, 12, 16, 16);
            });
            UIButtonStyler.markCustomRenderer(btn);
            tooltip(btn, Text.translatable(activity.titleKey));
            rightActivityBar.child(w(btn));
        }

        // Spacer to push Settings to bottom
        FlowLayout spacer = Containers.verticalFlow(Sizing.fixed(24), Sizing.expand());
        spacer.surface(Surface.BLANK);
        rightActivityBar.child(spacer);

        // Settings Button (Bottom)
        boolean isSettingsActive = !isRightDockCollapsed && currentRightType == DockablePanel.PanelType.SETTINGS;
        ButtonComponent settingsBtn = Components.button(Text.empty(), b -> {
            boolean isThisActive = !isRightDockCollapsed && mainScreen != null && mainScreen.getActiveRightPanelType() == DockablePanel.PanelType.SETTINGS;
            if (isThisActive) {
                toggleRightDock();
            } else {
                if (isRightDockCollapsed) {
                    ensureRightDockVisible();
                }
                if (mainScreen != null) {
                    mainScreen.activateRightPanel(DockablePanel.PanelType.SETTINGS);
                }
                rebuildRightActivityBar();
            }
        });
        size(settingsBtn, Sizing.fixed(24), Sizing.fixed(24));
        settingsBtn.textShadow(false);
        settingsBtn.renderer((context, button, delta) -> {
            int x = button.getX();
            int y = button.getY();
            int w = button.getWidth();
            int h = button.getHeight();

            int bg;
            if (isSettingsActive) {
                bg = button.isHovered() ? 0xFF2563EB : 0xFF1E3A8A;
            } else {
                bg = button.isHovered() ? 0xFF2D2D35 : 0x00000000;
            }
            if (bg != 0) {
                context.fill(x, y, x + w, y + h, bg);
            }
            if (isSettingsActive) {
                context.fill(x, y + 2, x + 2, y + h - 2, 0xFF60A5FA);
            }

            int iconX = x + (w - 12) / 2;
            int iconY = y + (h - 12) / 2;
            context.drawTexture(GuiIconResources.SETTINGS, iconX, iconY, 0, 0, 12, 12, 16, 16);
        });
        UIButtonStyler.markCustomRenderer(settingsBtn);
        tooltip(settingsBtn, Text.translatable("gui.panel.type.settings"));
        rightActivityBar.child(w(settingsBtn));
    }

    public FlowLayout getLeftDockContainer() { return leftDockContainer; }
    public FlowLayout getRightDockContainer() { return rightDockContainer; }

}
