package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * The viewport's block ghosts, one place for all: the shape tool's and the sphere brushes' (in their material, or as
 * outlines when it names no block), the clipboard's paste ghost (or its box until its blocks arrive), the move/clone
 * drag ghost, the selection point's cube and the tree's silhouette.
 * <p>
 * The block ghosts are {@link GhostMesh}es: built once when what they show changes, then only drawn each frame where
 * they are (running every block's model every frame took 46 ms a frame for a 4096-block paste ghost). The cells come
 * from {@link GhostPreviewRenderer} (the shape's, from the code that places it) and {@link ClipboardGhostStore}.
 */
public final class GhostBlockRenderer {

    /** Past this many surface cells a shape's ghost isn't drawn (its bounding box still is). */
    private static final int MAX_SHAPE_CELLS = 20000;

    private static final GhostMesh SHAPE_BLOCKS = GhostMesh.blocks();
    private static final GhostMesh SHAPE_OUTLINES = GhostMesh.outlines();
    private static final GhostMesh PASTE = GhostMesh.blocks();
    private static final GhostMesh DRAG = GhostMesh.blocks();
    /** The shape ghost's key: its cells (the same array while unchanged) and its block. */
    private static Object[] shapeKey = new Object[2];

    private GhostBlockRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(GhostBlockRenderer::render);
    }

    public static BlockPos pasteAnchor() {
        BlockHitResult bhr = ViewportRaycastManager.previewHit();
        return bhr == null ? null : bhr.getBlockPos().offset(bhr.getSide());
    }

    private static void render(WorldRenderContext context) {
        if (!EditorState.get().ghostPreview) return;
        long t0 = System.nanoTime();
        renderGhosts(context);
        GhostStats.textured(System.nanoTime() - t0);
    }

    private static void renderGhosts(WorldRenderContext context) {
        EditorState f = EditorState.get();
        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d cam = context.camera().getPos();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            // 1. the shape / sphere brush ghost
            if (GhostPreviewRenderer.active(f)) renderShape(matrices, cam, f);

            // 2. the clipboard's paste ghost: its blocks, or its box until they arrive
            if (f.clipboardPreviewActive && f.clipboardW > 0 && f.clipboardH > 0 && f.clipboardD > 0) {
                Map<BlockPos, Integer> blocks = ClipboardGhostStore.getBlocks();
                BlockPos anchor = pasteAnchor();
                if (!blocks.isEmpty() && anchor != null) {
                    if (!PASTE.builtFor(blocks)) PASTE.buildBlocks(blocks, resolve(blocks), PreviewPalette.A_BLOCK);
                    PASTE.draw(matrices, cam, anchor);
                } else {
                    ClipboardPasteGhostRenderer.renderPastePreview(context, f, anchor);
                }
            }

            // 3. the selection point's cube (AXIOM style)
            if (f.selectionPosToolActive) renderSelectionPosPreview(context, f);

            // 4. the tree's silhouette (as the server will grow it)
            if (f.treePlantToolActive) TreePreviewRenderer.renderTreePreview(context, f);

            // 5. the other builder tools: the selection's blocks extruded, stacked, rotated or flipped
            BuilderGhosts.render(matrices, cam, f);

            // 6. a move/clone being dragged: the selection's blocks where they'd land
            int[] offset = SelectionGrabHandler.builderGhostOffset();
            if (offset != null && f.selectionPos1 != null && f.selectionPos2 != null) {
                Map<BlockPos, Integer> drag = ClipboardGhostStore.getDragBlocks();
                if (!drag.isEmpty()) {
                    if (!DRAG.builtFor(drag)) DRAG.buildBlocks(drag, resolve(drag), PreviewPalette.A_BLOCK_DRAG);
                    BlockPos min = new BlockPos(
                        Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
                        Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()),
                        Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
                    DRAG.draw(matrices, cam, min.add(offset[0], offset[1], offset[2]));
                }
            }
        } finally {
            RenderSystem.disableBlend();
        }
    }

    /**
     * The shape tool's or a sphere brush's ghost, one layer: in its material when it names a block (a brush's block,
     * not the shape panel's), else as an outline round each surface cell.
     */
    private static void renderShape(MatrixStack matrices, Vec3d cam, EditorState f) {
        BlockPos center = GhostPreviewRenderer.center();
        BlockPos[] cells = GhostPreviewRenderer.surface();
        if (center == null || cells.length == 0 || cells.length > MAX_SHAPE_CELLS) return;
        String material = GhostPreviewRenderer.isSphereBrush(f) ? f.brushBlock : f.shapePreviewMaterial;
        BlockState state = stateOf(material);
        if (state != null) {
            if (shapeKey[0] != cells || !state.equals(shapeKey[1]) || !SHAPE_BLOCKS.builtFor(shapeKey)) {
                shapeKey = new Object[]{cells, state};
                Map<BlockPos, BlockState> at = new HashMap<>(cells.length * 2);
                for (BlockPos p : cells) at.put(p, state);
                SHAPE_BLOCKS.buildBlocks(shapeKey, at, PreviewPalette.A_BLOCK);
            }
            SHAPE_BLOCKS.draw(matrices, cam, center);
        } else {
            if (!SHAPE_OUTLINES.builtFor(cells)) {
                SHAPE_OUTLINES.buildOutlines(cells, cells,
                    PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_GHOST);
            }
            SHAPE_OUTLINES.draw(matrices, cam, center);
        }
    }

    /** The clipboard's raw ids as states (air and unknown ids skipped). */
    private static Map<BlockPos, BlockState> resolve(Map<BlockPos, Integer> blocks) {
        Map<BlockPos, BlockState> out = new HashMap<>(blocks.size() * 2);
        for (Map.Entry<BlockPos, Integer> e : blocks.entrySet()) {
            BlockState s = ClipboardGhostStore.resolveState(e.getValue());
            if (s != null) out.put(e.getKey(), s);
        }
        return out;
    }

    /** The block a material pattern shows (its first block), or null if it names none. */
    private static BlockState stateOf(String pattern) {
        String id = firstBlock(pattern);
        if (id == null) return null;
        Identifier key = Identifier.tryParse(id);
        if (key == null || !Registries.BLOCK.containsId(key)) return null;
        BlockState s = Registries.BLOCK.get(key).getDefaultState();
        return s.isAir() ? null : s;
    }

    /**
     * The block a ghost shows: the first block of {@code pattern} ("50%stone,dirt" is stone, "oak_stairs[facing=east]"
     * is oak stairs), or null if it names none.
     */
    static String firstBlock(String pattern) {
        if (pattern == null || pattern.isBlank()) return null;
        String first = pattern.split(",")[0].trim();
        int pct = first.indexOf('%');
        if (pct >= 0) first = first.substring(pct + 1).trim();
        int bracket = first.indexOf('[');
        if (bracket >= 0) first = first.substring(0, bracket);
        return first.isEmpty() || Identifier.tryParse(first) == null ? null : first;
    }

    private static void renderSelectionPosPreview(WorldRenderContext context, EditorState f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockHitResult bhr = ViewportRaycastManager.previewHit();
        if (mc == null || bhr == null || bhr.getType() != HitResult.Type.BLOCK) return;
        BlockPos target = bhr.getBlockPos();

        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d camPos = context.camera().getPos();

        float r = PreviewPalette.ghostR(), g = PreviewPalette.ghostG(), b = PreviewPalette.ghostB();
        float a = PreviewPalette.A_GHOST;

        RenderSystem.depthMask(false);
        try {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        } catch (Exception e) {
            RenderSystem.depthMask(true);
            return;
        }

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f matrix = matrices.peek().getPositionMatrix();
        try {
            Tessellator tess = Tessellator.getInstance();
            BufferBuilder bb = tess.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            ColoredCubeBatchRenderer.renderCube(bb, matrix, target.getX(), target.getY(), target.getZ(), r, g, b, a);
            BuiltBuffer built = bb.end();
            BufferRenderer.drawWithGlobalProgram(built);
        } catch (Exception ignored) {}
        matrices.pop();
        RenderSystem.depthMask(true);
    }
}
