package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;

/**
 * 3D 오버레이 렌더러.
 *
 * <ul>
 *   <li>선택 박스 (파란 와이어프레임)</li>
 *   <li>도형 프리뷰 (주황 바운딩 박스)</li>
 *   <li>클립보드 붙여넣기 위치 (초록 바운딩 박스)</li>
 * </ul>
 */
public final class SelectionBoxRenderer {

    // 통일 액센트 — 색은 하나, 알파만 다름
    private static final float SEL_R = PreviewPalette.R, SEL_G = PreviewPalette.G, SEL_B = PreviewPalette.B, SEL_A = PreviewPalette.A_OUTLINE;
    private static final float PRV_R = PreviewPalette.R, PRV_G = PreviewPalette.G, PRV_B = PreviewPalette.B, PRV_A = PreviewPalette.A_BBOX;
    private static final float CLB_R = PreviewPalette.R, CLB_G = PreviewPalette.G, CLB_B = PreviewPalette.B, CLB_A = PreviewPalette.A_OUTLINE;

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

        // 선택 박스
        if (f.showGizmo && f.hasSelection && f.selectionPos1 != null && f.selectionPos2 != null) {
            BlockPos renderPos1 = SelectionGrabHandler.getRenderPos1(f);
            BlockPos renderPos2 = SelectionGrabHandler.getRenderPos2(f);
            if (renderPos1 == null || renderPos2 == null) {
                // skip selection box only
            } else {

                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

                // Grab 모드 시 메인 박스 강조 (더 밝고 두껍게)
                boolean grabbing = SelectionGrabHandler.isGrabbing();
                float boxA = grabbing ? 1.0f : SEL_A;
                renderBox(matrices, lines, renderPos1, renderPos2, SEL_R, SEL_G, SEL_B, boxA);

                // Face 핸들 (호버/그랩 상태 반영)
                renderFaceHandles(matrices, lines, renderPos1, renderPos2);

                matrices.pop();
            }
        }

