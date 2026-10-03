package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The left activity bar's groups: what you make with, near the hotbar - the studio (operations, biomes, objects),
 * the selection and its mask, the palette (blocks and their patterns). The quick tools come first,
 * apart from these (the left dock's own view). {@link RightActivity} holds what you look at and keep: the inspector,
 * the library, the world and its jobs, the AI. Every panel belongs to exactly one group of the two.
 */
public enum LeftActivity {
    STUDIO("gui.activity.studio", GuiIconResources.BRUSH, DockablePanel.PanelType.OPERATIONS,
        DockablePanel.PanelType.OPERATIONS, DockablePanel.PanelType.OBJECT),
    SELECTION("gui.activity.selection", GuiIconResources.icon16("selection"), DockablePanel.PanelType.SELECTION,
        DockablePanel.PanelType.SELECTION, DockablePanel.PanelType.MASK),
    PALETTE("gui.activity.palette", GuiIconResources.PALETTE, DockablePanel.PanelType.INVENTORY,
        DockablePanel.PanelType.INVENTORY, DockablePanel.PanelType.CREATIVE, DockablePanel.PanelType.PALETTE_MANAGER,
        DockablePanel.PanelType.CUSTOM_COLLECTION, DockablePanel.PanelType.GRADIENT_BUILDER,
        DockablePanel.PanelType.PATTERN, DockablePanel.PanelType.COLOR_FILTER, DockablePanel.PanelType.PROPERTY_FILTER);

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
            default -> null;
        };
    }

    /** Whether {@code type} opens in the left dock (in a group's panel, or as the quick tools). */
    public static boolean isLeft(DockablePanel.PanelType type) {
        return fromPanelType(type) != null || quickToolMenu(type) != null;
    }
}
