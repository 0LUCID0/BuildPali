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
 * drag ghost, the selection point's cube, the tree's silhouette and the gradient tool's painted selection.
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
    /** The blocks a paste's air takes away where it lands now (red); keyed by the clipboard and the anchor. */
    private static final GhostMesh PASTE_REMOVED = GhostMesh.blocks();
    private static Object[] pasteRemovedKey = new Object[2];
    /** The blocks a shape in air takes away (red); keyed by its cells and centre. */
    private static final GhostMesh SHAPE_REMOVED = GhostMesh.blocks();
    private static Object[] shapeRemovedKey = new Object[2];
    /** The shape ghost's key: its cells (the same array while unchanged) and its block. */
    private static Object[] shapeKey = new Object[2];

    /**
     * The cells of a paste that are air: inside the clipboard's box, with no block of its own (the server sends only
     * the blocks; a paste without -a puts air in the rest).
     */
    private static java.util.List<BlockPos> clipboardAir(Map<BlockPos, Integer> blocks) {
        int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE, z0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : blocks.keySet()) {
            x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
            x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
        }
        java.util.List<BlockPos> air = new java.util.ArrayList<>();
        long volume = (long) (x1 - x0 + 1) * (y1 - y0 + 1) * (z1 - z0 + 1);
        if (blocks.isEmpty() || volume > GhostRemovals.MAX_CHECKED) return air;
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!blocks.containsKey(p)) air.add(p);
                }
        return air;
    }

    /** Draws {@code mesh}: the cells of {@code cleared} with a block in the world now, red, rebuilt when the key changes. */
    private static Object[] drawRemoved(GhostMesh mesh, Object[] key, Object what, BlockPos anchor,
                                        java.util.function.Supplier<Iterable<BlockPos>> cleared, MatrixStack matrices, Vec3d cam) {
        if (key[0] != what || !anchor.equals(key[1]) || !mesh.builtFor(key)) {
            key = new Object[]{what, anchor};
            Map<BlockPos, BlockState> cells = new HashMap<>();
            GhostRemovals.add(cells, anchor, cleared.get());
            mesh.buildBlocks(key, cells, PreviewPalette.A_BLOCK);
        }
        mesh.draw(matrices, cam, anchor);
        return key;
    }

    private GhostBlockRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(GhostBlockRenderer::render);
    }

    /** True only while the BuildPali editor is open with the paste placement tool armed and a non-empty clipboard. */
    public static boolean shouldRenderPastePreview(EditorState f) {
        if (f == null || !f.clipboardPreviewActive || f.clipboardW <= 0 || f.clipboardH <= 0 || f.clipboardD <= 0) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc != null
                && mc.currentScreen instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliOwoMainScreen
                && "paste_place".equals(f.activeTool);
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
            try {
                if (GhostPreviewRenderer.active(f)) renderShape(matrices, cam, f);
            } catch (Throwable t) {
                // Ignore transient matrix or state errors in subpass
            }

            // 2. the clipboard's paste ghost: its blocks, or its box until they arrive
            try {
                if (shouldRenderPastePreview(f)) {
                    Map<BlockPos, Integer> blocks = ClipboardGhostStore.getBlocks();
                    BlockPos anchor = pasteAnchor();
                    if (!blocks.isEmpty() && anchor != null) {
                        if (!PASTE.builtFor(blocks)) PASTE.buildBlocks(blocks, resolve(blocks), PreviewPalette.A_BLOCK);
                        PASTE.draw(matrices, cam, anchor);
                        pasteRemovedKey = drawRemoved(PASTE_REMOVED, pasteRemovedKey, blocks, anchor,
                            () -> clipboardAir(blocks), matrices, cam);
                    } else {
                        ClipboardPasteGhostRenderer.renderPastePreview(context, f, anchor);
                    }
                }
            } catch (Throwable t) {
            }

            // 3. the selection point's cube (AXIOM style)

            // 4. the tree's silhouette (as the server will grow it)
            try {
                if (f.treePlantToolActive) TreePreviewRenderer.renderTreePreview(context, f);
            } catch (Throwable t) {
            }

            // 5. the other builder tools: the selection's blocks extruded, stacked, rotated or flipped
            try {
                BuilderGhosts.render(matrices, cam, f);
            } catch (Throwable t) {
            }

            // 6. a move/clone being dragged: the selection's blocks where they'd land
            try {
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
            } catch (Throwable t) {
            }

            // 7. the gradient tool picking its end: the selection as it would be painted
            try {
                GradientGhost.render(matrices, cam, f);
            } catch (Throwable t) {
            }

            // 8. the maze panel's preview: the maze its Generate button would make
            try {
                MazePreview.render(matrices, cam, f);
            } catch (Throwable t) {
            }

            // 8b. the tools that showed nothing before the click: the text's letters, what a magic select or a click
            // replace takes, where a feature grows, a structure's size
            try {
                TextToolPreview.render(matrices, cam, f);
            } catch (Throwable t) {
            }
            try {
                ToolTargetPreviews.render(matrices, cam, f);
            } catch (Throwable t) {
            }

            // 9. AI Structure Holographic Ghost Preview before physical placement
            try {
                AiStructureGhostPreview.render(matrices, cam, f);
            } catch (Throwable t) {
            }
        } finally {
            RenderSystem.disableBlend();
        }
    }

    /**
     * The shape tool's or a sphere brush's ghost, one layer: in its material when it names a block (a brush's block,
     * not the shape panel's) and fits the cell budget, else as a stride-sampled LOD outline round the surface cells.
     */
    private static void renderShape(MatrixStack matrices, Vec3d cam, EditorState f) {
        BlockPos center = GhostPreviewRenderer.center();
        BlockPos[] cells = GhostPreviewRenderer.surface();
        if (center == null || cells.length == 0) return;

        boolean lodOutlineOnly = cells.length > MAX_SHAPE_CELLS;
        String material = GhostPreviewRenderer.isSphereBrush(f) ? f.brushBlock : f.shapePreviewMaterial;
        String first = firstBlock(material);
        if (!lodOutlineOnly && first != null && (first.equals("air") || first.equals("minecraft:air"))) {
            // a shape in air takes blocks away: those standing in it, red (its outline where nothing stands)
            shapeRemovedKey = drawRemoved(SHAPE_REMOVED, shapeRemovedKey, cells, center, () -> java.util.Arrays.asList(cells), matrices, cam);
            if (!SHAPE_REMOVED.isEmpty()) return;
        }
        BlockState state = lodOutlineOnly ? null : stateOf(material);
        if (state != null) {
            if (shapeKey[0] != cells || !state.equals(shapeKey[1]) || !SHAPE_BLOCKS.builtFor(shapeKey)) {
                shapeKey = new Object[]{cells, state};
                Map<BlockPos, BlockState> at = new HashMap<>(cells.length * 2);
                for (BlockPos p : cells) at.put(p, state);
                SHAPE_BLOCKS.buildBlocks(shapeKey, at, PreviewPalette.A_BLOCK);
            }
            if (!SHAPE_BLOCKS.isEmpty()) {
                SHAPE_BLOCKS.draw(matrices, cam, center);
                return;
            }
        }
        if (lodOutlineOnly) {
            // a big shape: one see-through skin over all its surface (built once per shape). It drew a line box on
            // every few cells instead - an even field of holes, hard on the eyes (and unpleasant to look at for anyone
            // bothered by clusters of holes)
            if (!SHAPE_HULL.builtFor(cells)) {
                it.unimi.dsi.fastutil.longs.LongOpenHashSet set = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(cells.length * 2);
                for (BlockPos p : cells) set.add(p.asLong());
                int argb = (0x38 << 24) | (Math.round(PreviewPalette.ghostR() * 255) << 16)
                    | (Math.round(PreviewPalette.ghostG() * 255) << 8) | Math.round(PreviewPalette.ghostB() * 255);
                SHAPE_HULL.buildHull(cells, set, argb);
            }
            SHAPE_HULL.draw(matrices, cam, center);
            return;
        }
        // Fallback to outline if no block state or if block state has no model
        if (!SHAPE_OUTLINES.builtFor(cells)) {
            SHAPE_OUTLINES.buildOutlines(cells, cells,
                PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_GHOST);
        }
        SHAPE_OUTLINES.draw(matrices, cam, center);
    }

    /** A big shape's ghost: the skin over its surface cells. */
    private static final GhostMesh SHAPE_HULL = GhostMesh.outlines();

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
    static BlockState stateOf(String pattern) {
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
}
