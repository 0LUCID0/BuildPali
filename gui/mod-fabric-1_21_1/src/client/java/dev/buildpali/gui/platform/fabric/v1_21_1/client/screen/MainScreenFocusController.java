package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelZone;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.ChildFocusNavigator;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.focus.FocusManager;
import io.wispforest.owo.ui.core.ParentComponent;

/**
 * Manages active panel zone focus cycling and child component navigation.
 */
public class MainScreenFocusController {
    private final FocusManager focusManager = new FocusManager(PanelZone.VIEWPORT);

    public FocusManager getFocusManager() { return focusManager; }
    public PanelZone getActivePanelZone() { return focusManager.getActiveZone(); }
    public void setActivePanelZone(PanelZone zone) { focusManager.setActiveZone(zone); }
    public void cycleActivePanelZone() { focusManager.cycleZone(true); }
    public void cycleActivePanelZoneBackward() { focusManager.cycleZone(false); }

    public boolean cycleComponentFocusInActiveZone(BuildPaliOwoMainScreen screen, boolean forward) {
        ParentComponent target = switch (getActivePanelZone()) {
            case HEADER_BAR -> screen.getHeaderBarManager() != null ? screen.getHeaderBarManager().getContainer() : null;
            case LEFT_DOCK -> screen.getLeftDockContainer();
            case RIGHT_DOCK -> screen.getRightDockContainer();
            default -> null;
        };
        return target != null && ChildFocusNavigator.cycleChildFocus(target, forward);
    }
}
