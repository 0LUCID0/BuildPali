package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ScreenLasso;
import org.joml.Matrix4f;

/**
 * 3D overlay render coordinator.
 * Dispatches bounding boxes, shape outlines, tools (ruler, line, catenary, lasso, builder previews),
 * and gizmo visuals during in-game rendering.
 *
 * Delegated components:
 * - {@link SelectionHandleRenderer}: Draws primitives, boxes, quads, and face drag handles.
 * - {@link CatenaryCurveRenderer}: Evaluates hyperbolic curves for catenary tool.
 * - {@link SymmetryMirrorRenderer}: Renders reflection planes and rotation axes.
 */
public final class SelectionBoxRenderer {

    private static final float SEL_A = PreviewPalette.A_OUTLINE;
    private static final float CLB_A = PreviewPalette.A_OUTLINE;

    /** The selection box's edges where blocks hide them. */
    private static final float OCCLUDED_A = 0.28f;

    /** The extra selections' shape drawings, by extra (the same record while it stays). */
    private static final java.util.Map<EditorState.SelectionRegion, SelectionSkin> EXTRA_SKINS = new java.util.IdentityHashMap<>();

    private SelectionBoxRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(SelectionBoxRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();
        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        Vec3d camPos = context.camera().getPos();


        // a shaped selection as blocks (its outer faces, worked out off this thread), and the box select drawing a
        // shape: that shape as it goes, not a box. Both are drawn before the camera translate below (the mesh moves
        // itself)
        int skinArgb = (0x55 << 24) | (Math.round(PreviewPalette.selectionR() * 255) << 16)
            | (Math.round(PreviewPalette.selectionG() * 255) << 8) | Math.round(PreviewPalette.selectionB() * 255);
        // the selection a tool is making, as it will be (the server's combine rule, RegionSetOps): a lasso loop, or a
        // box select's box or shape in the set mode on - drawn the same way the selection then is
        dev.buildpali.api.region.Region dragShape = null;
        Object dragKey = null;
        dev.buildpali.api.region.Region lassoRegion = f.showGizmo ? ScreenLasso.previewRegion() : null;
        if (lassoRegion != null) {
            dragShape = lassoRegion;
            dragKey = lassoRegion;
        } else if (f.showGizmo && f.boxDragging && "region_select".equals(f.activeTool) && f.selectionPos1 != null && f.selectionPos2 != null) {
            String op = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SelectionModeResolver.resolveForActiveStroke(f);
            dev.buildpali.api.region.Region made = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ShapedBoxSelect.region(
                f.selectionMode, f.selectionPos1, f.selectionPos2);
            if (made == null && !"new".equals(op)) {   // a box, combined: the result, not the box (a plain new box is drawn as a box)
                BlockPos[] bc = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ShapedBoxSelect.corners(f.selectionMode, f.selectionPos1, f.selectionPos2);
                made = new dev.buildpali.api.region.CuboidRegion(
                    dev.buildpali.api.world.BlockPos3i.of(bc[0].getX(), bc[0].getY(), bc[0].getZ()),
                    dev.buildpali.api.world.BlockPos3i.of(bc[1].getX(), bc[1].getY(), bc[1].getZ()));
            }
            if (made != null) {
                dragShape = SelectionShapeStore.combinedWithBase(made, op);
                dragKey = java.util.List.of(String.valueOf(f.selectionMode), op, f.selectionPos1, f.selectionPos2);
            }
        }
        // a box (no selection to combine with, or boxes intersected) is drawn as a box: the box lines below
        if (dragShape != null && SelectionSkin.isBox(dragShape)) { dragShape = null; dragKey = null; }
        boolean dragSkin = dragShape != null && SelectionSkin.PREVIEW.draw(matrices, camPos, dragShape, dragKey, skinArgb);
        if (dragShape == null) SelectionSkin.PREVIEW.clear();
        dev.buildpali.api.region.Region selShape = f.showGizmo && f.hasSelection && dragShape == null ? SelectionShapeStore.region() : null;
        if (selShape != null && SelectionSkin.isBox(selShape)) selShape = null;   // a box selection: its box lines
        if (selShape == null) SelectionSkin.SELECTION.clear();
        boolean selSkin = selShape != null && SelectionSkin.SELECTION.draw(matrices, camPos, selShape, SelectionShapeStore.regionKey(), skinArgb);

        // extra selections with a shape: drawn as the selection is, each in its colour (they were boxes only)
        java.util.Set<EditorState.SelectionRegion> drawnExtras = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        java.util.List<EditorState.SelectionRegion> extras = f.getExtraSelections();
        EXTRA_SKINS.keySet().removeIf(r -> { boolean gone = !extras.contains(r); if (gone) EXTRA_SKINS.get(r).clear(); return gone; });
        if (f.showGizmo) {
            for (EditorState.SelectionRegion r : extras) {
                if (r.shape() == null) continue;
                int argb = (0x55 << 24) | (r.colorArgb() & 0xFFFFFF);
                if (EXTRA_SKINS.computeIfAbsent(r, k -> SelectionSkin.create()).draw(matrices, camPos, r.shape(), r, argb)
                        || SelectionSkin.drawable(r.shape())) drawnExtras.add(r);
            }
        }
        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        try {
            // 1. Check for complex non-box selection shape faces (sphere, polygon, etc.; lasso drags use dragShape above)
            var shapeFaces = SelectionShapeStore.faces();
            boolean hasComplexShape = !selSkin && !shapeFaces.isEmpty();
            // a shape the skin can draw hides the box even while the skin is still being worked out (a moment, for a big
            // sphere: the box showed meanwhile)
            boolean shaped = hasComplexShape || selSkin || dragSkin
                || (selShape != null && SelectionSkin.drawable(selShape)) || (dragShape != null && SelectionSkin.drawable(dragShape));

            // 2. Selection box and grab face handles: for a box selection, or while a face or the box is dragged. A
            // shaped selection (sphere, cylinder, lasso...) shows its shape, not the box it fits in
            if (f.showGizmo && f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null
                    && (!shaped || SelectionGrabHandler.isGrabbing())
                    // a chunk-mode drag draws the chunk box it will take (16 below), not the raw corners too
                    && !(f.boxDragging && "region_select".equals(f.activeTool) && "chunk".equals(f.selectionMode))) {
                BlockPos renderPos1 = SelectionGrabHandler.getRenderPos1(f);
                BlockPos renderPos2 = SelectionGrabHandler.getRenderPos2(f);
                if (renderPos1 != null && renderPos2 != null) {
                    boolean grabbing = SelectionGrabHandler.isGrabbing();
                    if (!hasComplexShape) {
                        // the edges behind terrain, faint: the box stays readable when it goes into a hill or a wall
                        SelectionHandleRenderer.renderBox(matrices, consumers.getBuffer(SeeThroughLines.get()), renderPos1, renderPos2,
                                PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), OCCLUDED_A);
                    }
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    float boxA = hasComplexShape ? 0.12f : (grabbing ? 1.0f : SEL_A);
                    SelectionHandleRenderer.renderBox(matrices, lines, renderPos1, renderPos2,
                            PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), boxA);
                    if (!hasComplexShape && f.gizmoRenderStyle != EditorState.GizmoRenderStyle.ARROW) {   // the arrow style draws plates
                        SelectionHandleRenderer.renderFaceHandles(matrices, lines, renderPos1, renderPos2);
                    }
                }
            }

