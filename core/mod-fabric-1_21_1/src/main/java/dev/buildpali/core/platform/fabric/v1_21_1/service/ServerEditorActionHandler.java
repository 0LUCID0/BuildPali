package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.ErosionBrush;
import dev.buildpali.core.logic.brush.PatternSphereBrush;
import dev.buildpali.core.logic.brush.RaiseBrush;
import dev.buildpali.core.logic.brush.SmoothBrush;
import dev.buildpali.core.logic.brush.SphereBrush;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.CylinderShape;
import dev.buildpali.core.logic.shape.DomeShape;
import dev.buildpali.core.logic.shape.EllipsoidShape;
import dev.buildpali.core.logic.shape.PyramidShape;
import dev.buildpali.core.logic.shape.SphereShape;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushApplyExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Server-side handler for {@link EditorActionPayload} — the editor GUI's
 * interactive tools (AXIOM-style). Nothing here goes through the {@code /bp}
 * command parser; edits run against the engine directly and are recorded to
 * history (non-destructive).
 */
public final class ServerEditorActionHandler {

    private static final Logger LOGGER = Logger.getLogger(ServerEditorActionHandler.class.getName());
    private static final long MIN_INTERVAL_MS = 40L;
    private static final Map<UUID, Long> LAST_MS = new ConcurrentHashMap<>();

    private ServerEditorActionHandler() {}

