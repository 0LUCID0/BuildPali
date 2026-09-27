package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 우측 액티비티 바 항목 및 연관 패널 타입 정의.
 */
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
