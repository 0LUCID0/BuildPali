package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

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

    public static void rebuildLeftBar(FlowLayout leftActivityBar, boolean isCollapsed, boolean isDockCollapsed, Runnable onToggleLeftDock) {
        if (leftActivityBar == null) return;
        leftActivityBar.clearChildren();
        leftActivityBar.padding(isCollapsed ? Insets.of(2) : Insets.of(4, 4, 1, 1));
        leftActivityBar.gap(isCollapsed ? 2 : 4);

        if (isCollapsed) {
            return;
        }

        boolean isLeftActive = !isDockCollapsed;
        ButtonComponent btn = Components.button(Text.empty(), b -> onToggleLeftDock.run());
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
        boolean isSettingsActive = !isDockCollapsed && currentRightType == DockablePanel.PanelType.SETTINGS;
        ButtonComponent settingsBtn = Components.button(Text.empty(), b -> {
            boolean isThisActive = !isDockCollapsed && mainScreen != null && mainScreen.getActiveRightPanelType() == DockablePanel.PanelType.SETTINGS;
            if (isThisActive) {
                onToggleRightDock.run();
            } else {
                if (isDockCollapsed) {
                    onEnsureRightDockVisible.run();
                }
                if (mainScreen != null) {
                    mainScreen.activateRightPanel(DockablePanel.PanelType.SETTINGS);
                }
                onRebuildRequest.run();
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
}
