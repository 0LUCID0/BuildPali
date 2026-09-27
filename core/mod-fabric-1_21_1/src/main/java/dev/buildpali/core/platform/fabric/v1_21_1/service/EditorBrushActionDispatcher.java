package dev.buildpali.core.platform.fabric.v1_21_1.service;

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
import dev.buildpali.core.logic.brush.PatternSphereBrush;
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
import dev.buildpali.core.logic.brush.SplatterBrush;
import dev.buildpali.core.logic.brush.StencilBrush;
import dev.buildpali.core.logic.brush.SurfaceBrush;
import dev.buildpali.core.logic.brush.SurfaceSplineBrush;
import dev.buildpali.core.logic.brush.WeldBrush;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.shape.BlockText;
import dev.buildpali.core.logic.shape.CircleShape;
import dev.buildpali.core.logic.shape.ConeShape;
import dev.buildpali.core.logic.shape.CuboidShape;
import dev.buildpali.core.logic.shape.CylinderShape;
import dev.buildpali.core.logic.shape.DomeShape;
import dev.buildpali.core.logic.shape.EllipsoidShape;
import dev.buildpali.core.logic.shape.PyramidShape;
import dev.buildpali.core.logic.shape.SphereShape;
import dev.buildpali.core.logic.shape.TorusShape;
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
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class EditorBrushActionDispatcher {

    private static final long MIN_INTERVAL_MS = 40L;
    private static final java.util.Set<String> SHAPE_KEYS = java.util.Set.of(
        "sphere", "dome", "cylinder", "cone", "pyramid", "ellipsoid", "torus", "cuboid", "circle");
    private static final Map<UUID, Long> LAST_MS = new ConcurrentHashMap<>();
    private static final int MAX_TEXT_BLOCKS = 250_000;

    private EditorBrushActionDispatcher() {}

    static boolean throttled(ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        Long last = LAST_MS.get(player.getUuid());
        if (last != null && now - last < MIN_INTERVAL_MS) return true;
        LAST_MS.put(player.getUuid(), now);
        return false;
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
                if ("shape".equals(p.tool())) applyShape(player, p);
                else applyBrush(player, p);
            }
            default -> { /* ignore */ }
        }
    }

    static void configure(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        BrushTool brush = makeBrush(p);
        if (brush == null && "script".equals(p.brushType())) {
            String b = p.block() == null ? "" : p.block();
            String why = ScriptBrush.check(b.indexOf('|') < 0 ? b : b.substring(b.indexOf('|') + 1));
            player.sendMessage(Text.literal("§cScript brush: " + (why != null ? why : "bad pattern")), true);
        }
        if (brush == null && "heightmap".equals(p.brushType())) {
            player.sendMessage(Text.literal("§cHeightmap brush: no image " + p.block().split("\\|")[0]
                + " in buildpali/heightmaps (png, jpg, bmp, gif)"), true);
        }
        if (brush == null && "deform".equals(p.brushType())) {
            player.sendMessage(Text.literal("§cDeform brush: not a deform (assign to x, y or z, e.g. y-=0.2): " + p.block()), true);
        }
        if (brush == null && "draw".equals(p.brushType())) {
            player.sendMessage(BuildPaliCoreFabricMod.msg(
                "msg.error", "message", "Draw brush: bad pattern " + p.block()), true);
        }
        if (brush != null) {
            brush.setMask(p.mask() == null || p.mask().isBlank() ? null : p.mask());
            mgr.bindBrush(player.getUuidAsString(), BrushCommandExecutor.GUI_BRUSH_ITEM, brush);
        }
    }

    static BrushTool makeBrush(EditorActionPayload p) {
        int r = Math.clamp(p.radius(), 1, 32);
        int amt = Math.clamp(p.amount(), 1, 32);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();
        return switch (p.brushType() == null ? "sphere" : p.brushType()) {
            case "smooth"  -> new SmoothBrush(r);
            case "erosion" -> new ErosionBrush(r);
            case "raise"   -> new RaiseBrush(r, amt);
            case "lower"   -> new RaiseBrush(r, -amt);
            case "flatten" -> new FlattenBrush(r, amt);
            case "paint"   -> new PaintBrush(r, new FabricBlockImpl(block));
            case "scatter"  -> new ScatterBrush(r, new FabricBlockImpl(block), Math.clamp(p.amount(), 1, 100) / 100.0);
            case "splatter" -> new SplatterBrush(r, new FabricBlockImpl(block), Math.clamp(p.amount(), 1, 100) / 100.0);
            case "fill"     -> new FillBrush(r, new FabricBlockImpl(block), Math.clamp(p.amount(), 1, 32));
            case "cyl"      -> new CylinderBrush(r, Math.clamp(p.amount(), 1, 64), new FabricBlockImpl(block), false);
            case "snow"     -> new SnowBrush(r);
            case "gravity"  -> new GravityBrush(r);
            case "noise"    -> new NoiseBrush(r);
            case "layer"    -> new LayerBrush(r, new FabricBlockImpl(block));
            case "blend" -> new BlendBrush(r);
            case "weld" -> new WeldBrush(r);
            case "melt" -> new MeltBrush(r);
            case "roughen" -> RoughenBrush.fromSpec(r, block);
            case "fluid" -> FluidBrush.fromSpec(r, block);
            case "pull" -> new PullBrush(r);
            case "stencil" -> {
                String[] sp = block.split("\\|");
                try {
                    yield new StencilBrush(r, PatternParser.parse(sp[0].trim(), ShapeBlockResolver::resolveBlock),
                        sp.length > 1 ? sp[1].trim() : "", Heightmaps.load(sp.length > 1 ? sp[1].trim() : ""),
                        sp.length > 2 && "white".equalsIgnoreCase(sp[2].trim()));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "surface" -> {
                try {
                    yield new SurfaceBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "catenary" -> {
                try {
                    yield new CatenaryBrush(PatternParser.parse(block, ShapeBlockResolver::resolveBlock),
                        Math.clamp(p.amount(), 100, 1000) / 100.0, r - 1, false, false);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "shatter" -> {
                try {
                    yield new ShatterBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock),
                        Math.clamp(p.amount(), 2, 64));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "image" -> {
                try {
                    yield new ImageBrush(r, p.block(),
                        Heightmaps.loadArgb(p.block()));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "sweep" -> new SweepBrush(-1);
            case "surfacespline" -> {
                try {
                    yield new SurfaceSplineBrush(PatternParser.parse(block, ShapeBlockResolver::resolveBlock),
                        r - 1, 0.5);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "structure" -> new StructureBrush(r, p.block());
            case "recursive" -> {
                try {
                    yield new RecursiveBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock));
                } catch (Exception e) {
                    yield null;
                }
            }
            case "heightmap" -> {
                String[] hp = block.split("\\|");
                try {
                    var mode = hp.length > 1 ? HeightmapBrush.Mode.valueOf(hp[1].trim().toUpperCase(java.util.Locale.ROOT))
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
            case "dilate" -> MorphBrush.dilate(r);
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
                    yield new DrawBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock));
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
                        PatternParser.parse(pat.isEmpty() ? "stone" : pat, ShapeBlockResolver::resolveBlock), expr);
                } catch (Exception e) {
                    yield null;
                }
            }
            case "pattern" -> {
                try {
                    yield new PatternSphereBrush(r, PatternParser.parse(block, ShapeBlockResolver::resolveBlock), false);
                } catch (Exception e) {
                    yield new SphereBrush(r, new FabricBlockImpl("stone"), false);
                }
            }
            default -> new SphereBrush(r, new FabricBlockImpl(block), false);
        };
    }

    static void applyBrush(ServerPlayerEntity player, EditorActionPayload p) {
        BrushManager mgr = BrushCommandExecutor.getBrushManager();
        if (mgr == null) return;
        String playerId = player.getUuidAsString();
        BrushTool brush = mgr.getPlayerBrush(playerId, BrushCommandExecutor.GUI_BRUSH_ITEM);
        if (brush == null) return;
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        for (SymmetryState.Center at : SymmetryState.centers(player.getUuid(), BlockPos3i.of(c.getX(), c.getY(), c.getZ()))) {
            BrushApplyExecutor.applyAt(player, brush, at.pos(), p.mask());
        }
    }

    static void applyShape(ServerPlayerEntity player, EditorActionPayload p) {
        BlockPos c = p.center() != null ? p.center() : BlockPos.ORIGIN;
        BlockPos3i pos = BlockPos3i.of(c.getX(), c.getY(), c.getZ());
        int r = Math.clamp(p.radius(), 1, 64);
        int h = Math.clamp(p.amount(), 1, 128);
        String block = p.block() == null || p.block().isBlank() ? "stone" : p.block();

        String shapeType = p.brushType() == null ? "sphere" : p.brushType();
        boolean hollow = shapeType.length() > 1
                && shapeType.charAt(0) == 'h'
                && SHAPE_KEYS.contains(shapeType.substring(1));
        String base = hollow ? shapeType.substring(1) : shapeType;

        java.util.List<Shape> shapes = new java.util.ArrayList<>();
        for (SymmetryState.Center at : SymmetryState.centers(player.getUuid(), pos)) {
            shapes.add(shapeAt(base, r, h, hollow, at.pos(), at.flippedY()));
        }

        Pattern pattern;
        try {
            pattern = PatternParser.parse(block, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            return;
        }
        final Pattern fp = pattern;
        SessionEditRunner.apply(player, session -> {
            for (Shape shape : shapes) shape.generatePositions().forEach(sp -> session.setBlockWithPattern(sp, fp));
        });
    }

    static void placeText(ServerPlayerEntity player, EditorActionPayload p) {
        String text = p.block() == null ? "" : p.block();
        if (text.isBlank() || text.length() > 256) return;
        String pat = p.mask() == null || p.mask().isBlank() ? "stone" : p.mask().trim();
        int scale = Math.clamp(p.amount(), 1, 6);
        int depth = Math.clamp(p.radius(), 1, 8);
        String[] how = (p.brushType() == null ? "" : p.brushType()).split(":");
        boolean floor = "floor".equals(how[0]);
        Direction away = how.length > 1 ? Direction.byName(how[1]) : null;
        if (away == null || !away.getAxis().isHorizontal()) away = player.getHorizontalFacing();
        Direction right = away.rotateYClockwise();
        int widest = 0;
        for (String line : BlockText.lines(text)) {
            widest = Math.max(widest, BlockText.width(line));
        }
        int half = widest * scale / 2;
        BlockPos c = p.center();
        BlockPos3i origin = BlockPos3i.of(c.getX() - right.getOffsetX() * half, c.getY(), c.getZ() - right.getOffsetZ() * half);
        java.util.List<BlockPos3i> at = BlockText.positions(text, scale, depth, origin,
            right.getOffsetX(), right.getOffsetZ(), away.getOffsetX(), away.getOffsetZ(), floor);
        if (at.size() > MAX_TEXT_BLOCKS) {
            player.sendMessage(BuildPaliCoreFabricMod.msg("msg.text.too_big",
                "count", String.valueOf(at.size()), "max", String.valueOf(MAX_TEXT_BLOCKS)), false);
            return;
        }
        final Pattern pattern;
        try {
            pattern = PatternParser.parse(pat, ShapeBlockResolver::resolveBlock);
        } catch (IllegalArgumentException e) {
            return;
        }
        SessionEditRunner.apply(player, session -> at.forEach(sp -> session.setBlockWithPattern(sp, pattern)));
    }

    private static Shape shapeAt(String base, int r, int h, boolean hollow, BlockPos3i pos, boolean flippedY) {
        return switch (base) {
            case "dome"      -> new DomeShape(r, hollow, flippedY ? "down" : "up", pos);
            case "cylinder"  -> new CylinderShape(r, h, hollow, pos);
            case "cone"      -> new ConeShape(r, h, hollow, pos);
            case "pyramid"   -> new PyramidShape(r, r, hollow, pos);
            case "ellipsoid" -> new EllipsoidShape(r, r, r, hollow, pos);
            case "torus"     -> new TorusShape(r, Math.max(1, r / 3.0), hollow, pos);
            case "cuboid"    -> new CuboidShape(r * 2, h, r * 2, hollow, pos);
            case "circle"    -> new CircleShape(r, "y", hollow, pos);
            default          -> new SphereShape(r, hollow, pos);
        };
    }
}
