package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.EditorShapes;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.StrokeSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * The shape tool's and the sphere brushes' ghost: which cells the next click fills, and where.
 * <p>
 * The cells come from the code that places them - the shape tool's from {@link EditorShapes} (the server's
 * {@code applyShape} calls the same), a sphere brush's from the sphere brushes' rule (x² + y² + z² ≤ r²) - so the ghost
 * is the shape that will be placed: a cylinder its height, a dome half a sphere, a torus a ring. It used to be drawn by
 * hand here (a cylinder as tall as it was wide, a dome or a torus as a sphere or a box, nothing past radius 16).
 * What's drawn is the shape's surface (the cells with a side open to the outside); where comes from
 * {@link StrokeSurface#previewHit()}, the same aim a stroke's dabs take.
 * <p>
 * This draws the outline of each surface cell; {@link GhostBlockRenderer} draws them in the material, from the same
 * {@link #surface()}.
 */
public final class GhostPreviewRenderer {

    /** Past this many surface cells the outlines aren't drawn (the bounding box still is). */
    public static final int MAX_OUTLINED = 6000;

    private static BlockPos[] surface = new BlockPos[0];
    private static LongOpenHashSet full = new LongOpenHashSet();
    private static BlockPos min = BlockPos.ORIGIN, max = BlockPos.ORIGIN;
    private static String cachedKey = "";

    private GhostPreviewRenderer() {
    }

    /** A sphere, replace or pattern brush: the ones previewed as a sphere of cells (the others as a circle). */
    public static boolean isSphereBrush(EditorState f) {
        if (!"left_brush".equals(f.activeTool)) return false;
        String t = f.brushType;
        return "sphere".equals(t) || "replace".equals(t) || "pattern".equals(t);
    }

    /** Whether the ghost is for the shape tool or a sphere brush now. */
    public static boolean active(EditorState f) {
        return f.shapePreviewActive || isSphereBrush(f);
    }

    /** Forget the cells (the shape or the brush changed). */
    public static void invalidateCache() {
        cachedKey = "";
    }

    /** The surface cells, relative to {@link #center()}. */
    public static BlockPos[] surface() {
        refresh(EditorState.get());
        return surface;
    }

    /** Every cell the next click fills, relative to the centre (packed with {@link BlockPos#asLong}), for the harness. */
    public static LongOpenHashSet cells() {
        refresh(EditorState.get());
        return full;
    }

    /** The cells' bounds, relative to the centre: {min, max}. */
    public static BlockPos[] bounds() {
        refresh(EditorState.get());
        return new BlockPos[]{min, max};
    }

    /**
     * Where the next click puts it: a brush on the block under the cursor (its centre), a shape against the face under
     * it; during a stroke, under the cursor in the world as the stroke found it. Null with nothing under the cursor.
     */
    public static BlockPos center() {
        EditorState f = EditorState.get();
        BlockHitResult hit = StrokeSurface.previewHit();
        if (hit == null) return null;
        return isSphereBrush(f) ? hit.getBlockPos() : hit.getBlockPos().offset(hit.getSide());
    }

    private static void refresh(EditorState f) {
        boolean brush = isSphereBrush(f);
        String type = brush ? "sphere-brush" : (f.shapePreviewType == null || f.shapePreviewType.isBlank() ? "sphere" : f.shapePreviewType);
        int r = brush ? f.brushRadius : f.shapePreviewRadius;
        int h = (int) Math.round(f.shapePreviewHeight);
        String key = type + "|" + r + "|" + (brush ? 0 : h);
        if (key.equals(cachedKey)) return;
        cachedKey = key;
        LongOpenHashSet cells = new LongOpenHashSet();
        if (brush) {   // SphereBrush / PatternSphereBrush: x² + y² + z² <= r², the radius clamped as the server does
            int s = Math.max(1, Math.min(32, r));
            int r2 = s * s;
            for (int x = -s; x <= s; x++) {
                for (int y = -s; y <= s; y++) {
                    for (int z = -s; z <= s; z++) {
                        if (x * x + y * y + z * z <= r2) cells.add(BlockPos.asLong(x, y, z));
                    }
                }
            }
        } else {
            EditorShapes.at(type, r, h, BlockPos3i.ORIGIN, false).generatePositions()
                .forEach(p -> cells.add(BlockPos.asLong(p.getX(), p.getY(), p.getZ())));
        }
        List<BlockPos> outer = new ArrayList<>();
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (long c : cells) {
            int x = BlockPos.unpackLongX(c), y = BlockPos.unpackLongY(c), z = BlockPos.unpackLongZ(c);
            x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z);
            x1 = Math.max(x1, x); y1 = Math.max(y1, y); z1 = Math.max(z1, z);
            if (!cells.contains(BlockPos.asLong(x + 1, y, z)) || !cells.contains(BlockPos.asLong(x - 1, y, z))
                || !cells.contains(BlockPos.asLong(x, y + 1, z)) || !cells.contains(BlockPos.asLong(x, y - 1, z))
                || !cells.contains(BlockPos.asLong(x, y, z + 1)) || !cells.contains(BlockPos.asLong(x, y, z - 1))) {
                outer.add(new BlockPos(x, y, z));
            }
        }
        full = cells;
        surface = outer.toArray(new BlockPos[0]);
        min = cells.isEmpty() ? BlockPos.ORIGIN : new BlockPos(x0, y0, z0);
        max = cells.isEmpty() ? BlockPos.ORIGIN : new BlockPos(x1, y1, z1);
    }

    /** The outline of each surface cell at the cursor (called from {@link SelectionBoxRenderer}). */
    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Vec3d camPos) {
        EditorState f = EditorState.get();
        if (!active(f)) return;
        BlockPos center = center();
        BlockPos[] cells = surface();
        if (center == null || cells.length == 0 || cells.length > MAX_OUTLINED) return;
        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
        for (BlockPos offset : cells) {
            double x = center.getX() + offset.getX(), y = center.getY() + offset.getY(), z = center.getZ() + offset.getZ();
            WorldRenderer.drawBox(matrices, lines, x, y, z, x + 1, y + 1, z + 1,
                PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_GHOST);
        }
        matrices.pop();
    }
}
