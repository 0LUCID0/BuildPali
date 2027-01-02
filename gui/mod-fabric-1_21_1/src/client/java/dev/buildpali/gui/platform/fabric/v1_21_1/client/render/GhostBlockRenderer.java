package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import net.minecraft.block.enums.StairShape;
import net.minecraft.block.StairsBlock;
import dev.buildpali.core.platform.fabric.v1_21_1.world.SliceTurn;
import dev.buildpali.core.platform.fabric.v1_21_1.world.MinecraftStateTransformer;
import dev.buildpali.core.platform.fabric.v1_21_1.service.SymmetryState;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.buildpali.core.logic.edit.mask.MaskParser;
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
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    private static final int MAX_STATE_LOOKUPS = 10_000;

    /** The shape's ghost at each place the symmetry repeats it; without one only the first. */
    private static final List<ShapeCopy> SHAPE_COPIES = new ArrayList<>();
    /** The plain outlines and the skins of big shapes, the same at every place: upright, and upside down across a mirror. */
    private static final GhostMesh[] SHAPE_OUTLINES = {GhostMesh.outlines(), GhostMesh.outlines()};
    private static final GhostMesh[] SHAPE_HULL = {GhostMesh.outlines(), GhostMesh.outlines()};
    private static final GhostMesh PASTE = GhostMesh.blocks();
    private static final GhostMesh DRAG = GhostMesh.blocks();
    /** The blocks a paste's air takes away where it lands now (red+X); keyed by the clipboard and the anchor. */
    private static final GhostMesh PASTE_REMOVED = GhostMesh.blocks();
    private static Object[] pasteRemovedKey = new Object[3];
    /** Overwrite outlines (pale yellow wireframe on existing non-air cells replaced by placed blocks). */
    private static final GhostMesh PASTE_OVERWRITE = GhostMesh.outlines();
    private static Object[] pasteOverwriteKey = new Object[3];
    private static final GhostMesh DRAG_OVERWRITE = GhostMesh.outlines();
    private static Object[] dragOverwriteKey = new Object[3];
    /** Standalone protection-skipped state meshes (gray + hatch) used over simplified or air ghosts. */
    private static final GhostMesh PASTE_SKIPPED = GhostMesh.outlines();
    private static Object[] pasteSkippedKey = new Object[3];
    private static final GhostMesh DRAG_SKIPPED = GhostMesh.outlines();
    private static Object[] dragSkippedKey = new Object[3];
    /** Simplified large-ghost fallbacks (outer surface + bounding box outline). */
    private static final GhostMesh PASTE_FALLBACK = GhostMesh.outlines();
    private static final GhostMesh DRAG_FALLBACK = GhostMesh.outlines();
    /** Cached skipped sets & revisions to avoid rebuilding block-model meshes when anchor moves outside claims. */
    private static Set<BlockPos> pasteBlocksSkipped = Set.of();
    private static Object pasteBlocksSrc;
    private static Set<BlockPos> dragBlocksSkipped = Set.of();
    private static Object dragBlocksSrc;

    private static Set<BlockPos> computeSkippedCells(Iterable<BlockPos> relCells, BlockPos anchor) {
        if (!GhostSemanticOverlay.hasProtectedSkipPredicate() || anchor == null) {
            return Set.of();
        }
        Set<BlockPos> skipped = new HashSet<>();
        int checked = 0;
        for (BlockPos rel : relCells) {
            if (++checked > MAX_STATE_LOOKUPS) break;
            BlockPos worldPos = anchor.add(rel);
            if (GhostSemanticOverlay.isProtectedSkipped(worldPos)) {
                skipped.add(rel);
            }
        }
        return skipped.isEmpty() ? Set.of() : skipped;
    }

    private static List<BlockPos> computeOverwriteCells(Iterable<BlockPos> relCells, BlockPos anchor, Set<BlockPos> excluded) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null || anchor == null) return List.of();
        List<BlockPos> out = new ArrayList<>();
        BlockPos.Mutable mut = new BlockPos.Mutable();
        int checked = 0;
        for (BlockPos rel : relCells) {
            if (++checked > MAX_STATE_LOOKUPS) break;
            if (excluded != null && excluded.contains(rel)) continue;
            mut.set(anchor.getX() + rel.getX(), anchor.getY() + rel.getY(), anchor.getZ() + rel.getZ());
            try {
                if (!world.getBlockState(mut).isAir()) {
                    out.add(rel);
                }
            } catch (RuntimeException ignored) {
            }
        }
        return out;
    }

    private static Object[] drawSkippedOverlay(GhostMesh mesh, Object[] key, Object what, BlockPos anchor,
                                               Set<BlockPos> skipped, MatrixStack matrices, Vec3d cam) {
        if (skipped == null || skipped.isEmpty()) return key;
        long rev = GhostSemanticOverlay.revision();
        if (key[0] != what || !anchor.equals(key[1]) || !Long.valueOf(rev).equals(key[2]) || !mesh.builtFor(key)) {
            key = new Object[]{what, anchor, rev};
            mesh.buildSemanticCells(key, List.of(), skipped);
        }
        mesh.draw(matrices, cam, anchor);
        return key;
    }

    private static Object[] drawOverwriteOverlay(GhostMesh mesh, Object[] key, Object what, BlockPos anchor,
                                                 Iterable<BlockPos> relCells, Set<BlockPos> excluded,
                                                 MatrixStack matrices, Vec3d cam) {
        long rev = GhostSemanticOverlay.revision();
        if (key[0] != what || !anchor.equals(key[1]) || !Long.valueOf(rev).equals(key[2]) || !mesh.builtFor(key)) {
            key = new Object[]{what, anchor, rev};
            mesh.buildOverwriteOutlines(key, computeOverwriteCells(relCells, anchor, excluded));
        }
        mesh.draw(matrices, cam, anchor);
        return key;
    }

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

    /** Draws {@code mesh}: the cells of {@code cleared} with a block in the world now, red+X, rebuilt when the key changes. */
    private static Object[] drawRemoved(GhostMesh mesh, Object[] key, Object what, BlockPos anchor,
                                        Set<BlockPos> skipped,
                                        java.util.function.Supplier<Iterable<BlockPos>> cleared, MatrixStack matrices, Vec3d cam) {
        long rev = GhostSemanticOverlay.revision();
        if (key[0] != what || !anchor.equals(key[1]) || !Long.valueOf(rev).equals(key[2]) || !mesh.builtFor(key)) {
            key = new Object[]{what, anchor, rev};
            Map<BlockPos, BlockState> cells = new HashMap<>();
            GhostRemovals.add(cells, anchor, cleared.get());
            if (skipped != null && !skipped.isEmpty()) {
                for (BlockPos sp : skipped) cells.remove(sp);
            }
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
                && mc.currentScreen instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.EditorUiSurface
                && "paste_place".equals(f.activeTool);
    }

    public static BlockPos pasteAnchor() {
        BlockHitResult bhr = ViewportRaycastManager.previewHit();
        return bhr == null ? null : bhr.getBlockPos().offset(bhr.getSide());
    }

    private static void render(WorldRenderContext context) {
        if (!EditorState.get().ghostPreview) {
            GhostStats.reset();
            return;
        }
        long t0 = System.nanoTime();
        renderGhosts(context);
        GhostStats.textured(System.nanoTime() - t0);
    }

    private static int simplifyLimit(EditorState f) {
        return f != null ? Math.max(500, Math.min(50_000, f.ghostSimplifyThreshold)) : 5000;
    }

    private static void renderGhosts(WorldRenderContext context) {
        EditorState f = EditorState.get();
        MatrixStack matrices = context.matrixStack();
        if (matrices == null) return;
        Vec3d cam = context.camera().getPos();
        int limit = simplifyLimit(f);
        GhostStats.beginFrame();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            // 1. the shape / sphere brush ghost
            try {
                if (GhostPreviewRenderer.active(f)) renderShape(matrices, cam, f, limit);
            } catch (Throwable t) {
                // Ignore transient matrix or state errors in subpass
            }

            // 2. the clipboard's paste ghost: its blocks, or its box until they arrive
            try {
                if (shouldRenderPastePreview(f)) {
                    Map<BlockPos, Integer> blocks = ClipboardGhostStore.getBlocks();
                    BlockPos anchor = pasteAnchor();
                    if (!blocks.isEmpty() && anchor != null) {
                        Set<BlockPos> skipped = computeSkippedCells(blocks.keySet(), anchor);
                        if (blocks.size() > limit) {
                            GhostStats.markSimplified(blocks.size(), limit);
                            if (!PASTE_FALLBACK.builtFor(blocks)) {
                                PASTE_FALLBACK.buildLargeFallback(blocks, blocks.keySet(), PreviewPalette.ghostSurfaceFillColor(),
                                    PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_OUTLINE);
                            }
                            PASTE_FALLBACK.draw(matrices, cam, anchor);
                            pasteRemovedKey = drawRemoved(PASTE_REMOVED, pasteRemovedKey, blocks, anchor, skipped,
                                () -> clipboardAir(blocks), matrices, cam);
                            pasteSkippedKey = drawSkippedOverlay(PASTE_SKIPPED, pasteSkippedKey, blocks, anchor, skipped, matrices, cam);
                        } else {
                            if (!PASTE.builtFor(blocks) || pasteBlocksSrc != blocks || !skipped.equals(pasteBlocksSkipped)) {
                                pasteBlocksSrc = blocks;
                                pasteBlocksSkipped = skipped;
                                PASTE.buildBlocks(blocks, resolve(blocks), skipped, PreviewPalette.A_BLOCK);
                            }
                            PASTE.draw(matrices, cam, anchor);
                            pasteRemovedKey = drawRemoved(PASTE_REMOVED, pasteRemovedKey, blocks, anchor, skipped,
                                () -> clipboardAir(blocks), matrices, cam);
                            if (f.ghostHighlightOverwrite) {
                                pasteOverwriteKey = drawOverwriteOverlay(PASTE_OVERWRITE, pasteOverwriteKey, blocks, anchor,
                                    blocks.keySet(), skipped, matrices, cam);
                            }
                        }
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
                        BlockPos min = new BlockPos(
                            Math.min(f.selectionPos1.getX(), f.selectionPos2.getX()),
                            Math.min(f.selectionPos1.getY(), f.selectionPos2.getY()),
                            Math.min(f.selectionPos1.getZ(), f.selectionPos2.getZ()));
                        BlockPos dragAnchor = min.add(offset[0], offset[1], offset[2]);
                        Set<BlockPos> skipped = computeSkippedCells(drag.keySet(), dragAnchor);
                        if (drag.size() > limit) {
                            GhostStats.markSimplified(drag.size(), limit);
                            if (!DRAG_FALLBACK.builtFor(drag)) {
                                DRAG_FALLBACK.buildLargeFallback(drag, drag.keySet(), PreviewPalette.ghostSurfaceFillColor(),
                                    PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_OUTLINE);
                            }
                            DRAG_FALLBACK.draw(matrices, cam, dragAnchor);
                            dragSkippedKey = drawSkippedOverlay(DRAG_SKIPPED, dragSkippedKey, drag, dragAnchor, skipped, matrices, cam);
                        } else {
                            if (!DRAG.builtFor(drag) || dragBlocksSrc != drag || !skipped.equals(dragBlocksSkipped)) {
                                dragBlocksSrc = drag;
                                dragBlocksSkipped = skipped;
                                DRAG.buildBlocks(drag, resolve(drag), skipped, PreviewPalette.A_BLOCK_DRAG);
                            }
                            DRAG.draw(matrices, cam, dragAnchor);
                            if (f.ghostHighlightOverwrite) {
                                dragOverwriteKey = drawOverwriteOverlay(DRAG_OVERWRITE, dragOverwriteKey, drag, dragAnchor,
                                    drag.keySet(), skipped, matrices, cam);
                            }
                        }
                    }
                }
            } catch (Throwable t) {
            }

            // 7. the gradient tool picking its end: the selection as it would be painted
            try {
                GradientGhost.render(matrices, cam, f);
            } catch (Throwable t) {
            }

            // 7b. the slope tool picking its second point: the blocks it would put in and take away
            try {
                SlopePreview.render(matrices, cam, f);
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
            GhostStats.endFrame();
            RenderSystem.disableBlend();
        }
    }

    /**
     * The shape tool's or a sphere brush's ghost, one layer at each place the symmetry repeats it: in its material when it
     * names a block (a brush's block, not the shape panel's) and all of them fit the threshold budget, else as a simplified
     * outer surface + outline hull.
     */
    private static void renderShape(MatrixStack matrices, Vec3d cam, EditorState f, int limit) {
        BlockPos center = GhostPreviewRenderer.center();
        if (center == null || GhostPreviewRenderer.surface().length == 0) return;
        List<SymmetryState.Center> copies = GhostPreviewRenderer.copies(center);
        int cellLimit = Math.min(MAX_SHAPE_CELLS, limit);
        long cells = (long) GhostPreviewRenderer.surface().length * copies.size();
        if (cells > cellLimit) GhostStats.markSimplified((int) Math.min(Integer.MAX_VALUE, cells), cellLimit);
        while (SHAPE_COPIES.size() < copies.size()) SHAPE_COPIES.add(new ShapeCopy());
        BlockState state = stateOf(shapeMaterial(f));
        if (cells > cellLimit || state == null || !(state.getBlock() instanceof StairsBlock) || copies.stream().noneMatch(c -> c.turn().diagonal())) {
            cornersKey = null;
            corners = Map.of();
        } else {
            List<Object> key = List.of(copies, state, GhostPreviewRenderer.surface(), GhostSemanticOverlay.revision());
            if (!key.equals(cornersKey)) {
                cornersKey = key;
                corners = new HashMap<>();
                shown(f, copies).forEach((pos, s) -> {
                    if (s.get(StairsBlock.SHAPE) != StairShape.STRAIGHT) corners.put(pos, s);
                });
            }
        }
        for (int i = 0; i < copies.size(); i++) SHAPE_COPIES.get(i).render(matrices, cam, f, copies.get(i), cells > cellLimit);
    }

    /** Corner stairs of the ghost by their place in the world: their shape depends on the stairs beside them. */
    private static Map<BlockPos, BlockState> corners = Map.of();
    private static Object cornersKey;

    /** Every block the click would place at {@code copies}, by its place in the world, turned and shaped as the server does it. */
    public static Map<BlockPos, BlockState> shown(EditorState f, List<SymmetryState.Center> copies) {
        Map<BlockPos, BlockState> out = new HashMap<>();
        Set<BlockPos> made = new HashSet<>();
        for (SymmetryState.Center copy : copies) {
            BlockState state = shapeState(f, copy);
            if (state == null) return Map.of();
            boolean corner = copy.turn().diagonal() && SliceTurn.isCorner(state);
            for (BlockPos p : GhostPreviewRenderer.all(copy)) {
                BlockPos at = p.add(copy.pos().getX(), copy.pos().getY(), copy.pos().getZ());
                out.put(at, state);
                if (corner) made.add(at);
                else made.remove(at);
            }
        }
        ClientWorld world = MinecraftClient.getInstance().world;
        Map<BlockPos, BlockState> shaped = new HashMap<>();
        for (BlockPos at : made) shaped.put(at, SliceTurn.beside(out.get(at), at, p -> out.containsKey(p) ? out.get(p) : world.getBlockState(p)));
        out.putAll(shaped);
        return out;
    }

    /** What the shape's ghost puts in every cell of {@code copy}: its material turned as the server turns it, or null. */
    private static BlockState shapeState(EditorState f, SymmetryState.Center copy) {
        BlockState state = stateOf(shapeMaterial(f));
        return state == null ? null : copy.turn().turn(state);
    }

    private static String shapeMaterial(EditorState f) {
        return GhostPreviewRenderer.isSphereBrush(f) ? f.brushBlock : f.shapePreviewMaterial;
    }

    /** The shape's ghost at one place: its meshes, each built again only when what it shows has changed. */
    private static final class ShapeCopy {
        private final GhostMesh blocks = GhostMesh.blocks();
        /** The blocks a shape in air takes away (red+X); keyed by its cells and centre. */
        private final GhostMesh removed = GhostMesh.blocks();
        private final GhostMesh overwrite = GhostMesh.outlines(), skippedCells = GhostMesh.outlines();
        private Object[] blocksKey = new Object[5], removedKey = new Object[3], overwriteKey = new Object[3], skippedKey = new Object[3];

        void render(MatrixStack matrices, Vec3d cam, EditorState f, SymmetryState.Center copy, boolean simplified) {
            BlockPos center = new BlockPos(copy.pos().getX(), copy.pos().getY(), copy.pos().getZ());
            BlockPos[] cells = GhostPreviewRenderer.surface(copy);
            int upsideDown = cells == GhostPreviewRenderer.surface() ? 0 : 1;
            String first = firstBlock(shapeMaterial(f));
            Set<BlockPos> skipped = computeSkippedCells(Arrays.asList(cells), center);

            if (!simplified && first != null && (first.equals("air") || first.equals("minecraft:air"))) {
                // a shape in air takes blocks away: those standing in it, red+X; protection-skipped cells show gray+hatch
                removedKey = drawRemoved(removed, removedKey, cells, center, skipped, () -> Arrays.asList(cells), matrices, cam);
                skippedKey = drawSkippedOverlay(skippedCells, skippedKey, cells, center, skipped, matrices, cam);
                if (!removed.isEmpty() || !skipped.isEmpty()) return;
            }
            BlockState state = simplified ? null : shapeState(f, copy);
            if (state != null) {
                Map<BlockPos, BlockState> shaped = copy.turn().diagonal() ? corners : Map.of();
                if (blocksKey[0] != cells || !state.equals(blocksKey[1]) || !skipped.equals(blocksKey[2]) || blocksKey[4] != shaped || !blocks.builtFor(blocksKey)) {
                    blocksKey = new Object[]{cells, state, skipped, Long.valueOf(GhostSemanticOverlay.revision()), shaped};
                    Map<BlockPos, BlockState> at = new HashMap<>(cells.length * 2);
                    for (BlockPos p : cells) at.put(p, shaped.getOrDefault(p.add(center), state));
                    blocks.buildBlocks(blocksKey, at, skipped, PreviewPalette.A_BLOCK);
                }
                if (!blocks.isEmpty()) {
                    blocks.draw(matrices, cam, center);
                    if (f.ghostHighlightOverwrite) {
                        overwriteKey = drawOverwriteOverlay(overwrite, overwriteKey, cells, center,
                            Arrays.asList(cells), skipped, matrices, cam);
                    }
                    return;
                }
            }
            GhostMesh plain = (simplified ? SHAPE_HULL : SHAPE_OUTLINES)[upsideDown];
            if (!plain.builtFor(cells)) {
                if (simplified) {
                    plain.buildLargeFallback(cells, Arrays.asList(cells), PreviewPalette.ghostSurfaceFillColor(),
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_OUTLINE);
                } else {   // no block state, or one without a model
                    plain.buildOutlines(cells, cells,
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_GHOST);
                }
            }
            plain.draw(matrices, cam, center);
            skippedKey = drawSkippedOverlay(skippedCells, skippedKey, cells, center, skipped, matrices, cam);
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

    /** The block a material pattern shows (its first block, in the state it names), or null if it names none. */
    static BlockState stateOf(String pattern) {
        if (firstBlock(pattern) == null) return null;
        String first = firstPart(pattern);
        int data = first.indexOf('{');
        BlockState s = MinecraftStateTransformer.parse(data < 0 ? first : first.substring(0, data));
        return s == null || s.isAir() ? null : s;
    }

    /**
     * The block a ghost shows: the first block of {@code pattern} ("weight(50,stone),dirt" is stone,
     * "oak_stairs[facing=east]" is oak stairs), or null if it names none.
     */
    static String firstBlock(String pattern) {
        if (pattern == null || pattern.isBlank()) return null;
        String first = firstPart(pattern);
        int bracket = first.indexOf('[');
        if (bracket >= 0) first = first.substring(0, bracket);
        return first.isEmpty() || first.contains("(") || Identifier.tryParse(first) == null ? null : first;
    }

    /** The first part of {@code pattern} without its weight, with its state. */
    private static String firstPart(String pattern) {
        String first = MaskParser.splitTop(pattern, ',', false).get(0).trim();
        while (first.startsWith("(") && first.endsWith(")") && first.length() >= 2) {
            first = MaskParser.splitTop(first.substring(1, first.length() - 1), ',', false).get(0).trim();
        }
        if (first.toLowerCase(java.util.Locale.ROOT).startsWith("weight(") && first.endsWith(")")) {
            var wArgs = MaskParser.splitTop(first.substring("weight(".length(), first.length() - 1), ',', false);
            if (wArgs.size() == 2) first = wArgs.get(1).trim();
        }
        int pct = first.indexOf('%');
        return pct >= 0 ? first.substring(pct + 1).trim() : first;
    }
}
