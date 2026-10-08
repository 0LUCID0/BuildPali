package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The left activity bar's groups - none now: the quick tools took every left panel in (tools, the selection work and
 * its sections, the pattern editor for the palette). Kept for the panel-to-place mapping. Formerly the selection and its mask, the palette (blocks and their patterns). The quick tools come first,
 * apart from these (the left dock's own view). {@link RightActivity} holds what you look at and keep: the inspector,
 * the library, the world and its jobs, the AI. Every panel belongs to exactly one group of the two.
 */
public enum LeftActivity {
    ;   // no groups any more: the left dock is the quick tools (see quickToolMenu, workSection, opensPatternEditor)

    public final String titleKey;
    public final Identifier icon;
    public final DockablePanel.PanelType primaryPanel;
    private final Set<DockablePanel.PanelType> panelTypes;

    LeftActivity(String titleKey, Identifier icon, DockablePanel.PanelType primaryPanel, DockablePanel.PanelType... types) {
        this.titleKey = titleKey;
        this.icon = icon;
        this.primaryPanel = primaryPanel;
        this.panelTypes = new LinkedHashSet<>(Arrays.asList(types));
    }

    public boolean matches(DockablePanel.PanelType type) {
        return type != null && panelTypes.contains(type);
    }

    public List<DockablePanel.PanelType> getPanelTypes() {
        return new ArrayList<>(panelTypes);
    }

    /** The left group {@code type} belongs to, or null if it's a right panel. */
    public static LeftActivity fromPanelType(DockablePanel.PanelType type) {
        if (type != null) {
            for (LeftActivity act : values()) {
                if (act.matches(type)) return act;
            }
        }
        return null;
    }

    /**
     * The panels the quick tools took in - the brushes, shapes, terrain sculpting, generating - and the tool menu each
     * now opens: asking for one of them shows the quick tools with that menu. Null for any other panel.
     */
    public static BuildPaliOwoMainScreen.LeftToolMenu quickToolMenu(DockablePanel.PanelType type) {
        if (type == null) return null;
        return switch (type) {
            case BRUSH -> BuildPaliOwoMainScreen.LeftToolMenu.BRUSH_SCULPT;
            case SHAPE -> BuildPaliOwoMainScreen.LeftToolMenu.SHAPE_STAMP;
            case TERRAIN -> BuildPaliOwoMainScreen.LeftToolMenu.TERRAIN;
            case GENERATE -> BuildPaliOwoMainScreen.LeftToolMenu.GENERATE;
            case BIOME -> BuildPaliOwoMainScreen.LeftToolMenu.BIOME;
            case SELECTION, MASK, OPERATIONS, OBJECT, GRADIENT_BUILDER, COLOR_FILTER, PROPERTY_FILTER,
                 INVENTORY, CREATIVE, PALETTE_MANAGER, CUSTOM_COLLECTION, PATTERN -> BuildPaliOwoMainScreen.LeftToolMenu.EDIT_CORE;
            default -> null;
        };
    }

    /** The section of the quick tools' selection work a panel became (its header's lang key), or null. */
    public static String workSection(DockablePanel.PanelType type) {
        if (type == null) return null;
        return switch (type) {
            case SELECTION -> "gui.work.selection";
            case OPERATIONS -> "gui.work.fill";
            case MASK -> "gui.work.mask";
            case OBJECT -> "gui.panel.object.header";
            case GRADIENT_BUILDER -> "gui.panel.gradient.header";
            case COLOR_FILTER -> "gui.panel.color.header";
            case PROPERTY_FILTER -> "gui.panel.prop_filter.header";
            default -> null;
        };
    }

    /** The palette panels: the pattern editor took them in (the catalog, favourites, ready-made patterns). */
    public static boolean opensPatternEditor(DockablePanel.PanelType type) {
        return type == DockablePanel.PanelType.INVENTORY || type == DockablePanel.PanelType.CREATIVE
            || type == DockablePanel.PanelType.PALETTE_MANAGER || type == DockablePanel.PanelType.CUSTOM_COLLECTION
            || type == DockablePanel.PanelType.PATTERN;
    }

    /** Whether {@code type} opens in the left dock (in a group's panel, or as the quick tools). */
    public static boolean isLeft(DockablePanel.PanelType type) {
        return fromPanelType(type) != null || quickToolMenu(type) != null;
    }
}
