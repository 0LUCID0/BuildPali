package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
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
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import net.minecraft.util.hit.HitResult;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.StrokeSurface;

/**
 * 브러시 반경 원형 HUD 렌더러.
 *
 * <p>컬럼 기반 도구(지형 브러시 smooth/erosion/raise/lower/gravity, 바이옴)에 대해
 * 커서가 가리키는 블록 위에 브러시 반경 원을 그린다. 구/교체/패턴 브러시는
 * {@link GhostPreviewRenderer}의 3D 표면 와이어프레임으로 표시한다.</p>
 *
 * <p>색은 {@link PreviewPalette} 통일 액센트 하나만 사용한다.</p>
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
        boolean clent = "clentaminator".equals(f.activeTool);
        if (!f.brushActive && !clent) return;
        // 구/교체/패턴 브러시는 3D 표면 와이어프레임(GhostPreviewRenderer)으로 표시하므로
        // 평면 원은 컬럼 기반 도구(지형 브러시 / 바이옴)에만 그린다.
        String bt = f.brushType == null ? "" : f.brushType;
        if (!clent && ("sphere".equals(bt) || "replace".equals(bt) || "pattern".equals(bt))) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        // the stroke's aim: where its next dab lands (not on the blocks the last one placed)
        BlockHitResult blockHit = StrokeSurface.previewHit();
        if (blockHit == null) return;

        VertexConsumerProvider consumers = context.consumers();
        MatrixStack matrices = context.matrixStack();
        if (consumers == null || matrices == null) return;

        BlockPos target = blockHit.getBlockPos();
        Vec3d camPos = context.camera().getPos();

        // 범위 테두리는 테마 선택 색을 사용 (§7)
        float r = PreviewPalette.selectionR(), g = PreviewPalette.selectionG(), b = PreviewPalette.selectionB(), a = PreviewPalette.A_OUTLINE;

        // the biome brush paints with its own slider's radius (the shared brush radius stayed 4 and drew the wrong circle)
        int radius = clent ? f.clentRadius : "biome_paint".equals(f.activeTool) ? f.biomeToolRadius : f.brushRadius;

        matrices.push();
        matrices.translate(-camPos.x, -camPos.y, -camPos.z);

        MatrixStack.Entry entry = matrices.peek();
        Matrix4f pos  = entry.getPositionMatrix();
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

            lines.vertex(pos, x1, (float)cy, z1).color(r, g, b, a).normal(entry, 0, 1, 0);
            lines.vertex(pos, x2, (float)cy, z2).color(r, g, b, a).normal(entry, 0, 1, 0);
        }

        // 반지름 눈금 (4방향)
        for (int i = 0; i < 4; i++) {
            float cos = TICK_COS[i];
            float sin = TICK_SIN[i];
            float ox = (float)(cx + cos * radius);
            float oz = (float)(cz + sin * radius);
            float dx = cos * 0.4f;
            float dz = sin * 0.4f;
            lines.vertex(pos, ox - dx, (float)cy, oz - dz).color(r, g, b, 1f).normal(entry, 0, 1, 0);
            lines.vertex(pos, ox + dx, (float)cy, oz + dz).color(r, g, b, 1f).normal(entry, 0, 1, 0);
        }

        // 중심 십자
        float crossSize = 0.3f;
        lines.vertex(pos, (float)cx - crossSize, (float)cy, (float)cz).color(r, g, b, 0.7f).normal(entry, 1, 0, 0);
        lines.vertex(pos, (float)cx + crossSize, (float)cy, (float)cz).color(r, g, b, 0.7f).normal(entry, 1, 0, 0);
        lines.vertex(pos, (float)cx, (float)cy, (float)cz - crossSize).color(r, g, b, 0.7f).normal(entry, 0, 0, 1);
        lines.vertex(pos, (float)cx, (float)cy, (float)cz + crossSize).color(r, g, b, 0.7f).normal(entry, 0, 0, 1);

        matrices.pop();
    }

}


