package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.GradientToolLogic;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockCandidateFilter;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.state.property.Property;

/**
 * The gradient tool's ghost: while the end point is being picked, the selection as it would be painted with the end
 * at the block under the cursor. The blocks come from the very pattern the click would send, applied here cell by
 * cell, so bands, dither and cut match the result. Only cells that can be seen are drawn: the blocks that touch air
 * or the selection's skin when repainting, the skin when filling.
 */
public final class GradientGhost {

    /** Past this many cells drawn, the ghost stops adding more. */
    static final int MAX_CELLS = 20000;
    /** A selection bigger than this isn't walked for a ghost. */
    static final long MAX_VOLUME = 2_000_000L;
    /** Rebuilds no more often than this while the cursor moves. */
    private static final long MIN_REBUILD_NANOS = 100_000_000L;

    private static final GhostMesh MESH = GhostMesh.blocks();
    private static Object key;
    private static BlockPos keyMin;
    private static long lastBuild;
    private static volatile int drawnCells = -1;
    private static Object ladderKey;
    private static List<String> ladderStops;

    private GradientGhost() {}

    /** The block under the cursor (the viewport's ray, else the crosshair's), or null. */
    public static BlockPos target() {
        BlockHitResult h = ViewportRaycastManager.getCurrentHit();
        if ((h == null || h.getType() == HitResult.Type.MISS)
                && MinecraftClient.getInstance() != null
                && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
            h = cf;
        }
        return h == null || h.getType() == HitResult.Type.MISS ? null : h.getBlockPos();
    }

    /** Draws the ghost when the gradient tool has its start and the cursor is on a block. */
    static void render(MatrixStack matrices, Vec3d cam, EditorState f) {
        if (!"gradient".equals(f.activeTool) || f.gradientA == null || f.selectionPos1 == null || f.selectionPos2 == null) return;
        BlockPos b = target();
        if (b == null) return;
        BlockPos min = min(f.selectionPos1, f.selectionPos2), max = max(f.selectionPos1, f.selectionPos2);
        List<String> stops = GradientToolLogic.oriented(f, f.gradientA, b, stops(f, f.gradientA, b));
        Object k = List.of(f.gradientA, b, min, max, stops, f.gradientSphere, f.gradientCurve, f.gradientCut, f.gradientDither, f.gradientFill);
        if (!k.equals(key) && (key == null || System.nanoTime() - lastBuild > MIN_REBUILD_NANOS)) {
            MinecraftClient mc = MinecraftClient.getInstance();
            Map<BlockPos, BlockState> cells = mc.world == null ? null : cells(f, f.gradientA, b, stops, mc.world, min, max);
            key = k;
            keyMin = min;
            lastBuild = System.nanoTime();
            drawnCells = cells == null ? -1 : cells.size();
            if (cells == null || cells.isEmpty()) {
                MESH.buildBlocks(k, Map.of(), PreviewPalette.A_BLOCK_GRADIENT);
            } else {
                MESH.buildBlocks(k, cells, PreviewPalette.A_BLOCK_GRADIENT);
            }
        }
        if (key != null && keyMin != null && MESH.builtFor(key)) MESH.draw(matrices, cam, keyMin);
    }

    private static volatile double ringRadius = -1;
    private static volatile int rings = 0;

    /** The radius of the sphere's outer rings drawn last (-1: none). */
    public static double ringRadius() {
        return ringRadius;
    }

    /** How many rings were drawn with it. */
    public static int rings() {
        return rings;
    }

    /**
     * The tool's guides from the start to {@code target}: a line split where the bands change, each part in its
     * block's colour; for a sphere also its outer rings round the start (three great circles) and, level with the
     * start, a ring where each band ends in that band's colour. Band edges follow the curve.
     */
    static void renderGuides(MatrixStack m, VertexConsumer lines, EditorState f, BlockPos target) {
        List<String> stops = stops(f, f.gradientA, target);
        if (stops == null || stops.size() < 2) return;
        int n = stops.size();
        double ax = f.gradientA.getX() + 0.5, ay = f.gradientA.getY() + 0.5, az = f.gradientA.getZ() + 0.5;
        double bx = target.getX() + 0.5, by = target.getY() + 0.5, bz = target.getZ() + 0.5;
        for (int i = 0; i < n; i++) {
            var curve = GradientToolLogic.curve(f);
            double t0 = curve.inverse(i / (double) n), t1 = curve.inverse((i + 1) / (double) n);
            float[] c = rgb(stops.get(i));
            SelectionHandleRenderer.segment(m, lines, ax + (bx - ax) * t0, ay + (by - ay) * t0, az + (bz - az) * t0,
                ax + (bx - ax) * t1, ay + (by - ay) * t1, az + (bz - az) * t1, c[0], c[1], c[2], 1f);
        }
        if (!f.gradientSphere) {
            ringRadius = -1;
            rings = 0;
            return;
        }
        double r = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        if (r < 1e-6) return;
        int drawn = 0;
        for (int plane = 0; plane < 3; plane++) {
            ring(m, lines, ax, ay, az, r, plane, 0.9f, 0.5f, 1f, 0.9f);
            drawn++;
        }
        for (int i = 0; i < n - 1; i++) {
            float[] c = rgb(stops.get(i));
            ring(m, lines, ax, ay, az, r * GradientToolLogic.curve(f).inverse((i + 1) / (double) n), 0, c[0], c[1], c[2], 1f);
            drawn++;
        }
        ringRadius = r;
        rings = drawn;
    }

