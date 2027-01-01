package dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorScreenId;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.imgui.panels.ImGuiWidgets.txt;

/**
 * Coordinates the right dock's dedicated panel owners (quick bar, inspector, entity, library, history, world, monitoring, and AI).
 */
public final class ImGuiRightPanels {

    /** The entity screens: this panel and the left dock's entity workspace. */
    public final ImGuiEntityPanels entities = new ImGuiEntityPanels();

    /** The World panel and its offscreen diorama/dial framebuffer. */
    public final ImGuiWorldPanel world = new ImGuiWorldPanel();

    public enum WorldViewMode {
        INTERACTIVE,
        ICON,
        LIST
    }

    private final ImGuiQuickBar quickBar = new ImGuiQuickBar();
    private final ImGuiInspectorPanels inspector = new ImGuiInspectorPanels();
    private final ImGuiLibraryPanels library = new ImGuiLibraryPanels();
    private final ImGuiHistoryPanel history = new ImGuiHistoryPanel();
    private final ImGuiMonitoringPanel monitoring = new ImGuiMonitoringPanel();
    private final ImGuiAiPanel ai = new ImGuiAiPanel();

    /** Spec §9.14 customizable pinned quick bar rendered at the top of Right Dock across all 4 activities. */
    public void drawPinnedQuickBar(EditorState st) {
        quickBar.draw(st);
    }

    public void drawPanelBody(
        EditorScreenId panel,
        EditorState st,
        Set<String> visibleControlIds,
        Consumer<String> openScreen,
        Predicate<String> invokeAction,
        Consumer<String> openPaletteWithCommand
    ) {
        if (panel == null) return;
        switch (panel) {
            case TARGET -> inspector.drawTarget(st, openScreen);
            case REGION_INFO -> inspector.drawRegionInfo(st, openScreen);
            case ENTITY_MANAGER -> entities.drawSelected(st, openScreen);
            case IO -> library.drawIo(openScreen);
            case CLIPBOARD -> library.drawClipboard(st, openScreen);
            case HISTORY -> history.draw(st, openScreen, openPaletteWithCommand);
            case WORLD -> world.draw(st, visibleControlIds);
            case MONITORING -> monitoring.draw(visibleControlIds, invokeAction);
            case AI -> ai.draw(st, openScreen);
            default -> ImGuiWidgets.paragraph(txt(panel.id));
        }
    }
}