    public static void handle(ServerPlayerEntity player, EditorActionPayload p) {
        if (player == null || p == null) return;
        try {
            String action = p.action() == null ? "" : p.action();

            // Whole-selection / clipboard operations: the GUI sends a semantic
            // packet (never a chat command); we run the matching /bp handler as
            // the player. The command's own permission node gates it.
            if ("op".equals(p.tool())) {
                runOp(player, action, p);
                return;
            }

            // Positional generation tools (viewport click/drag): biome column / tree
            if ("biome".equals(p.tool()) || "tree".equals(p.tool())) {
                if (throttled(player)) return;
                String blk = p.block() == null ? "" : p.block().trim();
                if (blk.isEmpty()) return;
                BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
                String cmd;
                if ("tree".equals(p.tool())) {
                    cmd = "gen tree " + blk + " " + c.getX() + " " + c.getY() + " " + c.getZ();
                } else {
                    // /bp gen generatebiome's <biome> arg is a bare word (no ':'), and
                    // ShapeBiomeGhostHelper re-adds the minecraft: namespace itself.
                    String biome = blk.startsWith("minecraft:") ? blk.substring("minecraft:".length()) : blk;
                    int rad = Math.clamp(p.radius(), 0, 32);
                    cmd = "gen generatebiome " + biome + " " + c.getX() + " " + c.getY() + " " + c.getZ() + " " + rad;
                }
                var srv = player.getServer();
                if (srv != null) srv.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
                return;
            }

            if (!PermissionService.hasPermission(player.getCommandSource(), "buildpali.brush", 2)) return;
            switch (action) {
                case "stroke_begin" -> EditorStrokeSession.begin(player);
                case "stroke_end"   -> EditorStrokeSession.end(player);
                case "configure"    -> configure(player, p);
                case "sel_pos1"     -> setSel(player, p, 1);
                case "sel_pos2"     -> setSel(player, p, 2);
                case "apply"        -> {
                    if (throttled(player)) return;
                    if ("shape".equals(p.tool())) applyShape(player, p);
                    else applyBrush(player, p);
                }
                default -> { /* ignore */ }
            }
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "editor action failed", e);
        }
    }

    private static void runOp(ServerPlayerEntity player, String op, EditorActionPayload p) {
        String block = p.block() == null ? "" : p.block().trim();
        String dir   = p.brushType() == null ? "" : p.brushType().trim();
        String mask  = p.mask() == null ? "" : p.mask().trim();
        int amt      = Math.max(1, p.amount());

        String cmd = switch (op) {
            case "set", "fill"    -> block.isEmpty() ? null : "edit set " + block;
            case "replace"        -> (block.isEmpty() || mask.isEmpty()) ? null : "edit replace " + mask + " " + block;
            case "walls"          -> block.isEmpty() ? null : "edit walls " + block;
            case "faces"          -> block.isEmpty() ? null : "edit faces " + block;
            case "overlay"        -> block.isEmpty() ? null : "edit overlay " + block;
            case "naturalize"     -> "edit naturalize";
            case "hollow"         -> "edit hollow " + amt;
            case "smooth"         -> "edit smooth " + amt;
            case "deform"         -> block.isEmpty() ? null : "edit deform " + block;
            case "stack"          -> "edit stack " + amt + " " + (dir.isEmpty() ? "up" : dir);
            case "move"           -> "edit move " + amt + " " + (dir.isEmpty() ? "up" : dir);
            case "clone"          -> "edit clone " + amt + " " + (dir.isEmpty() ? "up" : dir);
            case "count"          -> block.isEmpty() ? null : "edit count " + block;
            case "distr"          -> "edit distr";
            case "expand"         -> "sel expand " + amt + (dir.isEmpty() ? "" : " " + dir);
            case "contract"       -> "sel contract " + amt + (dir.isEmpty() ? "" : " " + dir);
            case "sel_shift"      -> "sel shift " + amt + (dir.isEmpty() ? "" : " " + dir);
            case "sel_clear"      -> "sel clear";
            case "sel_union"      -> "sel union";
            case "sel_intersect"  -> "sel intersect";
            case "sel_subtract"   -> "sel subtract";
            case "sel_mode"       -> dir.isEmpty() ? null : "sel mode " + dir;
            case "hpos1"          -> "sel hpos1";
            case "hpos2"          -> "sel hpos2";
            case "copy"           -> "clip copy";
            case "cut"            -> "clip cut";
            case "paste"          -> "clip paste";
            case "rotate"         -> "clip rotate " + p.amount();
            case "flip"           -> "clip flip " + (dir.isEmpty() ? "x" : dir);
            default               -> null;
        };
        if (cmd == null) return;
        var server = player.getServer();
        if (server == null) return;
        server.getCommandManager().executeWithPrefix(player.getCommandSource(), "/bp " + cmd);
    }

    private static void setSel(ServerPlayerEntity player, EditorActionPayload p, int which) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        if (which == 1) {
            dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.setPlayerPos1(player.getUuidAsString(), pos);
        } else {
            dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod.setPlayerPos2(player.getUuidAsString(), pos);
        }
    }

    private static boolean throttled(ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        Long last = LAST_MS.put(player.getUuid(), now);
        return last != null && (now - last) < MIN_INTERVAL_MS;
    }

    private static void configure(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        BrushTool brush = makeBrush(p);
        if (brush != null) {
            brush.setMask(p.mask() == null || p.mask().isBlank() ? null : p.mask());
            mgr.bindBrush(player.getUuidAsString(), BrushCommandExecutor.GUI_BRUSH_ITEM, brush);
        }
    }

    private static BrushTool makeBrush(EditorActionPayload p) {
        int r = Math.clamp(p.radius(), 1, 32);
        int amt = Math.clamp(p.amount(), 1, 32);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();
        return switch (p.brushType() == null ? "sphere" : p.brushType()) {
            case "smooth"  -> new SmoothBrush(r);
            case "erosion" -> new ErosionBrush(r);
            case "raise"   -> new RaiseBrush(r, amt);
            case "lower"   -> new RaiseBrush(r, -amt);
            case "pattern" -> {
                try {
                    yield new PatternSphereBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock), false);
                } catch (Exception e) {
                    yield new SphereBrush(r, new FabricBlockImpl("stone"), false);
                }
            }
            // "replace" == sphere + mask (mask = the "from" block, set in configure())
            default        -> new SphereBrush(r, new FabricBlockImpl(block), false);
        };
    }

    private static void applyBrush(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        String playerId = player.getUuidAsString();
        BrushTool brush = mgr.getPlayerBrush(playerId, BrushCommandExecutor.GUI_BRUSH_ITEM);
        if (brush == null) return;
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BrushApplyExecutor.applyAt(player, brush, BlockPos3i.of(c.getX(), c.getY(), c.getZ()), p.mask());
    }

    private static void applyShape(ServerPlayerEntity player, EditorActionPayload p) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        int r = Math.clamp(p.radius(), 1, 64);
        int h = Math.clamp(p.amount(), 1, 128);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();

        Shape shape = switch (p.brushType() == null ? "sphere" : p.brushType()) {
            case "dome"      -> new DomeShape(r, false, "up", pos);
            case "cylinder"  -> new CylinderShape(r, h, false, pos);
            case "cone"      -> new dev.buildpali.core.logic.shape.ConeShape(r, h, false, pos);
            case "pyramid"   -> new PyramidShape(r, r, false, pos);
            case "ellipsoid" -> new EllipsoidShape(r, r, r, false, pos);
            default          -> new SphereShape(r, false, pos);
        };

        dev.buildpali.api.edit.pattern.Pattern pattern;
        try {
            pattern = PatternParser.parse(block, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            return;
        }
        final dev.buildpali.api.edit.pattern.Pattern fp = pattern;
        SessionEditRunner.apply(player, session ->
            shape.generatePositions().forEach(sp -> session.setBlockWithPattern(sp, fp)));
    }
}