    /** A circle of radius {@code r} round the point: plane 0 level (x-z), 1 north-south upright (y-z), 2 east-west (x-y). */
    private static void ring(MatrixStack m, VertexConsumer lines, double cx, double cy, double cz,
                             double r, int plane, float red, float green, float blue, float alpha) {
        int seg = Math.max(24, Math.min(96, (int) (r * 6)));
        double px = 0, py = 0, pz = 0;
        for (int k = 0; k <= seg; k++) {
            double ang = 2 * Math.PI * k / seg, u = Math.cos(ang) * r, v = Math.sin(ang) * r;
            double x = cx, y = cy, z = cz;
            if (plane == 0) {
                x += u;
                z += v;
            } else if (plane == 1) {
                y += u;
                z += v;
            } else {
                x += u;
                y += v;
            }
            if (k > 0) SelectionHandleRenderer.segment(m, lines, px, py, pz, x, y, z, red, green, blue, alpha);
            px = x;
            py = y;
            pz = z;
        }
    }

    private static float[] rgb(String block) {
        int c = BlockColorHelper.getColor(block);
        return new float[]{((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f};
    }

    /** How many cells the ghost on screen was last built with (-1: none). */
    public static int drawnCells() {
        return drawnCells;
    }

    /** The blocks the gradient runs through: the set ones, or the ladder (kept while its inputs stay). */
    public static List<String> stops(EditorState f, BlockPos a, BlockPos b) {
        if (f.gradientStops != null && f.gradientStops.size() >= 2) return f.gradientStops;
        int dx = Math.abs(b.getX() - a.getX()), dy = Math.abs(b.getY() - a.getY()), dz = Math.abs(b.getZ() - a.getZ());
        boolean wall = dy >= Math.max(dx, dz);
        Object k = List.of(Objects.toString(f.gradientFrom), Objects.toString(f.gradientTo), f.gradientSteps, wall,
            BlockCandidateFilter.EXCLUDED.toString());
        if (!k.equals(ladderKey)) {
            ladderStops = GradientToolLogic.ladder(f, a, b);
            ladderKey = k;
        }
        return ladderStops;
    }

    /**
     * The cells the gradient from {@code a} to {@code b} would paint in the box {@code min}..{@code max}, as seen:
     * relative to {@code min}, each to the block it would become. Null when the box is too big or the pattern can't
     * be read.
     */
    public static Map<BlockPos, BlockState> cells(EditorState f, BlockPos a, BlockPos b, List<String> stops, BlockView world,
                                                 BlockPos min, BlockPos max) {
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1) * (max.getZ() - min.getZ() + 1);
        if (volume > MAX_VOLUME || stops == null || stops.size() < 2) return null;
        Pattern pattern;
        try {
            pattern = PatternParser.parse(GradientToolLogic.pattern(f, a, b, stops),
                name -> SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name));
        } catch (RuntimeException e) {
            return null;
        }
        Map<String, BlockState> states = new HashMap<>();
        Map<BlockPos, BlockState> out = new HashMap<>();
        BlockPos.Mutable p = new BlockPos.Mutable();
        for (int x = min.getX(); x <= max.getX(); x++) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    boolean skin = x == min.getX() || x == max.getX() || y == min.getY() || y == max.getY() || z == min.getZ() || z == max.getZ();
                    p.set(x, y, z);
                    if (f.gradientFill) {
                        if (!skin) continue;
                    } else {
                        if (world.getBlockState(p).isAir()) continue;
                        if (!skin && !touchesAir(world, p)) continue;
                    }
                    Block blk = pattern.apply(null, BlockPos3i.of(x, y, z), null);
                    if (blk == null) continue;   // cut: past the ends stays
                    BlockState st = states.computeIfAbsent(blk.getId() + blk.getProperties(), k -> state(blk));
                    if (st == null) continue;
                    out.put(new BlockPos(x - min.getX(), y - min.getY(), z - min.getZ()), st);
                    if (out.size() >= MAX_CELLS) return out;
                }
            }
        }
        return out;
    }

    private static boolean touchesAir(BlockView world, BlockPos p) {
        for (Direction d : Direction.values()) if (world.getBlockState(p.offset(d)).isAir()) return true;
        return false;
    }

    /** The block as a state: its id, with the properties the pattern gave it (a turned block's facing). */
    private static BlockState state(Block blk) {
        Identifier key = Identifier.tryParse(blk.getId());
        if (key == null || !Registries.BLOCK.containsId(key)) return null;
        BlockState s = Registries.BLOCK.get(key).getDefaultState();
        if (blk.getProperties() != null) {
            for (var e : blk.getProperties().entrySet()) s = with(s, e.getKey(), e.getValue());
        }
        return s.isAir() ? null : s;
    }

    private static <T extends Comparable<T>> BlockState with(BlockState s, Property<T> p, String value) {
        return p.parse(value).map(v -> s.with(p, v)).orElse(s);
    }

    private static BlockState with(BlockState s, String name, String value) {
        var p = s.getBlock().getStateManager().getProperty(name);
        return p == null ? s : with(s, p, value);
    }

    private static BlockPos min(BlockPos a, BlockPos b) {
        return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
    }

    private static BlockPos max(BlockPos a, BlockPos b) {
        return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }
}
