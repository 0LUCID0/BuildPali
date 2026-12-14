package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;

import java.util.List;

/**
 * The server's limits as the editor uses them: the radius limits (BuildPaliConfig, by cost), the volume, clipboard
 * and history sizes. The edits the editor sends are held to them here, and the editor asks for them (a "limits"
 * registry reply) so its sliders and Ctrl+wheel stop where the server does.
 */
public final class EditLimits {

    private EditLimits() {}

    private static BuildPaliConfig cfg() {
        try {
            return BuildPaliCoreFabricMod.getConfig();
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static int brushRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxBrushRadius() : 64;
    }

    public static int searchRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxSearchRadius() : 128;
    }

    public static int workloadRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxWorkloadRadius() : 256;
    }

    public static int shapeRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxShapeRadius() : 64;
    }

    public static int biomeRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxBiomeRadius() : 64;
    }

    /** The reply to the editor's "limits" request: "name=value" lines. */
    public static List<String> lines() {
        BuildPaliConfig c = cfg();
        return List.of(
            "brush_radius=" + brushRadius(),
            "search_radius=" + searchRadius(),
            "workload_radius=" + workloadRadius(),
            "shape_radius=" + shapeRadius(),
            "biome_radius=" + biomeRadius(),
            "max_volume=" + (c != null ? c.getMaxSelectionVolume() : 10_000_000),
            "clipboard_max=" + (c != null ? c.getClipboardMaxBlocks() : 500_000),
            "history_max=" + (c != null ? c.getHistoryMaxSize() : 20),
            "undo_max=" + (c != null ? c.getHistoryMaxUndoCount() : 20),
            "land_protection=" + (c != null && c.isLandProtection() ? 1 : 0));
    }
}
