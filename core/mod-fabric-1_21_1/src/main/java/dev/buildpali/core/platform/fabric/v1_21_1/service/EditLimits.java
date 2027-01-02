package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.logic.permission.GroupLimits;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The server's limits as the editor uses them: the radius limits (BuildPaliConfig, by cost), the volume, clipboard
 * and history sizes. The edits the editor sends are held to them here, and the editor asks for them (a "limits"
 * registry reply) so its sliders and Ctrl+wheel stop where the server does. A player in a group of the config's
 * {@code groupLimits} (permission {@code buildpali.limits.<group>}) has that group's limits instead: ask {@link #of}.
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

    private static int brushRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxBrushRadius() : 64;
    }

    private static int searchRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxSearchRadius() : 128;
    }

    private static int workloadRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxWorkloadRadius() : 256;
    }

    private static int shapeRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxShapeRadius() : 64;
    }

    private static int biomeRadius() {
        BuildPaliConfig c = cfg();
        return c != null ? c.getMaxBiomeRadius() : 64;
    }

    /** No limit: only a group limits the blocks of one edit and the jobs at once. */
    public static final int NONE = Integer.MAX_VALUE;

    /** What a player in no group has. */
    private static GroupLimits.Resolved defaults() {
        BuildPaliConfig c = cfg();
        return new GroupLimits.Resolved(
            NONE,
            brushRadius(),
            shapeRadius(),
            searchRadius(),
            workloadRadius(),
            biomeRadius(),
            c != null ? c.getHistoryMaxUndoCount() : 20,
            NONE
        );
    }

    /** Effective limits for {@code player}, taking the largest value across matching {@code buildpali.limits.<group>} nodes. */
    public static GroupLimits.Resolved of(ServerPlayerEntity player) {
        return player == null ? defaults() : of(player.getCommandSource());
    }

    /** The groups with limits of their own. */
    public static List<String> groups() {
        BuildPaliConfig c = cfg();
        return c == null ? List.of() : c.getGroupLimits().keySet().stream().map(String::trim).toList();
    }

    /** Effective limits for {@code source}, taking the largest value across matching {@code buildpali.limits.<group>} nodes. */
    public static GroupLimits.Resolved of(ServerCommandSource source) {
        BuildPaliConfig c = cfg();
        Map<String, GroupLimits.Entry> groups = c != null ? c.getGroupLimits() : Map.of();
        if (source == null || groups.isEmpty()) return defaults();
        // no group would mean no limit, for a player whose group is not known
        if (PermissionService.unknown(source)) return new GroupLimits.Resolved(0, 0, 0, 0, 0, 0, defaults().maxUndoSteps(), 0);
        return GroupLimits.resolve(defaults(), groups,
            node -> PermissionService.hasPermission(source, node, PermissionService.NO_LEVEL));
    }

    /**
     * How many steps to undo {@code sourceId} keeps. Away players are asked for at the next start and when a job of
     * theirs ends late: nobody can tell their group then, so they keep as many as any group may.
     */
    public static int undoSteps(MinecraftServer server, String sourceId) {
        GroupLimits.Resolved all = defaults();
        BuildPaliConfig c = cfg();
        if (c == null || c.getGroupLimits().isEmpty()) return all.maxUndoSteps();
        ServerPlayerEntity player = server == null ? null : playerOf(server, sourceId);
        if (player != null) return of(player).maxUndoSteps();
        return Math.max(all.maxUndoSteps(), GroupLimits.resolve(all, c.getGroupLimits(), node -> true).maxUndoSteps());
    }

    private static ServerPlayerEntity playerOf(MinecraftServer server, String sourceId) {
        try {
            return server.getPlayerManager().getPlayer(UUID.fromString(sourceId));
        } catch (IllegalArgumentException notAPlayer) {
            return null;
        }
    }

    /**
     * Whether the group of {@code source} forbids this edit: more blocks than one edit may have ({@code blocks}), or as
     * many jobs as it may have are running or waiting ({@code jobs}, without this one). The player is told which limit.
     */
    public static boolean refuses(ServerCommandSource source, long blocks, int jobs) {
        GroupLimits.Resolved limits = of(source);
        if (blocks > limits.maxBlocksPerEdit()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.limit.blocks",
                "blocks", String.valueOf(blocks), "max", String.valueOf(limits.maxBlocksPerEdit())));
            return true;
        }
        if (jobs >= limits.maxJobs()) {
            source.sendError(BuildPaliCoreFabricMod.msg("msg.limit.jobs", "max", String.valueOf(limits.maxJobs())));
            return true;
        }
        return false;
    }

    /** The reply to the editor's "limits" request: "name=value" lines. */
    public static List<String> lines(ServerPlayerEntity player) {
        BuildPaliConfig c = cfg();
        GroupLimits.Resolved own = of(player);
        return List.of(
            "brush_radius=" + own.maxBrushRadius(),
            "search_radius=" + own.maxSearchRadius(),
            "workload_radius=" + own.maxWorkloadRadius(),
            "shape_radius=" + own.maxShapeRadius(),
            "biome_radius=" + own.maxBiomeRadius(),
            "max_volume=" + (own.maxBlocksPerEdit() != NONE ? own.maxBlocksPerEdit() : c != null ? c.getMaxSelectionVolume() : 10_000_000),
            "clipboard_max=" + (c != null ? c.getClipboardMaxBlocks() : 500_000),
            "history_max=" + (c != null ? c.getHistoryMaxSize() : 20),
            "undo_max=" + own.maxUndoSteps(),
            "max_jobs=" + (own.maxJobs() != NONE ? own.maxJobs() : c != null ? c.getMaxConcurrentJobs() : 4),
            "land_protection=" + (c != null && c.isLandProtection() ? 1 : 0));
    }
}
