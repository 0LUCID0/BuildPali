package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.EditorShapes;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.StrokeSurface;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;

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
 * {@link GhostBlockRenderer} draws them (in the material, or as outlines), the bounding box comes from {@link #bounds()}.
 */
public final class GhostPreviewRenderer {

    /** The surface cells, and those of the shape upside down, for a symmetry's images across Y. */
    private static BlockPos[] surface = new BlockPos[0], flipped = new BlockPos[0];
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

    /** {@link #surface()} as it is at {@code copy}. */
    static BlockPos[] surface(SymmetryState.Center copy) {
        EditorState f = EditorState.get();
        refresh(f);
        return copy.flippedY() && !isSphereBrush(f) ? flipped : surface;
    }

    /** Every cell of the shape as it is at {@code copy}, relative to its centre. */
    static List<BlockPos> all(SymmetryState.Center copy) {
        EditorState f = EditorState.get();
        refresh(f);
        LongOpenHashSet cells = !copy.flippedY() || isSphereBrush(f) ? full
            : shape(shapeType(f), f.shapePreviewRadius, (int) Math.round(f.shapePreviewHeight), true);
        List<BlockPos> out = new ArrayList<>(cells.size());
        for (long c : cells) out.add(BlockPos.fromLong(c));
        return out;
    }

    /** {@code center} and where the symmetry that is on repeats it: the server repeats the click by the same rule. */
    public static List<SymmetryState.Center> copies(BlockPos center) {
        EditorState f = EditorState.get();
        BlockPos o = f.anyMirror() ? MirrorModeManager.origin() : null;
        return SymmetryState.centers(o == null ? null : new SymmetryState.Mirror(f.mirrorX, f.mirrorY, f.mirrorZ, f.symmetryRotation,
            BlockPos3i.of(o.getX(), o.getY(), o.getZ())), BlockPos3i.of(center.getX(), center.getY(), center.getZ()));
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

    private static String shapeType(EditorState f) {
        return f.shapePreviewType == null || f.shapePreviewType.isBlank() ? "sphere" : f.shapePreviewType;
    }

    private static void refresh(EditorState f) {
        boolean brush = isSphereBrush(f);
        String type = brush ? "sphere-brush" : shapeType(f);
        int r = brush ? f.brushRadius : f.shapePreviewRadius;
        int h = (int) Math.round(f.shapePreviewHeight);
        String key = type + "|" + r + "|" + (brush ? 0 : h);
        if (key.equals(cachedKey)) return;
        cachedKey = key;
        LongOpenHashSet cells = new LongOpenHashSet();
        if (brush) {   // SphereBrush: dx² + dy² + dz² <= (r + 0.5)²; r=0 is exact single block
            int s = Math.max(0, Math.min(32, r));
            if (s == 0) {
                cells.add(BlockPos.asLong(0, 0, 0));
            } else {
                double bound = s + 0.5;
                double r2 = bound * bound;
                for (int x = -s; x <= s; x++) {
                    for (int y = -s; y <= s; y++) {
                        for (int z = -s; z <= s; z++) {
                            if (x * x + y * y + z * z <= r2) cells.add(BlockPos.asLong(x, y, z));
                        }
                    }
                }
            }
        } else {
            cells.addAll(shape(type, r, h, false));
        }
        int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
        for (long c : cells) {
            int x = BlockPos.unpackLongX(c), y = BlockPos.unpackLongY(c), z = BlockPos.unpackLongZ(c);
            x0 = Math.min(x0, x); y0 = Math.min(y0, y); z0 = Math.min(z0, z);
            x1 = Math.max(x1, x); y1 = Math.max(y1, y); z1 = Math.max(z1, z);
        }
        full = cells;
        surface = outer(cells);
        flipped = brush ? surface : outer(shape(type, r, h, true));
        min = cells.isEmpty() ? BlockPos.ORIGIN : new BlockPos(x0, y0, z0);
        max = cells.isEmpty() ? BlockPos.ORIGIN : new BlockPos(x1, y1, z1);
    }

    private static LongOpenHashSet shape(String type, int r, int h, boolean upsideDown) {
        LongOpenHashSet cells = new LongOpenHashSet();
        EditorShapes.at(type, r, h, BlockPos3i.ORIGIN, upsideDown).generatePositions()
            .forEach(p -> cells.add(BlockPos.asLong(p.getX(), p.getY(), p.getZ())));
        return cells;
    }

    /** The cells of {@code cells} with a side open to the outside. */
    private static BlockPos[] outer(LongOpenHashSet cells) {
        List<BlockPos> outer = new ArrayList<>();
        for (long c : cells) {
            int x = BlockPos.unpackLongX(c), y = BlockPos.unpackLongY(c), z = BlockPos.unpackLongZ(c);
            if (!cells.contains(BlockPos.asLong(x + 1, y, z)) || !cells.contains(BlockPos.asLong(x - 1, y, z))
                || !cells.contains(BlockPos.asLong(x, y + 1, z)) || !cells.contains(BlockPos.asLong(x, y - 1, z))
                || !cells.contains(BlockPos.asLong(x, y, z + 1)) || !cells.contains(BlockPos.asLong(x, y, z - 1))) {
                outer.add(new BlockPos(x, y, z));
            }
        }
        return outer.toArray(new BlockPos[0]);
    }
}
