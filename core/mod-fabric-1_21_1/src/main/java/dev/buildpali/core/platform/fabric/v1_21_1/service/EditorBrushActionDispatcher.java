package dev.buildpali.core.platform.fabric.v1_21_1.service;

import dev.buildpali.core.platform.fabric.v1_21_1.io.FabricWorldAccess;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import net.minecraft.util.math.Direction;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import java.util.Set;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.HashMap;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import dev.buildpali.core.platform.fabric.v1_21_1.world.SliceTurn;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import dev.buildpali.api.world.Block;
import java.util.WeakHashMap;
import java.util.LinkedHashMap;
import java.util.Collections;
import dev.buildpali.core.logic.edit.terrain.TerrainScatter;
import dev.buildpali.core.platform.fabric.v1_21_1.service.history.LastToolEdit;
import dev.buildpali.core.logic.edit.ImagePalette;
import dev.buildpali.core.logic.edit.paint.BlockPicture;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.EditorStrokeSession;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.shape.Shape;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.brush.BlendBrush;
import dev.buildpali.core.logic.brush.BrushManager;
import dev.buildpali.core.logic.brush.BrushTool;
import dev.buildpali.core.logic.brush.CatenaryBrush;
import dev.buildpali.core.logic.brush.CylinderBrush;
import dev.buildpali.core.logic.brush.DeformBrush;
import dev.buildpali.core.logic.brush.DrawBrush;
import dev.buildpali.core.logic.brush.ErosionBrush;
import dev.buildpali.core.logic.brush.FillBrush;
import dev.buildpali.core.logic.brush.FlattenBrush;
import dev.buildpali.core.logic.brush.FluidBrush;
import dev.buildpali.core.logic.brush.GravityBrush;
import dev.buildpali.core.logic.brush.HeightmapBrush;
import dev.buildpali.core.logic.brush.ImageBrush;
import dev.buildpali.core.logic.brush.LayerBrush;
import dev.buildpali.core.logic.brush.MeltBrush;
import dev.buildpali.core.logic.brush.MorphBrush;
import dev.buildpali.core.logic.brush.NoiseBrush;
import dev.buildpali.core.logic.brush.PaintBrush;
import dev.buildpali.core.logic.brush.RaiseBrush;
import dev.buildpali.core.logic.brush.RecursiveBrush;
import dev.buildpali.core.logic.brush.RoughenBrush;
import dev.buildpali.core.logic.brush.ScatterBrush;
import dev.buildpali.core.logic.brush.ScriptBrush;
import dev.buildpali.core.logic.brush.ShatterBrush;
import dev.buildpali.core.logic.brush.SmoothBrush;
import dev.buildpali.core.logic.brush.SnowBrush;
import dev.buildpali.core.logic.brush.SnowSmoothBrush;
import dev.buildpali.core.logic.brush.SphereBrush;
import dev.buildpali.core.logic.brush.StencilBrush;
import dev.buildpali.core.logic.brush.SurfaceBrush;
import dev.buildpali.core.logic.brush.SurfaceSplineBrush;
import dev.buildpali.core.logic.brush.WeldBrush;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.EditorShapes;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushApplyExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.BrushCommandExecutor;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.FeatureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.PullBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.StructureBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SweepBrush;
import dev.buildpali.core.platform.fabric.v1_21_1.network.EditorActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockImpl;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ModClients;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Carries out the GUI editor's brush actions: builds and binds brushes, applies strokes and shapes, and places text.
 */
public final class EditorBrushActionDispatcher {

    /** Applies a player may send: one per this many ms on average, a few at once when they arrive bunched. */
    private static final long MIN_INTERVAL_MS = 40L;
    private static final int BUNCH = 4;
    /** Cells a side of the image brush's preview at most (six letters each). */
    private static final int IMAGE_PREVIEW_SIDE = 64;
    /** When each player's applies so far are paid off, at one per {@link #MIN_INTERVAL_MS}. */
    private static final Map<UUID, Long> PAID_AT = new ConcurrentHashMap<>();

    /** Clears per-player rate-limit timestamp on disconnect. */
    public static void forget(UUID playerId) {
        if (playerId != null) PAID_AT.remove(playerId);
    }

    private EditorBrushActionDispatcher() {}

    static boolean throttled(ServerPlayerEntity player) {
        if (LastToolEdit.runningFor(player)) return false;
        long paid = paidAfter(PAID_AT.getOrDefault(player.getUuid(), 0L), System.currentTimeMillis());
        if (paid < 0) return true;
        PAID_AT.put(player.getUuid(), paid);
        return false;
    }

