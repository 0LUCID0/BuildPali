package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.SculptModeHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors.Ghost;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.shape.MeshDeformEngine;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.registry.Registries;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import net.minecraft.world.Heightmap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Real-time sculpt/mesh-deform preview renderer.
 * Green = block added, Red = block removed.
 *
 * @author BuildPali
 * @since 0.9.0
 */
public final class SculptPreviewRenderer {

    private SculptPreviewRenderer() {}

    private static final int PREVIEW_TICKS       = 4;
    private static final int MAX_PREVIEW_BLOCKS  = 500;

    private static final int RING_SEGMENTS = 32;
    private static final double[] RING_COS = new double[RING_SEGMENTS];
    private static final double[] RING_SIN = new double[RING_SEGMENTS];

    static {
        for (int i = 0; i < RING_SEGMENTS; i++) {
            double a = 2.0 * Math.PI * i / RING_SEGMENTS;
            RING_COS[i] = Math.cos(a);
            RING_SIN[i] = Math.sin(a);
        }
    }

    private static boolean enabled = true;

    record PreviewBlock(BlockPos pos, boolean add) {}

    private static final AtomicReference<List<PreviewBlock>> PREVIEW =
        new AtomicReference<>(List.of());
    private static int previewCooldown = 0;

    private static final ExecutorService PREVIEW_EXECUTOR =
        Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "BuildPali-SculptPreviewWorker");
            t.setDaemon(true);
            return t;
        });

    private static final AtomicBoolean CALCULATING =
        new AtomicBoolean(false);

    record PreviewRequest(ClientWorld world, BlockPos center, int radius, boolean remove, String material, String mode) {}

    private static final AtomicReference<PreviewRequest> PENDING_REQUEST =
        new AtomicReference<>(null);

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(SculptPreviewRenderer::render);
    }

    private static volatile BlockPos hoveredTarget = null;
    private static volatile int hoveredRadius      = 10;
    private static volatile String hoveredShape    = "sphere";

    public static void setEnabled(boolean e) { enabled = e; }
    public static boolean isEnabled()        { return enabled; }

    // ── Tick ─────────────────────────────────────────────────────────────────

    public static void onClientTick(MinecraftClient mc) {
        if (!enabled || !SculptModeHandler.isActive()) {
            PREVIEW.set(List.of());
            hoveredTarget = null;
            return;
        }
        if (mc.player == null || mc.world == null || mc.currentScreen != null) {
            hoveredTarget = null;
            return;
        }

        BlockPos target = crosshairTarget(mc);
        hoveredTarget = target;
        EditorState f = EditorState.get();
        hoveredRadius = Math.max(1, f.brushRadius);
        hoveredShape  = SculptModeHandler.getBrushShape();

        boolean leftHeld  = mc.options.attackKey.isPressed();
        boolean rightHeld = mc.options.useKey.isPressed();
        if (!leftHeld && !rightHeld) { PREVIEW.set(List.of()); return; }

        if (--previewCooldown > 0) return;
        previewCooldown = PREVIEW_TICKS;

        if (target == null) { PREVIEW.set(List.of()); return; }

        int    radius     = hoveredRadius;
        boolean remove    = rightHeld;
        String material   = SculptModeHandler.getSculptMaterial();
        String mode       = SculptModeHandler.getBrushMode();

        PENDING_REQUEST.set(new PreviewRequest(mc.world, target, radius, remove, material, mode));
        triggerAsyncCompute();
    }

    // ── Async Compute Pipeline ────────────────────────────────────────────────

    private static void triggerAsyncCompute() {
        if (!CALCULATING.compareAndSet(false, true)) {
            return; // Worker is busy, it will pick up PENDING_REQUEST upon completion
        }
        PREVIEW_EXECUTOR.submit(() -> {
            try {
                PreviewRequest req;
                while ((req = PENDING_REQUEST.getAndSet(null)) != null) {
                    computePreviewInternal(req);
                }
            } finally {
                CALCULATING.set(false);
                if (PENDING_REQUEST.get() != null) {
                    triggerAsyncCompute();
                }
            }
        });
    }

    private static void computePreviewInternal(PreviewRequest req) {
        try {
            ClientWorld world = req.world();
            BlockPos center   = req.center();
            int radius        = req.radius();
            boolean remove    = req.remove();
            String material   = req.material();
            String mode       = req.mode();

            String op;
            if (remove) {
                op = switch (mode) {
                    case "inflate" -> "carve";
                    case "carve"   -> "inflate";
                    case "raise"   -> "lower";
                    case "lower"   -> "raise";
                    case "pinch"   -> "inflate";
                    default        -> mode;
                };
            } else {
                op = mode;
            }

            BlockPos3i centerBp =
                new BlockPos3i(center.getX(), center.getY(), center.getZ());

            int cy = center.getY();
            int searchTop = Math.min(world.getTopY() - 1, cy + radius + 4);
            int searchBottom = Math.max(world.getBottomY(), cy - radius - 4);
            BlockPos.Mutable surfPos = new BlockPos.Mutable();

            BiFunction<Integer, Integer, Integer> surfaceFinder =
                (bx, bz) -> {
                    int worldSurfaceY = world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1;
                    if (cy >= worldSurfaceY - 4) {
                        return worldSurfaceY;
                    }
                    for (int y = searchTop; y >= searchBottom; y--) {
                        if (!world.getBlockState(surfPos.set(bx, y, bz)).isAir()) return y;
                    }
                    return worldSurfaceY >= 0 ? worldSurfaceY : -1;
                };

            BlockPos.Mutable mutablePos = new BlockPos.Mutable();
            MeshDeformEngine.BlockAccessor3i accessor =
                (x, y, z) -> Registries.BLOCK
                    .getId(world.getBlockState(mutablePos.set(x, y, z)).getBlock()).toString();

            MeshDeformEngine.Op opEnum;
            try {
                opEnum = MeshDeformEngine.Op.valueOf(op.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                opEnum = MeshDeformEngine.Op.RAISE;
            }

            MeshDeformEngine.BrushShape shape;
            try {
                shape = MeshDeformEngine.BrushShape.valueOf(
                    SculptModeHandler.getBrushShape().toUpperCase(Locale.ROOT));
            } catch (Exception e) {
                shape = MeshDeformEngine.BrushShape.SPHERE;
            }
            String mask = SculptModeHandler.getBrushMask();

            double strength = (double) SculptModeHandler.getStrength();
            List<MeshDeformEngine.BlockChange> changes =
                MeshDeformEngine.compute(
                    surfaceFinder, accessor, centerBp,
                    radius, strength, opEnum,
                    MeshDeformEngine.Falloff.COSINE,
                    material, center.getY(),
                    shape, mask);

            List<PreviewBlock> preview = new ArrayList<>();
            for (MeshDeformEngine.BlockChange c : changes) {
                if (preview.size() >= MAX_PREVIEW_BLOCKS) break;
                BlockPos3i p = c.pos();
                preview.add(new PreviewBlock(
                    new BlockPos(p.getX(), p.getY(), p.getZ()), !c.isRemoval()));
            }
            PREVIEW.set(Collections.unmodifiableList(preview));
        } catch (Exception e) {
            PREVIEW.set(List.of());
        }
    }

    // ── Render ────────────────────────────────────────────────────────────────

    private static void render(WorldRenderContext context) {
        if (!enabled || !SculptModeHandler.isActive()) return;

        Vec3d cam                     = context.camera().getPos();
        MatrixStack matrices          = context.matrixStack();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        List<PreviewBlock> preview = PREVIEW.get();
        BlockPos hover = hoveredTarget;

        if (preview.isEmpty() && hover == null) return;

        matrices.push();
        matrices.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

        // 1. Hover 3D Brush Cursor Outline (Wireframe)
        if (hover != null) {
            renderBrushCursor(matrices, lines, hover, hoveredRadius, hoveredShape);
        }

        // 2. Active block changes preview (when holding click) — fixed semantic state colors (§7)
        if (!preview.isEmpty()) {
            float ar = Ghost.r(Ghost.SCULPT_ADD), ag = Ghost.g(Ghost.SCULPT_ADD), ab = Ghost.b(Ghost.SCULPT_ADD), aa = Ghost.a(Ghost.SCULPT_ADD);
            float rr = Ghost.r(Ghost.SCULPT_REMOVE), rg = Ghost.g(Ghost.SCULPT_REMOVE), rb = Ghost.b(Ghost.SCULPT_REMOVE), ra = Ghost.a(Ghost.SCULPT_REMOVE);
            for (PreviewBlock pb : preview) {
                BlockPos p = pb.pos();
                double x = p.getX(), y = p.getY(), z = p.getZ();
                if (pb.add())
                    WorldRenderer.drawBox(matrices, lines, x, y, z, x + 1, y + 1, z + 1, ar, ag, ab, aa);
                else
                    WorldRenderer.drawBox(matrices, lines, x, y, z, x + 1, y + 1, z + 1, rr, rg, rb, ra);
            }
        }

        matrices.pop();
    }

    private static void renderBrushCursor(MatrixStack matrices, VertexConsumer lines,
                                          BlockPos center, int radius, String shape) {
        double cx = center.getX() + 0.5;
        double cy = center.getY() + 0.5;
        double cz = center.getZ() + 0.5;
        double r  = radius + 0.5;

        float cr = PreviewPalette.selectionR(), cg = PreviewPalette.selectionG(), cb = PreviewPalette.selectionB(), ca = PreviewPalette.A_OUTLINE;

        switch (shape != null ? shape.toLowerCase(Locale.ROOT) : "sphere") {
            case "cube" -> {
                WorldRenderer.drawBox(matrices, lines, cx - r, cy - r, cz - r, cx + r, cy + r, cz + r, cr, cg, cb, ca);
            }
            case "cylinder" -> {
                // Top, bottom, center horizontal rings
                drawCircleRing(matrices, lines, cx, cy + r, cz, r, 0, cr, cg, cb, ca);
                drawCircleRing(matrices, lines, cx, cy,     cz, r, 0, cr, cg, cb, ca * 0.4f);
                drawCircleRing(matrices, lines, cx, cy - r, cz, r, 0, cr, cg, cb, ca);
                // 4 vertical connecting lines
                drawLine(matrices, lines, cx + r, cy - r, cz, cx + r, cy + r, cz, cr, cg, cb, ca);
                drawLine(matrices, lines, cx - r, cy - r, cz, cx - r, cy + r, cz, cr, cg, cb, ca);
                drawLine(matrices, lines, cx, cy - r, cz + r, cx, cy + r, cz + r, cr, cg, cb, ca);
                drawLine(matrices, lines, cx, cy - r, cz - r, cx, cy + r, cz - r, cr, cg, cb, ca);
            }
            default -> { // SPHERE
                // 3 orthogonal rings
                drawCircleRing(matrices, lines, cx, cy, cz, r, 0, cr, cg, cb, ca); // XZ (horizontal)
                drawCircleRing(matrices, lines, cx, cy, cz, r, 1, cr, cg, cb, ca); // XY (vertical)
                drawCircleRing(matrices, lines, cx, cy, cz, r, 2, cr, cg, cb, ca); // YZ (vertical)
                // Subtle bounding box
                WorldRenderer.drawBox(matrices, lines, cx - r, cy - r, cz - r, cx + r, cy + r, cz + r, cr, cg, cb, 0.15f);
            }
        }
    }

    private static void drawCircleRing(MatrixStack matrices, VertexConsumer lines,
                                       double cx, double cy, double cz,
                                       double r, int plane,
                                       float red, float green, float blue, float alpha) {
        var mat = matrices.peek().getPositionMatrix();
        var normalMat = matrices.peek();
        for (int i = 0; i < RING_SEGMENTS; i++) {
            int nextIdx = (i + 1) & 31;
            double cos1 = RING_COS[i] * r, sin1 = RING_SIN[i] * r;
            double cos2 = RING_COS[nextIdx] * r, sin2 = RING_SIN[nextIdx] * r;

            double x1 = cx, y1 = cy, z1 = cz;
            double x2 = cx, y2 = cy, z2 = cz;
            double nx = 0, ny = 0, nz = 0;

            if (plane == 0) { // XZ
                x1 += cos1; z1 += sin1;
                x2 += cos2; z2 += sin2;
                ny = 1.0;
            } else if (plane == 1) { // XY
                x1 += cos1; y1 += sin1;
                x2 += cos2; y2 += sin2;
                nz = 1.0;
            } else { // YZ
                y1 += cos1; z1 += sin1;
                y2 += cos2; z2 += sin2;
                nx = 1.0;
            }

            lines.vertex(mat, (float) x1, (float) y1, (float) z1)
                 .color(red, green, blue, alpha)
                 .normal(normalMat, (float) nx, (float) ny, (float) nz);
            lines.vertex(mat, (float) x2, (float) y2, (float) z2)
                 .color(red, green, blue, alpha)
                 .normal(normalMat, (float) nx, (float) ny, (float) nz);
        }
    }

    private static void drawLine(MatrixStack matrices, VertexConsumer lines,
                                 double x1, double y1, double z1,
                                 double x2, double y2, double z2,
                                 float r, float g, float b, float a) {
        var mat = matrices.peek().getPositionMatrix();
        var normalMat = matrices.peek();
        lines.vertex(mat, (float) x1, (float) y1, (float) z1)
             .color(r, g, b, a)
             .normal(normalMat, 0f, 1f, 0f);
        lines.vertex(mat, (float) x2, (float) y2, (float) z2)
             .color(r, g, b, a)
             .normal(normalMat, 0f, 1f, 0f);
    }

    // ── Helper ────────────────────────────────────────────────────────────────

    private static BlockPos crosshairTarget(MinecraftClient mc) {
        // 에디터 GUI가 열려 있으면 마우스 커서 히트, 아니면 플레이어 크로스헤어.
        BlockHitResult h = ViewportRaycastManager.previewHit();
        if (h != null) return h.getBlockPos();
        if (mc.crosshairTarget instanceof BlockHitResult bhr
                && bhr.getType() != HitResult.Type.MISS)
            return bhr.getBlockPos();
        return null;
    }
}


