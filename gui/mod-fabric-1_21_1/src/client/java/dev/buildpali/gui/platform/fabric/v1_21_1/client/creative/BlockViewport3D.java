package dev.buildpali.gui.platform.fabric.v1_21_1.client.creative;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

/**
 * 3D 뷰포트 실시간 미리보기
 *
 * 기능 3: 3D Model Viewport
 * - 블록의 3D 형태와 방향을 미니 캔버스에서 확인
 * - 마우스 드래그로 회전
 */
public class BlockViewport3D {

    private float rotationX = 30.0f;
    private float rotationY = 45.0f;
    private float zoom = 1.0f;

    private int lastMouseX = -1;
    private int lastMouseY = -1;
    private boolean isDragging = false;

    /**
     * 3D 블록 렌더링
     *
     * @param context 그리기 컨텍스트
     * @param block 렌더링할 블록
     * @param x 렌더링 시작 X 좌표
     * @param y 렌더링 시작 Y 좌표
     * @param size 뷰포트 크기
     */
    public void render(DrawContext context, Block block, int x, int y, int size) {
        if (block == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return;

        BlockState state = block.getDefaultState();

        MatrixStack matrices = context.getMatrices();
        matrices.push();

        // 뷰포트 중앙으로 이동
        matrices.translate(x + size / 2.0, y + size / 2.0, 150);

        // 줌 적용
        float scale = size * 0.6f * zoom;
        matrices.scale(scale, -scale, scale);

        // 회전 적용
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rotationX));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(rotationY));

        // 블록을 중앙에 배치하기 위해 오프셋
        matrices.translate(-0.5, -0.5, -0.5);

        // 블록 렌더링
        try {
            BakedModel model = client.getBlockRenderManager().getModel(state);

            VertexConsumerProvider.Immediate immediate = client.getBufferBuilders().getEntityVertexConsumers();

            client.getBlockRenderManager().getModelRenderer().render(
                matrices.peek(),
                immediate.getBuffer(RenderLayer.getSolid()),
                state,
                model,
                1.0f, 1.0f, 1.0f,
                0xF000F0, // 밝기
                OverlayTexture.DEFAULT_UV
            );

            immediate.draw();
        } catch (Exception e) {
            // 렌더링 실패 시 무시
        }

        matrices.pop();
    }

    /**
     * 마우스 드래그 시작
     */
    public void startDrag(int mouseX, int mouseY) {
        isDragging = true;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    /**
     * 마우스 드래그 중
     */
    public void updateDrag(int mouseX, int mouseY) {
        if (!isDragging) return;
        if (lastMouseX < 0 || lastMouseY < 0) {
            lastMouseX = mouseX;
            lastMouseY = mouseY;
            return;
        }

        int dx = mouseX - lastMouseX;
        int dy = mouseY - lastMouseY;

        rotationY += dx * 0.5f;
        rotationX += dy * 0.5f;

        // 회전 범위 제한
        rotationX = Math.max(-90, Math.min(90, rotationX));
        rotationY = rotationY % 360;

        lastMouseX = mouseX;
        lastMouseY = mouseY;
    }

    /**
     * 마우스 드래그 종료
     */
    public void endDrag() {
        isDragging = false;
        lastMouseX = -1;
        lastMouseY = -1;
    }

    /**
     * 줌 인/아웃
     */
    public void zoom(double delta) {
        zoom = zoom + (float) (delta * 0.1);
        zoom = Math.max(0.5f, Math.min(2.0f, zoom));
    }

    /**
     * 회전 리셋
     */
    public void reset() {
        rotationX = 30.0f;
        rotationY = 45.0f;
        zoom = 1.0f;
    }

    /**
     * 특정 영역 안에 마우스가 있는지 확인
     */
    public boolean isMouseOver(int mouseX, int mouseY, int x, int y, int size) {
        return mouseX >= x && mouseX < x + size && mouseY >= y && mouseY < y + size;
    }
}