        // A selection that is not a plain box (magic select, union, sphere): tint the faces of
        // exactly the selected blocks, as the box alone would show cells that aren't selected
        var shapeFaces = SelectionShapeStore.faces();
        if (f.showGizmo && f.hasSelection && !shapeFaces.isEmpty()) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
            org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
            for (var face : shapeFaces) shapeFace(quads, m, face, SEL_R, SEL_G, SEL_B, 0.28f);
            matrices.pop();
        }

        // Lasso corners joined in click order (closed once there are three), and the ruler
        if ("lasso_select".equals(f.activeTool) && !f.lassoPoints.isEmpty()) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            var pts = f.lassoPoints;
            for (int i = 0; i < pts.size(); i++) {
                renderBox(matrices, lines, pts.get(i), pts.get(i), 1f, 0.85f, 0.2f, 0.9f);
                boolean closing = i == pts.size() - 1;
                if (closing && pts.size() < 3) break;
                BlockPos a = pts.get(i), b = pts.get(closing ? 0 : i + 1);
                segment(matrices, lines, a.getX() + 0.5, a.getY() + 1.02, a.getZ() + 0.5,
                    b.getX() + 0.5, b.getY() + 1.02, b.getZ() + 0.5, 1f, 0.85f, 0.2f, closing ? 0.5f : 1f);
            }
            matrices.pop();
        }
        // Path points joined in click order (the path itself will curve smoothly through them)
        if ("path".equals(f.activeTool) && !f.pathPoints.isEmpty()) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            var pts = f.pathPoints;
            for (int i = 0; i < pts.size(); i++) {
                renderBox(matrices, lines, pts.get(i), pts.get(i), 0.6f, 1f, 0.4f, 0.9f);
                if (i + 1 < pts.size()) {
                    BlockPos a = pts.get(i), b = pts.get(i + 1);
                    segment(matrices, lines, a.getX() + 0.5, a.getY() + 0.5, a.getZ() + 0.5,
                        b.getX() + 0.5, b.getY() + 0.5, b.getZ() + 0.5, 0.6f, 1f, 0.4f, 1f);
                }
            }
            matrices.pop();
        }
        if (f.rulerA != null && "ruler".equals(f.activeTool)) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            renderBox(matrices, lines, f.rulerA, f.rulerA, 0.3f, 1f, 1f, 1f);
            if (f.rulerB != null) {
                renderBox(matrices, lines, f.rulerB, f.rulerB, 0.3f, 1f, 1f, 1f);
                segment(matrices, lines, f.rulerA.getX() + 0.5, f.rulerA.getY() + 0.5, f.rulerA.getZ() + 0.5,
                    f.rulerB.getX() + 0.5, f.rulerB.getY() + 0.5, f.rulerB.getZ() + 0.5, 0.3f, 1f, 1f, 1f);
            }
            matrices.pop();
        }

        // 3D 직선 (Line): 시작점 박스 + 마우스 호버 지점까지 실시간 직선 연결
        if ("line".equals(f.activeTool) && f.lineStart != null) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            renderBox(matrices, lines, f.lineStart, f.lineStart, 0.2f, 0.9f, 1f, 1f);
            BlockHitResult h = ViewportRaycastManager.getCurrentHit();
            if ((h == null || h.getType() == HitResult.Type.MISS)
                    && MinecraftClient.getInstance() != null
                    && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
                h = cf;
            }
            if (h != null && h.getType() != HitResult.Type.MISS) {
                BlockPos target = h.getBlockPos();
                renderBox(matrices, lines, target, target, 0.2f, 0.9f, 1f, 0.6f);
                segment(matrices, lines,
                        f.lineStart.getX() + 0.5, f.lineStart.getY() + 0.5, f.lineStart.getZ() + 0.5,
                        target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                        0.2f, 0.9f, 1f, 1f);
            }
            matrices.pop();
        }

        // 3D 현수선 (Catenary): 시작점 박스 + 마우스 호버 지점까지 실시간 늘어진 곡선 연결
        if ("catenary".equals(f.activeTool) && f.catenaryStart != null) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            renderBox(matrices, lines, f.catenaryStart, f.catenaryStart, 1f, 0.8f, 0.2f, 1f);
            BlockHitResult h = ViewportRaycastManager.getCurrentHit();
            if ((h == null || h.getType() == HitResult.Type.MISS)
                    && MinecraftClient.getInstance() != null
                    && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
                h = cf;
            }
            if (h != null && h.getType() != HitResult.Type.MISS) {
                BlockPos target = h.getBlockPos();
                renderBox(matrices, lines, target, target, 1f, 0.8f, 0.2f, 0.6f);
                renderCatenaryCurve(matrices, lines, f.catenaryStart, target, f.catenarySlack, 1f, 0.8f, 0.2f, 1f);
            }
            matrices.pop();
        }

        // Angel Placement: where a right-click in the air would put the held block
        BlockPos angel = CapabilityState.angelTarget();
        if (angel != null) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            renderBox(matrices, consumers.getBuffer(RenderLayer.LINES), angel, angel, 0.4f, 0.9f, 1f, 0.9f);
            matrices.pop();
        }

        // Symmetry: the mirror planes through the origin block's centre (x red, y green, z blue),
        // so it's clear where brush and shape strokes will be repeated
        BlockPos mo = MirrorModeManager.origin();
        if (mo != null && f.anyMirror()) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            renderMirrorPlanes(matrices, consumers, mo, f.mirrorX, f.mirrorY, f.mirrorZ, f.symmetryRotation);
            matrices.pop();
        }

        // Multi-Selection — 추가 선택 영역들 (보라/주황/청록 등)
        if (!f.getExtraSelections().isEmpty()) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            for (EditorState.SelectionRegion region : f.getExtraSelections()) {
                if (region.pos1() == null || region.pos2() == null) continue;
                int c = region.colorArgb();
                float er = ((c >> 16) & 0xFF) / 255f;
                float eg = ((c >>  8) & 0xFF) / 255f;
                float eb = (c         & 0xFF) / 255f;
                renderBox(matrices, lines, region.pos1(), region.pos2(), er, eg, eb, 0.85f);
            }
            matrices.pop();
        }


        // 도형 프리뷰
        boolean brushSphere = "left_brush".equals(f.activeTool)
                && ("sphere".equals(f.brushType) || "replace".equals(f.brushType) || "pattern".equals(f.brushType));

        if (f.shapePreviewActive || brushSphere) {
            // (A) 고스트: 표면 블록 와이어프레임 (반지름 ≤ 16) — 도형/브러시 공용
            GhostPreviewRenderer.render(matrices, consumers, camPos);

            // (B) 바운딩 박스 + 중심 마커
            BlockHitResult h = ViewportRaycastManager.getCurrentHit();
            if ((h == null || h.getType() == HitResult.Type.MISS)
                    && MinecraftClient.getInstance() != null
                    && MinecraftClient.getInstance().crosshairTarget instanceof BlockHitResult cf) {
                h = cf;
            }
            if (h != null && h.getType() != HitResult.Type.MISS) {
                BlockPos center = brushSphere ? h.getBlockPos() : h.getBlockPos().offset(h.getSide());
                int r = brushSphere ? f.brushRadius : f.shapePreviewRadius;
                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                renderBox(matrices, lines, center.add(-r,-r,-r), center.add(r,r,r),
                        PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_BBOX);
                renderBox(matrices, lines, center.add(-1,-1,-1), center.add(1,1,1),
                        PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_CENTER);
                matrices.pop();
            }
        }

        // 빌더 stack 프리뷰: 원본 선택 영역을 방향으로 N번 복제한 고스트 박스
        int stackN = SelectionGrabHandler.builderStackCount();
        if (stackN > 0 && f.selectionPos1 != null && f.selectionPos2 != null) {
            int[] step = SelectionGrabHandler.builderStackStep();
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            for (int i = 1; i <= stackN; i++) {
                BlockPos p1 = f.selectionPos1.add(step[0] * i, step[1] * i, step[2] * i);
                BlockPos p2 = f.selectionPos2.add(step[0] * i, step[1] * i, step[2] * i);
                renderBox(matrices, lines, p1, p2,
                        PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_BBOX);
            }
            matrices.pop();
        }

        // 빌더 clone 프리뷰: 원본은 그 자리에 두고, 드래그한 만큼 떨어진 곳에 사본 고스트 1개
        int[] cloneOffset = SelectionGrabHandler.builderCloneOffset();
        if (cloneOffset != null && f.selectionPos1 != null && f.selectionPos2 != null) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            BlockPos p1 = f.selectionPos1.add(cloneOffset[0], cloneOffset[1], cloneOffset[2]);
            BlockPos p2 = f.selectionPos2.add(cloneOffset[0], cloneOffset[1], cloneOffset[2]);
            renderBox(matrices, lines, p1, p2,
                    PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_BBOX);
            matrices.pop();
        }

        // 빌더 extrude 프리뷰: 밀어낼/깎아낼 층
        BlockPos[] ext = SelectionGrabHandler.builderExtrudePreview();
        if (ext != null) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            renderBox(matrices, lines, ext[0], ext[1],
                    PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_BBOX);
            matrices.pop();
        }

        // 빌더 rotate 프리뷰: 회전 결과가 들어설 박스 (중심 고정, 90/270 이면 X·Z 교환)
        BlockPos[] rot = SelectionGrabHandler.builderRotatePreview();
        if (rot != null) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
            renderBox(matrices, lines, rot[0], rot[1],
                    PreviewPalette.R, PreviewPalette.G, PreviewPalette.B, PreviewPalette.A_BBOX);
            matrices.pop();
        }

        // 박스 선택 드래그 프리뷰: pos1 → 현재 커서 히트 (라이브)
        if ("box_select".equals(f.activeTool) && f.selectionPos1 != null) {
            BlockHitResult h = ViewportRaycastManager.getCurrentHit();
            if (h != null && h.getType() != HitResult.Type.MISS) {
                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
                renderBox(matrices, lines, f.selectionPos1, h.getBlockPos(), SEL_R, SEL_G, SEL_B, 1.0f);
                matrices.pop();
            }
        }

        // 클립보드 붙여넣기 프리뷰
        if (f.clipboardPreviewActive && f.clipboardW > 0) {
            BlockPos base = GhostBlockRenderer.pasteAnchor();   // same anchor as the ghost and the paste
            if (base != null) {
                matrices.push();
                matrices.translate(-camPos.x, -camPos.y, -camPos.z);
                VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

                // 바운딩 박스
                renderBox(matrices, lines,
                        base, base.add(f.clipboardW-1, f.clipboardH-1, f.clipboardD-1),
                        CLB_R, CLB_G, CLB_B, CLB_A);

                // ── 3D 축 화살표 (Gizmo 핸들) ──
                // X축 (빨간)
                drawAxisArrow(matrices, lines, base,
                        f.clipboardW + 2, 0, 0, 1f, 0.2f, 0.2f, 0.9f);
                // Y축 (초록)
                drawAxisArrow(matrices, lines, base,
                        0, f.clipboardH + 2, 0, 0.2f, 1f, 0.2f, 0.9f);
                // Z축 (파랑)
                drawAxisArrow(matrices, lines, base,
                        0, 0, f.clipboardD + 2, 0.2f, 0.4f, 1f, 0.9f);

                matrices.pop();
            }
        }
    }

    /** 3D 축 화살표 — 시작 블록에서 방향으로 선 + 화살촉 */
    private static void drawAxisArrow(MatrixStack m, VertexConsumer lines,
                                       BlockPos origin, int dx, int dy, int dz,
                                       float r, float g, float b, float a) {
        double ox = origin.getX() + 0.5, oy = origin.getY() + 0.5, oz = origin.getZ() + 0.5;
        double tx = ox + dx, ty = oy + dy, tz = oz + dz;

        // 기본 축 선
        var pos = m.peek().getPositionMatrix();

        // 화살촉 (끝에서 약간 뒤로 분기)
        double ax = dx != 0 ? Math.signum(dx) : 0;
        double ay = dy != 0 ? Math.signum(dy) : 0;
        double az = dz != 0 ? Math.signum(dz) : 0;

        // 시작 ~ 끝
        lines.vertex(pos, (float)ox, (float)oy, (float)oz)
             .color(r, g, b, a)
             .normal(m.peek(), (float)ax, (float)ay, (float)az);
        lines.vertex(pos, (float)tx, (float)ty, (float)tz)
             .color(r, g, b, a)
             .normal(m.peek(), (float)ax, (float)ay, (float)az);

        // 화살촉 분기 (짧게)
        double hw = 0.4;
        double p1x = tx + (dz != 0 ? hw : 0) + (dy != 0 ? hw : 0);
        double p1y = ty + (dx != 0 ? hw : 0) + (dz != 0 ? 0 : (dy != 0 ? 0 : hw));
        double p1z = tz + (dx != 0 ? 0 : (dy != 0 ? hw : 0));

        lines.vertex(pos, (float)tx, (float)ty, (float)tz)
             .color(r, g, b, a)
             .normal(m.peek(), (float)ax, (float)ay, (float)az);
        lines.vertex(pos, (float)(tx - ax * 0.8 + (1-Math.abs(ax)) * hw),
                         (float)(ty - ay * 0.8 + (1-Math.abs(ay)) * hw),
                         (float)(tz - az * 0.8 + (1-Math.abs(az)) * hw))
             .color(r, g, b, a * 0.7f)
             .normal(m.peek(), (float)ax, (float)ay, (float)az);
    }

    /** One face of a selected block, pushed out a hair so it doesn't fight the block's own face. */
    private static void shapeFace(VertexConsumer q, org.joml.Matrix4f m,
                                  SelectionShapeStore.Face face,
                                  float r, float g, float b, float a) {
        final float e = 0.003f;
        float x0 = face.x() - e, y0 = face.y() - e, z0 = face.z() - e;
        float x1 = face.x() + 1 + e, y1 = face.y() + 1 + e, z1 = face.z() + 1 + e;
        switch (face.dir()) {
            case UP -> quad(q, m, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, r, g, b, a);
            case DOWN -> quad(q, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a);
            case NORTH -> quad(q, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a);
            case SOUTH -> quad(q, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
            case WEST -> quad(q, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);
            case EAST -> quad(q, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, a);
        }
    }

    private static void quad(VertexConsumer q, org.joml.Matrix4f m,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             float r, float g, float b, float a) {
        q.vertex(m, ax, ay, az).color(r, g, b, a);
        q.vertex(m, bx, by, bz).color(r, g, b, a);
        q.vertex(m, cx, cy, cz).color(r, g, b, a);
        q.vertex(m, dx, dy, dz).color(r, g, b, a);
    }

    /** A straight line from (ax,ay,az) to (bx,by,bz). */
    private static void segment(MatrixStack m, VertexConsumer lines, double ax, double ay, double az,
                                double bx, double by, double bz, float r, float g, float b, float a) {
        float nx = (float) (bx - ax), ny = (float) (by - ay), nz = (float) (bz - az);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1e-4f) return;
        nx /= len; ny /= len; nz /= len;
        var pos = m.peek().getPositionMatrix();
        lines.vertex(pos, (float) ax, (float) ay, (float) az).color(r, g, b, a).normal(m.peek(), nx, ny, nz);
        lines.vertex(pos, (float) bx, (float) by, (float) bz).color(r, g, b, a).normal(m.peek(), nx, ny, nz);
    }

    /** 3D 현수선 곡선 실시간 렌더링 (Catenary Brush 수학 기반) */
    private static void renderCatenaryCurve(MatrixStack matrices, VertexConsumer lines,
                                            BlockPos a, BlockPos b, double slack,
                                            float r, float g, float bl, float al) {
        double ax = a.getX() + 0.5, ay = a.getY() + 0.5, az = a.getZ() + 0.5;
        double bx = b.getX() + 0.5, by = b.getY() + 0.5, bz = b.getZ() + 0.5;
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double dh = Math.sqrt(dx * dx + dz * dz);
        double chord = Math.sqrt(dh * dh + dy * dy);
        double length = chord * slack;

        if (slack <= 1.001 || dh < 1e-4 || length - chord < 1e-4) {
            segment(matrices, lines, ax, ay, az, bx, by, bz, r, g, bl, al);
            return;
        }

        double want = Math.sqrt(Math.max(0.001, length * length - dy * dy));
        double lo = dh, hi = dh;
        while (catenarySpan(lo, dh) <= want && lo > 1e-6) lo /= 2;
        while (catenarySpan(hi, dh) > want && hi < 1e6) hi *= 2;
        for (int i = 0; i < 40; i++) {
            double mid = (lo + hi) / 2;
            if (catenarySpan(mid, dh) > want) lo = mid; else hi = mid;
        }
        double c = (lo + hi) / 2;
        double dyLen = Math.clamp(dy / length, -0.999, 0.999);
        double t0 = dh / 2 - c * 0.5 * Math.log((1 + dyLen) / (1 - dyLen));
        double s0 = c * Math.sinh(Math.clamp(-t0 / c, -50.0, 50.0));
        double k = -c * Math.cosh(Math.clamp(-t0 / c, -50.0, 50.0));

        int n = Math.max(12, Math.min(64, (int) Math.ceil(length * 2)));
        double prevX = ax, prevY = ay, prevZ = az;
        for (int i = 1; i <= n; i++) {
            double s = length * i / n;
            double asinhArg = (s + s0) / c;
            double asinhVal = Math.log(asinhArg + Math.sqrt(asinhArg * asinhArg + 1.0));
            double t = (i == n) ? dh : t0 + c * asinhVal;
            double coshArg = Math.clamp((t - t0) / c, -50.0, 50.0);
            double yVal = (i == n) ? dy : c * Math.cosh(coshArg) + k;
            double curX = ax + dx * t / dh;
            double curY = ay + yVal;
            double curZ = az + dz * t / dh;
            segment(matrices, lines, prevX, prevY, prevZ, curX, curY, curZ, r, g, bl, al);
            prevX = curX;
            prevY = curY;
            prevZ = curZ;
        }
    }

    private static double catenarySpan(double c, double dh) {
        if (c <= 1e-9) return 0;
        double arg = Math.min(50.0, dh / (2 * c));
        return 2 * c * Math.sinh(arg);
    }

    /** Half the side of a drawn mirror plane, in blocks. */
    private static final float MIRROR_EXTENT = 16f;

    private static void renderMirrorPlanes(MatrixStack matrices, VertexConsumerProvider consumers,
                                           BlockPos o, boolean x, boolean y, boolean z, int rotation) {
        float cx = o.getX() + 0.5f, cy = o.getY() + 0.5f, cz = o.getZ() + 0.5f, e = MIRROR_EXTENT;
        org.joml.Matrix4f m = matrices.peek().getPositionMatrix();
        VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
        // both windings: seen from either side
        if (x) {
            quad(quads, m, cx, cy - e, cz - e, cx, cy + e, cz - e, cx, cy + e, cz + e, cx, cy - e, cz + e, 1f, 0.3f, 0.3f, 0.12f);
            quad(quads, m, cx, cy - e, cz + e, cx, cy + e, cz + e, cx, cy + e, cz - e, cx, cy - e, cz - e, 1f, 0.3f, 0.3f, 0.12f);
        }
        if (y) {
            quad(quads, m, cx - e, cy, cz - e, cx + e, cy, cz - e, cx + e, cy, cz + e, cx - e, cy, cz + e, 0.3f, 1f, 0.3f, 0.12f);
            quad(quads, m, cx - e, cy, cz + e, cx + e, cy, cz + e, cx + e, cy, cz - e, cx - e, cy, cz - e, 0.3f, 1f, 0.3f, 0.12f);
        }
        if (z) {
            quad(quads, m, cx - e, cy - e, cz, cx + e, cy - e, cz, cx + e, cy + e, cz, cx - e, cy + e, cz, 0.3f, 0.5f, 1f, 0.12f);
            quad(quads, m, cx - e, cy + e, cz, cx + e, cy + e, cz, cx + e, cy - e, cz, cx - e, cy - e, cz, 0.3f, 0.5f, 1f, 0.12f);
        }
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);
        if (x) WorldRenderer.drawBox(matrices, lines, new Box(cx, cy - e, cz - e, cx, cy + e, cz + e), 1f, 0.3f, 0.3f, 0.8f);
        if (y) WorldRenderer.drawBox(matrices, lines, new Box(cx - e, cy, cz - e, cx + e, cy, cz + e), 0.3f, 1f, 0.3f, 0.8f);
        if (z) WorldRenderer.drawBox(matrices, lines, new Box(cx - e, cy - e, cz, cx + e, cy + e, cz), 0.3f, 0.5f, 1f, 0.8f);
        if (rotation > 1) {   // the axis the copies turn about
            segment(matrices, lines, cx, cy - e, cz, cx, cy + e, cz, 1f, 0.85f, 0.2f, 1f);
        }
        renderBox(matrices, lines, o, o, 1f, 1f, 1f, 0.9f);   // the origin block
    }

    private static void renderBox(MatrixStack m, VertexConsumer lines,
                                   BlockPos a, BlockPos b,
                                   float r, float g, float bl, float al) {
        double x1 = Math.min(a.getX(), b.getX()), y1 = Math.min(a.getY(), b.getY()), z1 = Math.min(a.getZ(), b.getZ());
        double x2 = Math.max(a.getX(), b.getX()) + 1.0, y2 = Math.max(a.getY(), b.getY()) + 1.0, z2 = Math.max(a.getZ(), b.getZ()) + 1.0;
        WorldRenderer.drawBox(m, lines, new Box(x1, y1, z1, x2, y2, z2), r, g, bl, al);
    }

    /**
     * 선택 박스 6면 중심에 작은 Face 핸들 박스를 그린다.
     * Axiom의 Face Drag Handle과 동일한 시각적 힌트.
     */
    private static void renderFaceHandles(MatrixStack m, VertexConsumer lines,
                                           BlockPos p1, BlockPos p2) {
        double x1 = Math.min(p1.getX(), p2.getX()), y1 = Math.min(p1.getY(), p2.getY()), z1 = Math.min(p1.getZ(), p2.getZ());
        double x2 = Math.max(p1.getX(), p2.getX()) + 1.0, y2 = Math.max(p1.getY(), p2.getY()) + 1.0, z2 = Math.max(p1.getZ(), p2.getZ()) + 1.0;
        double mx = (x1 + x2) / 2, my = (y1 + y2) / 2, mz = (z1 + z2) / 2;
        double hs = 0.28;

        SelectionGrabHandler.Face hovered = SelectionGrabHandler.getHoveredFace();
        SelectionGrabHandler.Face grabbed = SelectionGrabHandler.getGrabbedFace();

        // 각 면을 렌더링 — 호버/그랩 시 밝게
        renderHandle(m, lines, SelectionGrabHandler.Face.X_MIN, hovered, grabbed, x1, my-hs, mz-hs, x1+hs*2, my+hs, mz+hs, 1f, 0.3f, 0.3f);
        renderHandle(m, lines, SelectionGrabHandler.Face.X_MAX, hovered, grabbed, x2-hs*2, my-hs, mz-hs, x2, my+hs, mz+hs, 0.8f, 0.2f, 0.2f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Y_MIN, hovered, grabbed, mx-hs, y1, mz-hs, mx+hs, y1+hs*2, mz+hs, 0.3f, 1f, 0.3f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Y_MAX, hovered, grabbed, mx-hs, y2-hs*2, mz-hs, mx+hs, y2, mz+hs, 0.2f, 0.8f, 0.2f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Z_MIN, hovered, grabbed, mx-hs, my-hs, z1, mx+hs, my+hs, z1+hs*2, 0.3f, 0.3f, 1f);
        renderHandle(m, lines, SelectionGrabHandler.Face.Z_MAX, hovered, grabbed, mx-hs, my-hs, z2-hs*2, mx+hs, my+hs, z2, 0.2f, 0.2f, 0.8f);
    }

    private static void renderHandle(MatrixStack m, VertexConsumer lines,
                                      SelectionGrabHandler.Face face,
                                      SelectionGrabHandler.Face hovered,
                                      SelectionGrabHandler.Face grabbed,
                                      double x1, double y1, double z1,
                                      double x2, double y2, double z2,
                                      float r, float g, float b) {
        float alpha;
        if (face == grabbed) {
            // 그랩 중 — 흰 테두리로 강조
            alpha = 1.0f;
            WorldRenderer.drawBox(m, lines, new Box(x1-0.05, y1-0.05, z1-0.05, x2+0.05, y2+0.05, z2+0.05), 1f, 1f, 1f, 1f);
        } else if (face == hovered) {
            alpha = 1.0f; // 호버 — 밝게
        } else {
            alpha = 0.75f;
        }
        WorldRenderer.drawBox(m, lines, new Box(x1, y1, z1, x2, y2, z2), r, g, b, alpha);
    }

}

