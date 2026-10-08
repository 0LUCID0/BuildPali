package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIButtonStyler;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import net.minecraft.text.Text;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;

/**
 * Builds and renders buttons, tooltips, and active indicators for left and right activity rails.
 */
public final class ActivityBarButtonRenderer {

    private ActivityBarButtonRenderer() {}

    /**
     * The left bar: the quick tools, then the {@link LeftActivity} groups (studio, selection, palette). A group's
     * button opens its first panel in the left dock, or closes the dock when that group is showing.
     */
    public static void rebuildLeftBar(FlowLayout leftActivityBar, boolean isCollapsed, boolean isDockCollapsed,
                                      BuildPaliOwoMainScreen mainScreen, Runnable onToggleLeftDock) {
        if (leftActivityBar == null) return;
        leftActivityBar.clearChildren();
        leftActivityBar.padding(isCollapsed ? Insets.of(2) : Insets.of(4, 4, 1, 1));
        leftActivityBar.gap(isCollapsed ? 2 : 2);

        if (isCollapsed) {
            return;
        }

        DockablePanel.PanelType leftType = mainScreen != null ? mainScreen.getActiveLeftPanelType() : null;
        boolean isLeftActive = !isDockCollapsed && leftType == null;
        ButtonComponent btn = Components.button(Text.empty(), b -> {
            if (isLeftActive || mainScreen == null) onToggleLeftDock.run();
            else mainScreen.activateLeftPanel(null);   // back to the quick tools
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

            GuiIconResources.drawCentered(context, GuiIconResources.TOOLS, x, y, w, h, 0xFFE5E7EB);
        });
        UIButtonStyler.markCustomRenderer(btn);
        tooltip(btn, Text.translatable("gui.activity.tools"));
        leftActivityBar.child(w(btn));

        for (LeftActivity activity : LeftActivity.values()) {
            boolean isActive = !isDockCollapsed && activity.matches(leftType);
            ButtonComponent ab = Components.button(Text.empty(), b -> {
                if (isActive || mainScreen == null) onToggleLeftDock.run();
                else mainScreen.activateLeftPanel(activity.primaryPanel);
            });
            size(ab, Sizing.fixed(24), Sizing.fixed(24));
            ab.textShadow(false);
            ab.renderer((context, button, delta) -> {
                int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
                int bg = isActive ? (button.isHovered() ? 0xFF2563EB : 0xFF1E3A8A) : (button.isHovered() ? 0xFF2D2D35 : 0x00000000);
                if (bg != 0) context.fill(x, y, x + w, y + h, bg);
                if (isActive) context.fill(x + w - 2, y + 2, x + w, y + h - 2, 0xFF60A5FA);
                GuiIconResources.drawCentered(context, activity.icon, x, y, w, h, 0xFFE5E7EB);
            });
            UIButtonStyler.markCustomRenderer(ab);
            tooltip(ab, Text.translatable(activity.titleKey));
            leftActivityBar.child(w(ab));
        }
    }

    public static void rebuildRightBar(
            FlowLayout rightActivityBar,
            boolean isCollapsed,
            boolean isDockCollapsed,
            BuildPaliOwoMainScreen mainScreen,
            Runnable onToggleRightDock,
            Runnable onEnsureRightDockVisible,
            Runnable onRebuildRequest
    ) {
        if (rightActivityBar == null) return;
        rightActivityBar.clearChildren();
        rightActivityBar.padding(isCollapsed ? Insets.of(0) : Insets.of(4, 4, 1, 1));
        rightActivityBar.gap(2);

        if (isCollapsed) {
            return;
        }

        DockablePanel.PanelType currentRightType = mainScreen != null ? mainScreen.getActiveRightPanelType() : null;

        for (RightActivity activity : RightActivity.values()) {
            boolean isActive = !isDockCollapsed && activity.matches(currentRightType);
            ButtonComponent btn = Components.button(Text.empty(), b -> {
                boolean isThisActive = !isDockCollapsed && activity.matches(mainScreen != null ? mainScreen.getActiveRightPanelType() : null);
                if (isThisActive) {
                    onToggleRightDock.run();
                } else {
                    if (isDockCollapsed) {
                        onEnsureRightDockVisible.run();
                    }
                    if (mainScreen != null) {
                        mainScreen.activateRightPanel(activity.primaryPanel);
                    }
                    onRebuildRequest.run();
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

                GuiIconResources.drawCentered(context, activity.icon, x, y, w, h, 0xFFE5E7EB);
            });
            UIButtonStyler.markCustomRenderer(btn);
            tooltip(btn, Text.translatable(activity.titleKey));
            rightActivityBar.child(w(btn));
        }

        // settings: the header's gear (a second one here opened the same modal)
    }
}
