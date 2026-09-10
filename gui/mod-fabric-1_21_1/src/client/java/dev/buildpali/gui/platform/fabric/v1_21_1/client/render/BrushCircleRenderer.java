package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * 브러시 반경 원형 HUD 렌더러.
 *
 * <p>브러시 모드가 활성화된 경우 플레이어가 바라보는 블록 위에
 * 브러시 반경에 해당하는 원을 그린다. VoxelSniper/Axiom의 브러시
 * 시각화 기능과 동일한 UX.</p>
 *
 * <h3>색상 코딩</h3>
 * <ul>
 *   <li>sphere/smooth — 파란 원</li>
 *   <li>flatten/flatten — 노란 원</li>
 *   <li>erode/raise/lower — 빨간 원</li>
 *   <li>기타 — 흰 원</li>
 * </ul>
 */
public final class BrushCircleRenderer {

    private static final int SEGMENTS = 72; // 원 분할 수
    private static final double[] CIRCLE_COS = new double[SEGMENTS];
    private static final double[] CIRCLE_SIN = new double[SEGMENTS];
    private static final float[] TICK_COS = {1.0f, 0.0f, -1.0f, 0.0f};
    private static final float[] TICK_SIN = {0.0f, 1.0f, 0.0f, -1.0f};

    static {
        for (int i = 0; i < SEGMENTS; i++) {
            double a = 2.0 * Math.PI * i / SEGMENTS;
            CIRCLE_COS[i] = Math.cos(a);
            CIRCLE_SIN[i] = Math.sin(a);
        }
    }

    private BrushCircleRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(BrushCircleRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        EditorState f = EditorState.get();
        if (!f.brushActive) return;
        // 구/교체/패턴 브러시는 3D 표면 와이어프레임(GhostPreviewRenderer)으로 표시하므로
        // 평면 원은 컬럼 기반 도구(지형 브러시 / 바이옴)에만 그린다.
        String bt = f.brushType == null ? "" : f.brushType;
        if ("sphere".equals(bt) || "replace".equals(bt) || "pattern".equals(bt)) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        BlockHitResult blockHit = dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager.getCurrentHit();
        if (blockHit == null || blockHit.getType() == net.minecraft.util.hit.HitResult.Type.MISS) {
            if (mc.crosshairTarget instanceof BlockHitResult fallback) blockHit = fallback;
        }
        if (blockHit == null || blockHit.getType() == net.minecraft.util.hit.HitResult.Type.MISS) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        BlockPos target = blockHit.getBlockPos();
        Vec3d camPos = context.camera().getPos();

        // 브러시 타입별 색상
        float[] color = brushColor(f.brushType);
        float r = color[0], g = color[1], b = color[2], a = 0.90f;

        int radius = f.brushRadius;

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);

        Matrix4f pos  = matrices.peek().getPositionMatrix();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.LINES);

        // 원 중심 (블록 위 면)
        double cx = target.getX() + 0.5;
        double cy = target.getY() + 1.0 + 0.02;
        double cz = target.getZ() + 0.5;

        // 원 그리기 (XZ 평면) — normal은 (0,1,0) 고정
        for (int i = 0; i < SEGMENTS; i++) {
            int nextIdx = (i + 1 == SEGMENTS) ? 0 : i + 1;

            float x1 = (float)(cx + CIRCLE_COS[i] * radius);
            float z1 = (float)(cz + CIRCLE_SIN[i] * radius);
            float x2 = (float)(cx + CIRCLE_COS[nextIdx] * radius);
            float z2 = (float)(cz + CIRCLE_SIN[nextIdx] * radius);

            lines.vertex(pos, x1, (float)cy, z1).color(r, g, b, a).normal(matrices.peek(), 0, 1, 0);
            lines.vertex(pos, x2, (float)cy, z2).color(r, g, b, a).normal(matrices.peek(), 0, 1, 0);
        }

        // 반지름 눈금 (4방향)
        for (int i = 0; i < 4; i++) {
            float cos = TICK_COS[i];
            float sin = TICK_SIN[i];
            float ox = (float)(cx + cos * radius);
            float oz = (float)(cz + sin * radius);
            float dx = cos * 0.4f;
            float dz = sin * 0.4f;
            lines.vertex(pos, ox - dx, (float)cy, oz - dz).color(r, g, b, 1f).normal(matrices.peek(), 0, 1, 0);
            lines.vertex(pos, ox + dx, (float)cy, oz + dz).color(r, g, b, 1f).normal(matrices.peek(), 0, 1, 0);
        }

        // 중심 십자
        float crossSize = 0.3f;
        lines.vertex(pos, (float)cx - crossSize, (float)cy, (float)cz).color(r, g, b, 0.7f).normal(matrices.peek(), 1, 0, 0);
        lines.vertex(pos, (float)cx + crossSize, (float)cy, (float)cz).color(r, g, b, 0.7f).normal(matrices.peek(), 1, 0, 0);
        lines.vertex(pos, (float)cx, (float)cy, (float)cz - crossSize).color(r, g, b, 0.7f).normal(matrices.peek(), 0, 0, 1);
        lines.vertex(pos, (float)cx, (float)cy, (float)cz + crossSize).color(r, g, b, 0.7f).normal(matrices.peek(), 0, 0, 1);

        matrices.pop();
    }

    private static float[] brushColor(String type) {
        if (type == null) return new float[]{1, 1, 1};
        return switch (type.toLowerCase()) {
            case "smooth"              -> new float[]{0.28f, 0.62f, 1.0f};  // 파랑
            case "flatten", "flat"     -> new float[]{1.0f,  0.85f, 0.1f};  // 노랑
            case "erode", "erosion"    -> new float[]{1.0f,  0.35f, 0.1f};  // 주황
            case "raise"               -> new float[]{0.3f,  1.0f,  0.3f};  // 초록
            case "lower"               -> new float[]{1.0f,  0.3f,  0.3f};  // 빨강
            case "gravity"             -> new float[]{0.8f,  0.4f,  1.0f};  // 보라
            case "biome"               -> new float[]{0.35f, 0.9f,  0.5f};  // 연두
            default                    -> new float[]{1.0f,  1.0f,  1.0f};  // 흰색
        };
    }
}


