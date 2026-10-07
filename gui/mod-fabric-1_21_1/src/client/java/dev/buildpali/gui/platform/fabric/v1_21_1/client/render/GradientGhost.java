package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels.GradientToolView;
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
        List<String> stops = stops(f, f.gradientA, b);
        Object k = List.of(f.gradientA, b, min, max, stops, f.gradientSphere, f.gradientSmooth, f.gradientCut, f.gradientDither, f.gradientFill);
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

    /** How many cells the ghost on screen was last built with (-1: none). */
    public static int drawnCells() {
        return drawnCells;
    }

    /** The blocks the gradient runs through: the set ones, or the ladder (kept while its inputs stay). */
    public static List<String> stops(EditorState f, BlockPos a, BlockPos b) {
        if (f.gradientStops != null && f.gradientStops.size() >= 2) return f.gradientStops;
        int dx = Math.abs(b.getX() - a.getX()), dy = Math.abs(b.getY() - a.getY()), dz = Math.abs(b.getZ() - a.getZ());
        boolean wall = dy >= Math.max(dx, dz);
        Object k = List.of(Objects.toString(f.gradientFrom), Objects.toString(f.gradientTo), f.gradientSteps, wall);
        if (!k.equals(ladderKey)) {
            ladderStops = GradientToolView.ladder(f, a, b);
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
            pattern = PatternParser.parse(GradientToolView.pattern(f, a, b, stops),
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
                    BlockState st = states.computeIfAbsent(blk.getId(), GradientGhost::state);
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

    private static BlockState state(String id) {
        Identifier key = Identifier.tryParse(id);
        if (key == null || !Registries.BLOCK.containsId(key)) return null;
        BlockState s = Registries.BLOCK.get(key).getDefaultState();
        return s.isAir() ? null : s;
    }

    private static BlockPos min(BlockPos a, BlockPos b) {
        return new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
    }

    private static BlockPos max(BlockPos a, BlockPos b) {
        return new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
    }
}