    /**
     * When one more apply at {@code now} is paid off, or -1 when it is one too many. A plain gap between two applies
     * dropped a stroke's last dab, which the editor sends the moment the button is let go.
     */
    static long paidAfter(long paidAt, long now) {
        long next = Math.max(paidAt, now) + MIN_INTERVAL_MS;
        return next - now > BUNCH * MIN_INTERVAL_MS ? -1 : next;
    }

    static void handleBrush(ServerPlayerEntity player, EditorActionPayload p) {
        String action = p.action() == null ? "" : p.action();
        switch (action) {
            case "stroke_begin" -> EditorStrokeSession.begin(player);
            case "stroke_end"   -> EditorStrokeSession.end(player);
            case "configure"    -> configure(player, p);
            case "sel_pos1"     -> EditorOpActionDispatcher.setSel(player, p, 1);
            case "sel_pos2"     -> EditorOpActionDispatcher.setSel(player, p, 2);
            case "apply"        -> {
                if (throttled(player)) return;
                LastToolEdit.dabbed(player, p);
                if ("shape".equals(p.tool())) applyShape(player, p);
                else applyBrush(player, p);
            }
            default -> { /* ignore */ }
        }
    }

    /** Sends the picture again after what it may paint with changed ({@code mask texture}, the player's block colours). */
    public static void refreshImagePreview(ServerPlayerEntity player) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr != null && mgr.getPlayerBrush(player.getUuidAsString(), BrushCommandExecutor.GUI_BRUSH_ITEM) instanceof ImageBrush image) {
            sendImagePreview(player, image);
        }
    }

    private static void sendImagePreview(ServerPlayerEntity player, ImageBrush brush) {
        List<String> rows = brush == null ? List.of() : brush.preview(player.getUuidAsString(), IMAGE_PREVIEW_SIDE);
        ModClients.send(player, new SelectionCustomPayloads.RegistryIdsPayload("image_brush", rows));
    }

    /** Whether the brush can be made or the shape's pattern read; a brush that cannot says why. */
    static boolean canDo(ServerPlayerEntity player, EditorActionPayload p) {
        if ("configure".equals(p.action())) {
            if (makeBrush(player, p) != null) return true;
            configure(player, p);
            return false;
        }
        if (!"shape".equals(p.tool()) || !"apply".equals(p.action())) return true;
        try {
            PatternParser.parse(p.block() == null || p.block().isBlank() ? "stone" : p.block(), ShapeBlockResolver::resolveBlock);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static void configure(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        BrushTool brush = makeBrush(player, p);
        if (brush == null && "script".equals(p.brushType())) {
            String b = p.block() == null ? "" : p.block();
            Object why = ScriptBrush.checkError(b.indexOf('|') < 0 ? b : b.substring(b.indexOf('|') + 1));
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.script.bad", "reason", why != null ? why : BuildPaliCoreFabricMod.getLocalizedString("msg.brush.script.bad_pattern")), true);
        }
        if (brush == null && "heightmap".equals(p.brushType())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.heightmap.no_image", "name", p.block().split("\\|")[0]), true);
        }
        if (brush == null && "image".equals(p.brushType())) {
            try {
                ImagePalette.named(p.block().split("\\|", 3)[2]);
            } catch (RuntimeException e) {   // the palette is what was wrong
                player.sendMessage(BuildPaliCoreFabricMod.msg("msg.error", "message", e), true);
            }
        }
        if ("image".equals(p.brushType())) {   // what it will paint, for the editor's options; no lines when it can't
            sendImagePreview(player, brush instanceof ImageBrush image ? image : null);
        }
        if (brush == null && "deform".equals(p.brushType())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.brush.deform.bad", "expr", p.block()), true);
        }
        if (brush == null && "draw".equals(p.brushType())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg( "msg.error", "message", BuildPaliCoreFabricMod.getLocalizedString("msg.brush.draw.bad_pattern", "pattern", p.block())), true);
        }
        if (brush != null) {
            String mask = p.mask() == null || p.mask().isBlank() ? null : p.mask();
            // the replace brush changes blocks that are there: with no mask of its own, the blocks that exist. It was a
            // plain sphere without one, filling the air too - painting with "replace" built a ball.
            if (mask == null && "replace".equals(p.brushType())) mask = "notair()";
            brush.setMask(mask);
            mgr.bindBrush(player.getUuidAsString(), BrushCommandExecutor.GUI_BRUSH_ITEM, brush);
            MADE_FROM.put(brush, new Turns(p, new HashMap<>()));
        }
    }

    static BrushTool makeBrush(ServerPlayerEntity player, EditorActionPayload p) {
        return makeBrush(player, p, SliceTurn.NONE);
    }

    /** The brush {@code p} asks for; the blocks its pattern names are turned by {@code turn}. */
    private static BrushTool makeBrush(ServerPlayerEntity player, EditorActionPayload p, SliceTurn turn) {
        PatternParser.BlockResolver blocks = turned(turn);
        int r = Math.clamp(p.radius(), 0, EditLimits.of(player).maxBrushRadius());   // the server's brush limit (config)
        int amt = Math.clamp(p.amount(), 1, 32);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();
        return switch (p.brushType() == null ? "sphere" : p.brushType()) {
            case "smooth"  -> new SmoothBrush(r);
            case "erode"   -> new ErosionBrush(r);
            case "raise"   -> new RaiseBrush(r, amt);
            case "lower"   -> new RaiseBrush(r, -amt);
            case "flatten" -> new FlattenBrush(r, amt);
            case "paint"   -> new PaintBrush(r, named(block, turn));
            case "scatter"  -> {   // ground|all : edge : pattern
                String[] sp = block.split(":", 3);
                TerrainScatter.Cells cells = TerrainScatter.Cells.of(sp[0]);
                if (cells == null || sp.length < 3 || !sp[1].matches("\\d{1,4}")) yield null;
                yield new ScatterBrush(r, named(sp[2], turn), Math.clamp(p.amount(), 1, 100) / 100.0, cells, Integer.parseInt(sp[1]));
            }
            case "fill"     -> new FillBrush(r, named(block, turn), Math.clamp(p.amount(), 1, 32));
            case "cyl"      -> new CylinderBrush(r, Math.clamp(p.amount(), 1, 64), named(block, turn), false);
            case "snow"     -> {   // a layer of snow on what is open to the sky (it had no snow block: it placed nothing)
                SnowBrush b = new SnowBrush(r);
                b.setMaterial(new FabricBlockImpl("minecraft:snow"));
                yield b;
            }
            case "gravity"  -> new GravityBrush(r);
            case "noise"    -> {   // the amount is how high (and deep) the bumps go; a bump about the radius wide (at the
                // command's 10-block bumps a small brush only lifted or sank its patch whole)
                NoiseBrush b = new NoiseBrush(r, "perlin", 10.0 / r);
                b.setHeight(amt);
                yield b;
            }
            case "layer"    -> new LayerBrush(r, named(block, turn));
            case "blend" -> new BlendBrush(r);
            case "weld" -> new WeldBrush(r);
            case "melt" -> new MeltBrush(r);
            case "roughen" -> RoughenBrush.fromSpec(r, block);
            case "fluid" -> FluidBrush.fromSpec(r, block);
            case "pull" -> new PullBrush(r);
            case "stencil" -> {
                String[] sp = block.split("\\|");
                try {
                    yield new StencilBrush(r, PatternParser.parsePerCell(sp[0].trim(), blocks),
                        sp.length > 1 ? sp[1].trim() : "", Heightmaps.load(sp.length > 1 ? sp[1].trim() : ""),
                        sp.length > 2 && "white".equalsIgnoreCase(sp[2].trim()));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "surface" -> {
                try {
                    yield new SurfaceBrush(r, PatternParser.parsePerCell(block, blocks));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "catenary" -> {
                try {
                    yield new CatenaryBrush(PatternParser.parsePerCell(block, blocks),
                        Math.clamp(p.amount(), 100, 1000) / 100.0, r - 1, false, false);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "shatter" -> {
                try {
                    yield new ShatterBrush(r, PatternParser.parsePerCell(block, blocks),
                        Math.clamp(p.amount(), 2, 64));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "image" -> {
                try {
                    // "file|dither|palette mask"
                    String[] picture = p.block().split("\\|", 3);
                    yield new ImageBrush(r, picture[0], Heightmaps.loadArgb(picture[0]),
                        BlockPicture.Mixing.of(picture[1]), ImagePalette.named(picture[2]));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "sweep" -> new SweepBrush(-1);
            case "surfacespline" -> {
                try {
                    yield new SurfaceSplineBrush(PatternParser.parsePerCell(block, blocks),
                        r - 1, 0.5);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "structure" -> new StructureBrush(r, p.block());
            case "recursive" -> {
                try {
                    yield new RecursiveBrush(r, PatternParser.parsePerCell(block, blocks));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "heightmap" -> {
                String[] hp = block.split("\\|");
                try {
                    var mode = hp.length > 1 ? HeightmapBrush.Mode.valueOf(hp[1].trim().toUpperCase(Locale.ROOT))
                        : HeightmapBrush.Mode.RAISE;
                    yield new HeightmapBrush(r, hp[0].trim(),
                        Heightmaps.load(hp[0].trim()), Math.clamp(p.amount(), 1, 64),
                        mode, hp.length > 2 && "rotate".equalsIgnoreCase(hp[2].trim()));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "deform" -> {
                try {
                    yield new DeformBrush(r, p.block());
                } catch (IllegalArgumentException e) {
                    yield null;
                }
            }
            case "fillgaps" -> MorphBrush.fillGaps(r);
            case "morph" -> {
                int[] m = {2, 1, 5, 1};
                String[] parts = block.split(":");
                for (int i = 0; i < Math.min(4, parts.length); i++) {
                    try { m[i] = Integer.parseInt(parts[i].trim()); } catch (NumberFormatException ignored) {}
                }
                yield new MorphBrush(r, m[0], m[1], m[2], m[3]);
            }
            case "snowsmooth" -> new SnowSmoothBrush(r, Math.clamp(p.amount(), 1, 10), 1);
            case "feature" -> new FeatureBrush(
                r, p.block() == null || p.block().isBlank() ? "minecraft:oak" : p.block(), Math.clamp(p.amount(), 1, 100));
            case "draw" -> {
                try {
                    yield new DrawBrush(r, PatternParser.parsePerCell(block, blocks));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "script" -> {
                int bar = block.indexOf('|');
                String pat = bar < 0 ? "stone" : block.substring(0, bar).trim();
                String expr = bar < 0 ? block : block.substring(bar + 1).trim();
                if (ScriptBrush.check(expr) != null) yield null;
                try {
                    yield new ScriptBrush(r,
                        PatternParser.parsePerCell(pat.isEmpty() ? "stone" : pat, blocks), expr);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "pattern", "sphere" -> {
                try {
                    yield new SphereBrush(r, PatternParser.parsePerCell(block, blocks), false);
                } catch (Exception e) {
                    yield new SphereBrush(r, named(block, turn), false);
                }
            }
            default -> new SphereBrush(r, named(block, turn), false);
        };
    }

    /** The blocks a pattern names, turned by {@code turn}. What a pattern reads from the world is left as it stands. */
    private static PatternParser.BlockResolver turned(SliceTurn turn) {
        return name -> turn == SliceTurn.NONE ? ShapeBlockResolver.resolveBlock(name)
            : MinecraftStateTransformer.change(ShapeBlockResolver.resolveBlock(name), turn::turn);
    }

    /** The one block of a brush that takes no pattern. */
    private static Block named(String block, SliceTurn turn) {
        if (turn == SliceTurn.NONE) return new FabricBlockImpl(block);
        try {
            return turned(turn).resolve(block);
        } catch (IllegalArgumentException e) {
            return new FabricBlockImpl(block);
        }
    }

    /** What a brush was made from, and the same brush with its blocks turned, for the slices of a symmetry. */
    private record Turns(EditorActionPayload from, Map<SliceTurn, BrushTool> made) {}

    private static final Map<BrushTool, Turns> MADE_FROM = Collections.synchronizedMap(new WeakHashMap<>());

    private static BrushTool turned(ServerPlayerEntity player, BrushTool brush, SliceTurn turn) {
        Turns turns = turn == SliceTurn.NONE ? null : MADE_FROM.get(brush);
        if (turns == null) return brush;
        BrushTool same = turns.made().computeIfAbsent(turn, t -> makeBrush(player, turns.from(), t));
        if (same == null) return brush;
        same.setMask(brush.getMask());
        return same;
    }

    static void applyBrush(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        String playerId = player.getUuidAsString();
        BrushTool brush = mgr.getPlayerBrush(playerId, BrushCommandExecutor.GUI_BRUSH_ITEM);
        if (brush == null) return;
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        List<SymmetryState.Center> centers = SymmetryState.centers(player.getUuid(), BlockPos3i.of(c.getX(), c.getY(), c.getZ()));
        boolean anyDiagonal = centers.stream().anyMatch(at -> at.turn().diagonal());
        Set<BlockPos> corners = EditorStrokeSession.corners(player), near = new HashSet<>();
        for (SymmetryState.Center at : centers) {
            BrushTool turned = turned(player, brush, at.turn());
            boolean diagonal = turned != brush && at.turn().diagonal();
            BrushApplyExecutor.applyAt(player, turned, at.pos(), p.mask(), !anyDiagonal ? null : (pos, block) -> {
                BlockPos where = new BlockPos(pos.getX(), pos.getY(), pos.getZ());
                corners.remove(where);
                BlockState state = FabricWorldAccess.stateOf(block, pos);
                if (!(state.getBlock() instanceof StairsBlock)) return;
                if (diagonal && SliceTurn.isCorner(state)) corners.add(where);
                near.add(where);
            });
        }
        if (anyDiagonal) SessionEditRunner.click(() -> SessionEditRunner.apply(player, session -> settle(session, player.getServerWorld(), corners, near)));
    }

    /** Gives those of {@code corners} that are at or beside {@code near} the shape the stairs beside them call for, once all stairs are there. */
    private static void settle(AsyncEditSession session, ServerWorld world, Set<BlockPos> corners, Set<BlockPos> near) {
        for (BlockPos pos : corners) {
            if (!near.contains(pos) && Direction.Type.HORIZONTAL.stream().noneMatch(side -> near.contains(pos.offset(side)))) continue;
            BlockState is = world.getBlockState(pos);
            if (!SliceTurn.isCorner(is)) continue;
            BlockState now = SliceTurn.beside(is, pos, world::getBlockState);
            if (now != is) session.setBlock(BlockPos3i.of(pos.getX(), pos.getY(), pos.getZ()), blockOf(now));
        }
    }

    private static Block blockOf(BlockState state) {
        return ShapeBlockResolver.resolveBlock(FabricBlockStates.toStateString(state));
    }

    static void applyShape(ServerPlayerEntity player, EditorActionPayload p) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();
        String shapeType = p.brushType() == null ? "sphere" : p.brushType();

        // the same shapes the client's ghost previews (EditorShapes: one place for both)
        Map<Shape, Pattern> shapes = new LinkedHashMap<>();
        Map<SliceTurn, Pattern> patterns = new HashMap<>();
        try {
            for (SymmetryState.Center at : SymmetryState.centers(player.getUuid(), pos)) {
                shapes.put(EditorShapes.at(shapeType, Math.clamp(p.radius(), 1, EditLimits.of(player).maxShapeRadius()), p.amount(), at.pos(), at.flippedY()),
                    patterns.computeIfAbsent(at.turn(), turn -> PatternParser.parse(block, turned(turn))));
            }
        } catch (IllegalArgumentException e) {
            return;
        }
        Set<Pattern> diagonals = Collections.newSetFromMap(new IdentityHashMap<>());
        patterns.forEach((turn, pattern) -> {
            if (turn.diagonal()) diagonals.add(pattern);
        });
        boolean anyDiagonal = !diagonals.isEmpty() && block.contains("stairs");
        SessionEditRunner.click(() -> SessionEditRunner.apply(player, session -> {
            if (!anyDiagonal) {
                shapes.forEach((shape, pattern) -> shape.generatePositions().forEach(sp -> session.setBlockWithPattern(sp, pattern)));
                return;
            }
            // stairs of the slices between two quarter turns take their shape from the stairs beside them: those of this edit, or the world's
            Map<BlockPos, BlockState> stairs = new HashMap<>();
            Set<BlockPos> written = new HashSet<>(), corners = new HashSet<>();
            shapes.forEach((shape, pattern) -> shape.generatePositions().forEach(sp -> {
                Block b = session.patternBlock(sp, pattern);
                if (b == null) {   // what is there stays, or the pattern needs every cell first
                    session.setBlockWithPattern(sp, pattern);
                    return;
                }
                session.setBlock(sp, b);
                BlockPos where = new BlockPos(sp.getX(), sp.getY(), sp.getZ());
                BlockState state = FabricWorldAccess.stateOf(b, sp);
                written.add(where);
                corners.remove(where);
                stairs.remove(where);
                if (!(state.getBlock() instanceof StairsBlock)) return;
                stairs.put(where, state);
                if (diagonals.contains(pattern) && SliceTurn.isCorner(state)) corners.add(where);
            }));
            ServerWorld world = player.getServerWorld();
            for (BlockPos at : corners) {
                BlockState is = stairs.get(at), now = SliceTurn.beside(is, at, near -> written.contains(near)
                    ? stairs.getOrDefault(near, Blocks.AIR.getDefaultState()) : world.getBlockState(near));
                if (now != is) session.setBlock(BlockPos3i.of(at.getX(), at.getY(), at.getZ()), blockOf(now));
            }
        }));
    }
}
