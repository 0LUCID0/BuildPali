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


        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);
        try {
            // 1. Selection box and grab face handles
            if (f.showGizmo && f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null) {
                BlockPos renderPos1 = SelectionGrabHandler.getRenderPos1(f);
                BlockPos renderPos2 = SelectionGrabHandler.getRenderPos2(f);
                if (renderPos1 != null && renderPos2 != null) {
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    boolean grabbing = SelectionGrabHandler.isGrabbing();
                    float boxA = grabbing ? 1.0f : SEL_A;
                    SelectionHandleRenderer.renderBox(matrices, lines, renderPos1, renderPos2,
                            PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), boxA);
                    if (f.gizmoRenderStyle != EditorState.GizmoRenderStyle.ARROW) {   // the arrow style draws plates
                        SelectionHandleRenderer.renderFaceHandles(matrices, lines, renderPos1, renderPos2);
                    }
                }
            }

            // 2. Complex non-box selection shape faces (while a lasso loop is drawn: the selection it would make)
            var lassoPreview = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ScreenLasso.preview();
            var shapeFaces = lassoPreview != null ? lassoPreview : SelectionShapeStore.faces();
            if (f.showGizmo && (f.hasSelection || lassoPreview != null) && !shapeFaces.isEmpty()) {
                VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
                org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
                for (var face : shapeFaces) {
                    SelectionHandleRenderer.shapeFace(quads, m, face,
                            PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), 0.28f);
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

            // 6b. Gradient tool: the start, and a line to the block under the cursor in the gradient's blocks' colours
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
                    java.util.List<String> stops = f.gradientStops;
                    if (stops == null || stops.size() < 2) stops = java.util.List.of(f.gradientFrom, f.gradientTo);
                    double ax = f.gradientA.getX() + 0.5, ay = f.gradientA.getY() + 0.5, az = f.gradientA.getZ() + 0.5;
                    double bx = target.getX() + 0.5, by = target.getY() + 0.5, bz = target.getZ() + 0.5;
                    for (int i = 0; i < stops.size(); i++) {
                        double t0 = i / (double) stops.size(), t1 = (i + 1) / (double) stops.size();
                        int c = BlockColorHelper.getColor(stops.get(i));
                        SelectionHandleRenderer.segment(matrices, lines,
                            ax + (bx - ax) * t0, ay + (by - ay) * t0, az + (bz - az) * t0,
                            ax + (bx - ax) * t1, ay + (by - ay) * t1, az + (bz - az) * t1,
                            ((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f, 1f);
                    }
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
            if (mo != null && f.anyMirror()) {
                SymmetryMirrorRenderer.renderMirrorPlanes(matrices, consumers, mo, f.mirrorX, f.mirrorY, f.mirrorZ, f.symmetryRotation);
            }

            // 10. Multi-Selection
            if (!f.getExtraSelections().isEmpty()) {
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                for (EditorState.SelectionRegion region : f.getExtraSelections()) {
                    if (region.pos1() == null || region.pos2() == null) continue;
                    int c = region.colorArgb();
                    float er = ((c >> 16) & 0xFF) / 255f;
                    float eg = ((c >>  8) & 0xFF) / 255f;
                    float eb = (c         & 0xFF) / 255f;
                    SelectionHandleRenderer.renderBox(matrices, lines, region.pos1(), region.pos2(), er, eg, eb, 0.85f);
                }
            }

            // 11. Shape/Brush preview bbox (the cells' own bounds: a cylinder its height) and center marker
            if (f.ghostPreview && GhostPreviewRenderer.active(f)) {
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
            int stackN = SelectionGrabHandler.builderStackCount();
            if (f.ghostPreview && stackN > 0 && f.selectionPos1 != null && f.selectionPos2 != null) {
                int[] step = SelectionGrabHandler.builderStackStep();
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                for (int i = 1; i <= stackN; i++) {
                    BlockPos p1 = f.selectionPos1.add(step[0] * i, step[1] * i, step[2] * i);
                    BlockPos p2 = f.selectionPos2.add(step[0] * i, step[1] * i, step[2] * i);
                    SelectionHandleRenderer.renderBox(matrices, lines, p1, p2,
                            PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), PreviewPalette.A_BBOX);
                }
            }

            // 13. Builder clone preview
            int[] cloneOffset = SelectionGrabHandler.builderCloneOffset();
            if (f.ghostPreview && cloneOffset != null && f.selectionPos1 != null && f.selectionPos2 != null) {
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
            if ("box_select".equals(f.activeTool) && f.boxDragging && f.selectionPos1 != null) {
                BlockHitResult h = ViewportRaycastManager.getCurrentHit();
                if (h != null && h.getType() != HitResult.Type.MISS) {
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    SelectionHandleRenderer.renderBox(matrices, lines, f.selectionPos1, h.getBlockPos(),
                            PreviewPalette.selectionR(), PreviewPalette.selectionG(), PreviewPalette.selectionB(), 1.0f);
                }
            }

            // 17. Clipboard paste preview & 3D Gizmo arrows
            if (f.clipboardPreviewActive && f.clipboardW > 0) {
                BlockPos base = GhostBlockRenderer.pasteAnchor();
                if (base != null) {
                    VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                    SelectionHandleRenderer.renderBox(matrices, lines,
                            base, base.add(f.clipboardW-1, f.clipboardH-1, f.clipboardD-1),
                            PreviewPalette.ghostR(), PreviewPalette.ghostG(), PreviewPalette.ghostB(), CLB_A);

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
