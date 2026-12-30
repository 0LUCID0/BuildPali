package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.permission.GroupLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Map;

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

    /** Server-wide default limits before any {@code buildpali.limits.<group>} override. */
    public static GroupLimits.Resolved defaults() {
        BuildPaliConfig c = cfg();
        return new GroupLimits.Resolved(
            c != null ? c.getMaxSelectionVolume() : 10_000_000,
            brushRadius(),
            shapeRadius(),
            searchRadius(),
            workloadRadius(),
            biomeRadius(),
            c != null ? c.getHistoryMaxUndoCount() : 20,
            c != null ? c.getMaxConcurrentJobs() : 4
        );
    }

    /** Effective limits for {@code player}, taking the largest value across matching {@code buildpali.limits.<group>} nodes. */
    public static GroupLimits.Resolved forPlayer(ServerPlayerEntity player) {
        return player == null ? defaults() : forSource(player.getCommandSource());
    }

    /** Effective limits for {@code source}, taking the largest value across matching {@code buildpali.limits.<group>} nodes. */
    public static GroupLimits.Resolved forSource(ServerCommandSource source) {
        BuildPaliConfig c = cfg();
        Map<String, GroupLimits.Entry> groups = c != null ? c.getGroupLimits() : Map.of();
        if (source == null || groups.isEmpty()) return defaults();
        return GroupLimits.resolve(defaults(), groups,
            node -> PermissionService.hasPermission(source, node, PermissionService.NO_LEVEL));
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
            "max_jobs=" + (c != null ? c.getMaxConcurrentJobs() : 4),
            "land_protection=" + (c != null && c.isLandProtection() ? 1 : 0));
    }
}
