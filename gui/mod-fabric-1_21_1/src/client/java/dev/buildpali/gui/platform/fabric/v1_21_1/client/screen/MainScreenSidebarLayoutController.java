package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.config.EditorConfigPersistenceManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;

/**
 * Coordinates sidebar toggles, dock refreshes, and style change persistence for BuildPali screen.
 */
public class MainScreenSidebarLayoutController {

    public static void refreshLayoutAndDocks(BuildPaliOwoMainScreen screen) {
        screen.updateBodyLayoutWidths();
        screen.rebuildAllDockTabs();
        var header = screen.getHeaderBarManager();
        if (header != null) {
            header.rebuild();
        }
        screen.restyleButtons();
    }

    public static void toggleLeftSidebar(BuildPaliOwoMainScreen screen) {
        var sidebar = screen.getActivitySidebarManager();
        if (sidebar != null) {
            sidebar.toggleLeftSidebarCollapse();
            refreshLayoutAndDocks(screen);
        }
    }

    public static void toggleRightSidebar(BuildPaliOwoMainScreen screen) {
        var sidebar = screen.getActivitySidebarManager();
        if (sidebar != null) {
            sidebar.toggleRightSidebarCollapse();
            refreshLayoutAndDocks(screen);
        }
    }

    public static void toggleLeftDock(BuildPaliOwoMainScreen screen) {
        var sidebar = screen.getActivitySidebarManager();
        if (sidebar != null) {
            sidebar.toggleLeftDock();
            refreshLayoutAndDocks(screen);
        }
    }

    public static void toggleRightDock(BuildPaliOwoMainScreen screen) {
        var sidebar = screen.getActivitySidebarManager();
        if (sidebar != null) {
            sidebar.toggleRightDock();
            refreshLayoutAndDocks(screen);
        }
    }

    public static void handleStyleChanged(BuildPaliOwoMainScreen screen) {
        var st = EditorState.get();
        st.selectedThemePreset = EditorStyle.preset();
        st.styleOverrides = EditorStyle.export();
        st.styleName = EditorStyle.name();
        st.uiAccentColor = EditorStyle.get(EditorStyle.Token.ACCENT);
        EditorConfigPersistenceManager.autoSaveSettings();
        screen.rebuildAllDockTabs();
        var header = screen.getHeaderBarManager();
        if (header != null) {
            header.rebuild();
        }
    }
}
