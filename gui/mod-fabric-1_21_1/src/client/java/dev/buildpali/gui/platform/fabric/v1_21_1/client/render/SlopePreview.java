package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.edit.pattern.Pattern;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.api.world.impl.SimpleBlock;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.logic.edit.terrain.SlopePlane;
import dev.buildpali.core.logic.edit.terrain.TerrainSlope;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tool.SlopeToolLogic;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The slope tool's ghost while its second point is picked: the blocks the click would put in and, in red, those it would
 * take away, worked out from the client's world by the plan the server runs ({@link TerrainSlope}).
 */
public final class SlopePreview {

    /** Past this many changed blocks, or surface columns, only the slope's edges are drawn. */
    static final int MAX_CELLS = 20_000;
    /** Rebuilds no more often than this while the cursor moves. */
    private static final long MIN_REBUILD_NANOS = 100_000_000L;

    private static final GhostMesh MESH = GhostMesh.blocks();
    private static Object key;
    private static BlockPos keyFrom;
    private static long lastBuild;
    private static volatile int drawnCells = -1;

    private SlopePreview() {}

    /** The ground under the cursor as the second point, or null while there is no first one. */
    private static BlockPos end(EditorState f) {
        if (!"slope".equals(f.activeTool) || f.slopeStart == null) return null;
        BlockPos at = GradientGhost.target();
        if (at == null) return null;
        BlockPos to = SlopeToolLogic.point(MinecraftClient.getInstance().world, at);
        return to.getX() == f.slopeStart.getX() && to.getZ() == f.slopeStart.getZ() ? null : to;
    }

    static void render(MatrixStack matrices, Vec3d cam, EditorState f) {
        BlockPos to = end(f);
        if (to == null) {
            drawnCells = -1;
            return;
        }
        Object k = List.of(SlopeToolLogic.command(f, f.slopeStart, to), GhostSemanticOverlay.revision());
        if (!k.equals(key) && (key == null || System.nanoTime() - lastBuild > MIN_REBUILD_NANOS)) {
            Map<BlockPos, BlockState> cells = cells(f, f.slopeStart, to, MinecraftClient.getInstance().world);
            key = k;
            keyFrom = f.slopeStart;
            lastBuild = System.nanoTime();
            drawnCells = cells.size();
            MESH.buildBlocks(k, cells, PreviewPalette.A_BLOCK);
        }
        if (key != null && MESH.builtFor(key)) MESH.draw(matrices, cam, keyFrom);
    }

    /** What the slope would change, relative to {@code from}: air where a block goes. Empty when it is too big to show. */
    public static Map<BlockPos, BlockState> cells(EditorState f, BlockPos from, BlockPos to, ClientWorld world) {
        double long2 = Math.hypot(to.getX() - from.getX(), to.getZ() - from.getZ());
        if (world == null || long2 * f.slopeWidth > MAX_CELLS) return Map.of();
        TerrainSlope.Options options = SlopeToolLogic.options(f);
        Pattern pattern = f.slopeMaterial ? pattern(CurrentMaterial.get()) : null;
        if (pattern != null) options.surface = pos -> pattern.needsAllCells() ? null : pattern.apply(null, pos, null);
        List<TerrainSlope.Write> plan = TerrainSlope.plan(SlopeToolLogic.pos(from), SlopeToolLogic.pos(to), f.slopeWidth, options,
            (x, y, z) -> SlopeToolLogic.at(world, x, y, z), world.getBottomY(), world.getTopY() - 1, MAX_CELLS);
        if (plan == null) return Map.of();
        BlockState plain = GhostBlockRenderer.stateOf(CurrentMaterial.get());
        Map<BlockPos, BlockState> out = new HashMap<>(plan.size() * 2);
        for (TerrainSlope.Write w : plan) {
            BlockState s = w.block != null ? GradientGhost.state(w.block) : w.surface ? plain : Blocks.AIR.getDefaultState();
            BlockPos3i p = w.pos;
            if (s != null) out.put(new BlockPos(p.getX() - from.getX(), p.getY() - from.getY(), p.getZ() - from.getZ()), s);
        }
        return out;
    }

    /** The first point, and the outline of the surface to the block under the cursor. */
    static void renderGuides(MatrixStack m, VertexConsumer lines, EditorState f) {
        if (!"slope".equals(f.activeTool) || f.slopeStart == null) return;
        SelectionHandleRenderer.renderBox(m, lines, f.slopeStart, f.slopeStart, 1f, 0.75f, 0.3f, 1f);
        BlockPos to = end(f);
        if (to == null) return;
        SelectionHandleRenderer.renderBox(m, lines, to, to, 1f, 0.75f, 0.3f, 0.6f);
        SlopePlane plane = new SlopePlane(SlopeToolLogic.pos(f.slopeStart), SlopeToolLogic.pos(to), f.slopeWidth);
        double[][] c = {plane.edge(0, -1), plane.edge(1, -1), plane.edge(1, 1), plane.edge(0, 1)};
        for (int i = 0; i < 4; i++) {
            double[] a = c[i], b = c[(i + 1) % 4];
            SelectionHandleRenderer.segment(m, lines, a[0], a[1] + 0.02, a[2], b[0], b[1] + 0.02, b[2], 1f, 0.75f, 0.3f, 1f);
        }
    }

    /** How many changed blocks the ghost on screen shows (-1: none). */
    public static int drawnCells() {
        return drawnCells;
    }

    private static Pattern pattern(String text) {
        try {
            return PatternParser.parse(text, name -> SimpleBlock.of(name.contains(":") ? name : "minecraft:" + name));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