            // 3. Complex non-box selection shape faces (while a lasso loop is drawn: the selection it would make)
            if (f.showGizmo && f.hasSelection && hasComplexShape) {
                VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
                Matrix4f m = matrices.peek().getPositionMatrix();
                for (var face : shapeFaces) {
                    SelectionHandleRenderer.shapeFace(quads, m, face,
                            PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), 0.38f);
                }
            }

            // 3. Lasso selection corners
            if ("lasso_select".equals(f.activeTool) && !f.lassoPoints.isEmpty()) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                var pts = f.lassoPoints;
                for (int i = 0; i < pts.size(); i++) {
                    SelectionHandleRenderer.renderBox(matrices, lines, pts.get(i), pts.get(i), 1f, 0.85f, 0.2f, 0.9f);
                    boolean closing = i == pts.size() - 1;
                    if (closing && pts.size() < 3) break;
                    BlockPos a = pts.get(i), b = pts.get(closing ? 0 : i + 1);
                    SelectionHandleRenderer.segment(matrices, lines, a.getX() + 0.5, a.getY() + 1.02, a.getZ() + 0.5,
                        b.getX() + 0.5, b.getY() + 1.02, b.getZ() + 0.5, 1f, 0.85f, 0.2f, closing ? 0.5f : 1f);
                }
            }

            // 4. Path points joined in click order
            if ("path".equals(f.activeTool) && !f.pathPoints.isEmpty()) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                var pts = f.pathPoints;
                for (int i = 0; i < pts.size(); i++) {
                    SelectionHandleRenderer.renderBox(matrices, lines, pts.get(i), pts.get(i), 0.6f, 1f, 0.4f, 0.9f);
                    if (i + 1 < pts.size()) {
                        BlockPos a = pts.get(i), b = pts.get(i + 1);
                        SelectionHandleRenderer.segment(matrices, lines, a.getX() + 0.5, a.getY() + 0.5, a.getZ() + 0.5,
                            b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 0.6f, 1f, 0.4f, 1f);
                    }
                }
            }

            // 4b. Slope: its first point and the surface to the cursor
            SlopePreview.renderGuides(matrices, consumers.getBuffer(RenderLayer.LINES), f);

            // 5. Ruler
            if (f.rulerA != null && "ruler".equals(f.activeTool)) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                SelectionHandleRenderer.renderBox(matrices, lines, f.rulerA, f.rulerA, 0.3f, 1f, 1f, 1f);
                // to the second click, or until there is one, to the block under the cursor (its length on the label)
                BlockPos rb = RulerLabelRenderer.otherEnd(f);
                if (rb != null) {
                    float a = f.rulerB != null ? 1f : 0.6f;
                    SelectionHandleRenderer.renderBox(matrices, lines, rb, rb, 0.3f, 1f, 1f, a);
                    SelectionHandleRenderer.segment(matrices, lines, f.rulerA.getX() + 0.5, f.rulerA.getY() + 0.5, f.rulerA.getZ() + 0.5,
                        rb.getX() + 0.5, rb.getY() + 0.5, rb.getZ() + 0.5, 0.3f, 1f, 1f, a);
                }
            }

            // 6. 3D Line
            if ("line".equals(f.activeTool) && f.lineStart != null) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                SelectionHandleRenderer.renderBox(matrices, lines, f.lineStart, f.lineStart, 0.2f, 0.9f, 1f, 1f);
                BlockHitResult h = ViewportRaycastManager.getCurrentHit();
                if ((h == null || h.getType() == HitResult.Type.MISS)
                        && MinecraftClient.getInstance() != null
                        && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
                    h = cf;
                }
                if (h != null && h.getType() != HitResult.Type.MISS) {
                    BlockPos target = h.getBlockPos();
                    SelectionHandleRenderer.renderBox(matrices, lines, target, target, 0.2f, 0.9f, 1f, 0.6f);
                    SelectionHandleRenderer.segment(matrices, lines,
                            f.lineStart.getX() + 0.5, f.lineStart.getY() + 0.5, f.lineStart.getZ() + 0.5,
                            target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                            0.2f, 0.9f, 1f, 1f);
                }
            }

            // 6b. Gradient tool: the start, and to the block under the cursor a line in the bands' colours (a sphere: its rings)
            if ("gradient".equals(f.activeTool) && f.gradientA != null) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                SelectionHandleRenderer.renderBox(matrices, lines, f.gradientA, f.gradientA, 0.9f, 0.5f, 1f, 1f);
                BlockHitResult h = ViewportRaycastManager.getCurrentHit();
                if ((h == null || h.getType() == HitResult.Type.MISS)
                        && MinecraftClient.getInstance() != null
                        && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
                    h = cf;
                }
                if (h != null && h.getType() != HitResult.Type.MISS) {
                    BlockPos target = h.getBlockPos();
                    SelectionHandleRenderer.renderBox(matrices, lines, target, target, 0.9f, 0.5f, 1f, 0.6f);
                    GradientGhost.renderGuides(matrices, lines, f, target);
                }
            }

            // 7. 3D Catenary curve
            if ("catenary".equals(f.activeTool) && f.catenaryStart != null) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                SelectionHandleRenderer.renderBox(matrices, lines, f.catenaryStart, f.catenaryStart, 1f, 0.8f, 0.2f, 1f);
                BlockHitResult h = ViewportRaycastManager.getCurrentHit();
                if ((h == null || h.getType() == HitResult.Type.MISS)
                        && MinecraftClient.getInstance() != null
                        && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
                    h = cf;
                }
                if (h != null && h.getType() != HitResult.Type.MISS) {
                    BlockPos target = h.getBlockPos();
                    SelectionHandleRenderer.renderBox(matrices, lines, target, target, 1f, 0.8f, 0.2f, 0.6f);
                    CatenaryCurveRenderer.renderCatenaryCurve(matrices, lines, f.catenaryStart, target, f.catenarySlack, 1f, 0.8f, 0.2f, 1f);
                }
            }

            // 8. Angel Placement
            BlockPos angel = CapabilityState.angelTarget();
            if (angel != null) {
                SelectionHandleRenderer.renderBox(matrices, consumers.getBuffer(RenderLayer.LINES), angel, angel, 0.4f, 0.9f, 1f, 0.9f);
            }

            // 9. Symmetry Mirror
            BlockPos mo = MirrorModeManager.origin();
            if (mo != null && f.anyMirror() && f.showSymmetryPlanes) {
                SymmetryMirrorRenderer.renderMirrorPlanes(matrices, consumers, mo, f.mirrorX, f.mirrorY, f.mirrorZ, f.symmetryRotation);
            }

            // 10. Multi-Selection
            if (!f.getExtraSelections().isEmpty()) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                for (EditorState.SelectionRegion region : f.getExtraSelections()) {
                    if (region.pos1() == null || region.pos2() == null) continue;
                    if (drawnExtras.contains(region)) continue;   // its shape is drawn above
                    int c = region.colorArgb();
                    float er = ((c >> 16) & 0xFF) / 255f;
                    float eg = ((c >>  8) & 0xFF) / 255f;
                    float eb = (c         & 0xFF) / 255f;
                    SelectionHandleRenderer.renderBox(matrices, lines, region.pos1(), region.pos2(), er, eg, eb, 0.85f);
                }
            }

            // 11. Shape/Brush preview bbox and centre marker: only when the ghost has nothing to show (its blocks or skin
            //     are the shape; a box round it was one more thing to read)
            if (f.ghostPreview && GhostPreviewRenderer.active(f) && GhostPreviewRenderer.surface().length == 0) {
                BlockPos center = GhostPreviewRenderer.center();
                if (center != null) {
                    BlockPos[] b = GhostPreviewRenderer.bounds();
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    SelectionHandleRenderer.renderBox(matrices, lines, center.add(b[0]), center.add(b[1]),
                            PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_BBOX);
                    SelectionHandleRenderer.renderBox(matrices, lines, center.add(-1,-1,-1), center.add(1,1,1),
                            PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_CENTER);
                }
            }

            // 12. Builder stack preview
            // (12-15: the boxes only while the dragged blocks have not come or some are missing: else their ghost shows where)
            boolean dragGhost = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.isDragWhole();
            int stackN = SelectionGrabHandler.builderStackCount();
            if (f.ghostPreview && !dragGhost && stackN > 0 && f.selectionPos1 != null && f.selectionPos2 != null) {
                int[] step = SelectionGrabHandler.builderStackStep();
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                for (int i = 1; i <= stackN; i++) {
                    BlockPos p1 = f.selectionPos1.add(step[0] * i, step[1] * i, step[2] * i);
                    BlockPos p2 = f.selectionPos2.add(step[0] * i, step[1] * i, step[2] * i);
                    SelectionHandleRenderer.renderBox(matrices, lines, p1, p2,
                            PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_BBOX);
                }
            }

            // 13. Builder move and clone preview
            int[] cloneOffset = SelectionGrabHandler.builderGhostOffset();
            if (f.ghostPreview && !dragGhost && cloneOffset != null && f.selectionPos1 != null && f.selectionPos2 != null) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                BlockPos p1 = f.selectionPos1.add(cloneOffset[0], cloneOffset[1], cloneOffset[2]);
                BlockPos p2 = f.selectionPos2.add(cloneOffset[0], cloneOffset[1], cloneOffset[2]);
                SelectionHandleRenderer.renderBox(matrices, lines, p1, p2,
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_BBOX);
            }

            // 14. Builder extrude preview
            BlockPos[] ext = SelectionGrabHandler.builderExtrudePreview();
            if (f.ghostPreview && ext != null) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                SelectionHandleRenderer.renderBox(matrices, lines, ext[0], ext[1],
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_BBOX);
            }

            // 15. Builder rotate preview
            BlockPos[] rot = SelectionGrabHandler.builderRotatePreview();
            if (f.ghostPreview && rot != null) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                SelectionHandleRenderer.renderBox(matrices, lines, rot[0], rot[1],
                        PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_BBOX);
            }

            // 16. Box select drag preview: while the corner is held (it went on following the cursor after the drag, a
            //     second box beside the one selected)
            //     A shape mode draws the shape it makes instead (the skin above), not a box
            if ("region_select".equals(f.activeTool) && f.boxDragging && f.selectionPos1 != null && dragShape == null) {
                BlockHitResult h = ViewportRaycastManager.getCurrentHit();
                if (h != null && h.getType() != HitResult.Type.MISS) {
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    // chunk mode: the whole chunk columns it will take
                    BlockPos[] bc = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ShapedBoxSelect.corners(f.selectionMode, f.selectionPos1, h.getBlockPos());
                    SelectionHandleRenderer.renderBox(matrices, lines, bc[0], bc[1],
                            PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), 1.0f);
                }
            }

            // 17. Clipboard paste preview & 3D Gizmo arrows
            if (GhostBlockRenderer.shouldRenderPastePreview(f)) {
                BlockPos base = GhostBlockRenderer.pasteAnchor();
                if (base != null) {
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    // the box only until the clipboard's blocks are here (then their ghost is the paste)
                    if (dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore.getBlocks().isEmpty()) {
                        SelectionHandleRenderer.renderBox(matrices, lines,
                                base, base.add(f.clipboardW-1, f.clipboardH-1, f.clipboardD-1),
                                PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), CLB_A);
                    }

                    SelectionHandleRenderer.drawAxisArrow(matrices, lines, base,
                            f.clipboardW + 2, 0, 0, 1f, 0.2f, 0.2f, 0.9f);
                    SelectionHandleRenderer.drawAxisArrow(matrices, lines, base,
                            0, f.clipboardH + 2, 0, 0.2f, 1f, 0.2f, 0.9f);
                    SelectionHandleRenderer.drawAxisArrow(matrices, lines, base,
                            0, 0, f.clipboardD + 2, 0.2f, 0.4f, 1f, 0.9f);
                }
            }
        } finally {
            matrices.pop();
        }
    }

}
