package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.activity;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.dock.PanelIcons;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The right activity bar's groups: what you look at and keep - the inspector, the library, the world and its jobs,
 * the AI. {@link LeftActivity} holds what you make with; every panel belongs to exactly one group of the two.
 */
public enum RightActivity {
    INSPECTOR("gui.activity.inspector", PanelIcons.of(DockablePanel.PanelType.PROPERTIES), DockablePanel.PanelType.PROPERTIES,
        DockablePanel.PanelType.PROPERTIES, DockablePanel.PanelType.BLOCK_STATE_INSPECTOR,
        DockablePanel.PanelType.BLOCK_VIEWPORT_3D, DockablePanel.PanelType.NBT_EDITOR,
        DockablePanel.PanelType.REGION_INFO, DockablePanel.PanelType.BLOCK_HISTORY,
        DockablePanel.PanelType.ENTITY_MANAGER),
    LIBRARY("gui.activity.library", PanelIcons.of(DockablePanel.PanelType.IO), DockablePanel.PanelType.IO,
        DockablePanel.PanelType.IO, DockablePanel.PanelType.CLIPBOARD,
        DockablePanel.PanelType.HISTORY, DockablePanel.PanelType.RECIPE_VIEWER),
    WORLD_JOBS("gui.activity.world_jobs", PanelIcons.of(DockablePanel.PanelType.WORLD), DockablePanel.PanelType.WORLD,
        DockablePanel.PanelType.WORLD, DockablePanel.PanelType.MONITORING),
    AI("gui.activity.ai", PanelIcons.of(DockablePanel.PanelType.AI), DockablePanel.PanelType.AI,
        DockablePanel.PanelType.AI);

    public final String titleKey;
    public final Identifier icon;
    public final DockablePanel.PanelType primaryPanel;
    private final Set<DockablePanel.PanelType> panelTypes;

    RightActivity(String titleKey, Identifier icon, DockablePanel.PanelType primaryPanel, DockablePanel.PanelType... types) {
        this.titleKey = titleKey;
        this.icon = icon;
        this.primaryPanel = primaryPanel;
        this.panelTypes = new LinkedHashSet<>(Arrays.asList(types));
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
