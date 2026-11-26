package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.GuiText;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 *  범용 3D 와이어프레임 메쉬 뷰포트 베이스 클래스 (Abstract3DMeshCanvas)
 *
 * <p>사이드패널 및 모달 등 임베딩 환경에 최적화된 3D 뷰포트입니다.
 * 마우스 드래그 오빗 회전(Yaw/Pitch), 투영 변환, 동적 LOD(격자 크기) 조절,
 * 고도별 깊이 그라데이션 컬러 매핑 및 라인 렌더링을 처리합니다.</p>
 */
public abstract class Abstract3DMeshCanvas {

    protected int gridSize = 9; // 기본 9x9 = 81 포인트
    protected double range = 4.0; // x, z 범위 (-range ~ +range)

    protected final FlowLayout container;
    protected float yaw = 35.0f;
    protected float pitch = 22.0f;
    protected double lastMouseX = 0;
    protected double lastMouseY = 0;
    protected boolean isDragging = false;

    // 캐시된 3D 정점 좌표 [i][j][3] (x, y, z)
    protected double[][][] vertices;
    protected double minY = 0;
    protected double maxY = 1;
    protected boolean validSyntax = true;

    private boolean initialized = false;

    public Abstract3DMeshCanvas(int height, int initialGridSize) {
        this.gridSize = Math.max(5, Math.min(21, initialGridSize));
        this.vertices = new double[this.gridSize][this.gridSize][3];

        this.container = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(height));
        this.container.padding(Insets.of(0));
    }

    public FlowLayout getContainer() {
        if (!initialized) {
            initialized = true;
            initContainerBindings();
        }
        return container;
    }

    protected void initContainerBindings() {
        recomputeMesh();

        // 커스텀 렌더링 서피스
        this.container.surface((context, component) -> {
            renderCanvas(context, component.x(), component.y(), component.width(), component.height());
        });

        // 마우스 드래그를 통한 3D 오빗 회전
        this.container.mouseDown().subscribe((mx, my, btn) -> {
            if (btn == 0) {
                isDragging = true;
                lastMouseX = mx;
                lastMouseY = my;
                return true;
            } else if (btn == 1) {
                // 우클릭: 기본 각도 리셋
                resetView();
                return true;
            }
            return false;
        });

        this.container.mouseDrag().subscribe((mx, my, btn, dx, dy) -> {
            if (isDragging) {
                yaw += (float) dx * 1.6f;
                pitch = Math.max(-75.0f, Math.min(75.0f, pitch - (float) dy * 1.6f));
                return true;
            }
            return false;
        });

        this.container.mouseUp().subscribe((mx, my, btn) -> {
            isDragging = false;
            return false;
        });
    }

    public int getGridSize() {
        return gridSize;
    }

    public void setGridSize(int newSize) {
        int clamped = Math.max(5, Math.min(21, newSize));
        if (this.gridSize != clamped) {
            this.gridSize = clamped;
            this.vertices = new double[clamped][clamped][3];
            recomputeMesh();
        }
    }

    public void resetView() {
        this.yaw = 35.0f;
        this.pitch = 22.0f;
    }

    public boolean isValidSyntax() {
        return validSyntax;
    }

    /**
     * 하위 구현 클래스에서 x, y, z 변환 계산을 수행합니다.
     *
     * @param outVertices 정점 좌표 버퍼 [size][size][3]
     * @param size 격자 크기
     * @param range x, z 좌표 범위
     * @return 계산 성공 여부 (문법 오류 시 false)
     */
    protected abstract boolean computeVertices(double[][][] outVertices, int size, double range);

    /**
     * 메쉬 포인트들의 변형 좌표를 실시간 재계산합니다.
     */
    public void recomputeMesh() {
        try {
            double[][][] scratch = new double[gridSize][gridSize][3];
            boolean success = computeVertices(scratch, gridSize, range);
            if (success) {
                for (int i = 0; i < gridSize; i++) {
                    for (int j = 0; j < gridSize; j++) {
                        System.arraycopy(scratch[i][j], 0, vertices[i][j], 0, 3);
                    }
                }
                minY = Double.MAX_VALUE;
                maxY = -Double.MAX_VALUE;
                for (int i = 0; i < gridSize; i++) {
                    for (int j = 0; j < gridSize; j++) {
                        double ny = vertices[i][j][1];
                        if (ny < minY) minY = ny;
                        if (ny > maxY) maxY = ny;
                    }
                }
                if (maxY <= minY) {
                    maxY = minY + 1.0;
                }
                validSyntax = true;
            } else {
                validSyntax = false;
            }
        } catch (Exception e) {
            validSyntax = false;
        }
    }

    protected void renderCanvas(DrawContext context, int x, int y, int w, int h) {
        // 1. 캔버스 배경
        int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
        context.fill(x, y, x + w, y + h, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, EditorStyle.get(EditorStyle.Token.SECTION_BG));

        // 상단 안내 바
        var tr = MinecraftClient.getInstance().textRenderer;
        String titleStr = validSyntax
            ? GuiText.tr("gui.deform_studio.viewport", gridSize, gridSize).getString()
            : GuiText.tr("gui.deform_studio.syntax_error").getString();
        int titleColor = validSyntax ? EditorStyle.get(EditorStyle.Token.TEXT_MUTED) : EditorStyle.semanticDangerText();
        context.drawText(tr, titleStr, x + 6, y + 5, titleColor, false);

        // 2. 3D 투영 매트릭스 계산
        double radYaw = Math.toRadians(yaw);
        double radPitch = Math.toRadians(pitch);
        double cosY = Math.cos(radYaw), sinY = Math.sin(radYaw);
        double cosP = Math.cos(radPitch), sinP = Math.sin(radPitch);

        int cx = x + w / 2;
        int cy = y + h / 2 + 6;
        double scale = Math.min(w, h) / 13.0; // 패널 폭에 맞춘 동적 배율

        int[][] screenX = new int[gridSize][gridSize];
        int[][] screenY = new int[gridSize][gridSize];

        for (int i = 0; i < gridSize; i++) {
            for (int j = 0; j < gridSize; j++) {
                double vx = vertices[i][j][0];
                double vy = vertices[i][j][1];
                double vz = vertices[i][j][2];

                // Yaw 회전 (Y축 기준)
                double rx = vx * cosY - vz * sinY;
                double rz = vx * sinY + vz * cosY;

                // Pitch 회전 (X축 기준)
                double ry = vy * cosP - rz * sinP;

                long pxOff = Math.max(-100_000L, Math.min(100_000L, Math.round(rx * scale)));
                long pyOff = Math.max(-100_000L, Math.min(100_000L, Math.round(ry * scale)));
                screenX[i][j] = cx + (int) pxOff;
                screenY[i][j] = cy - (int) pyOff;
            }
        }

        // 3. 와이어프레임 라인 렌더링 (캔버스 내부로 클리핑)
        int clipMinX = x + 1, clipMinY = y + 14, clipMaxX = x + w - 2, clipMaxY = y + h - 2;
        int vertexCol = EditorStyle.get(EditorStyle.Token.TEXT);
        for (int i = 0; i < gridSize; i++) {
            for (int j = 0; j < gridSize; j++) {
                int x1 = screenX[i][j];
                int y1 = screenY[i][j];
                double heightNorm = (maxY > minY) ? (vertices[i][j][1] - minY) / (maxY - minY) : 0.5;
                int lineColor = getGradientColor(heightNorm);

                // 가로선 (i -> i+1)
                if (i + 1 < gridSize) {
                    int x2 = screenX[i + 1][j];
                    int y2 = screenY[i + 1][j];
                    drawLineClipped(context, x1, y1, x2, y2, clipMinX, clipMinY, clipMaxX, clipMaxY, lineColor);
                }

                // 세로선 (j -> j+1)
                if (j + 1 < gridSize) {
                    int x2 = screenX[i][j + 1];
                    int y2 = screenY[i][j + 1];
                    drawLineClipped(context, x1, y1, x2, y2, clipMinX, clipMinY, clipMaxX, clipMaxY, lineColor);
                }

                // 정점 포인트 도트 강조
                if (x1 >= clipMinX && x1 <= clipMaxX && y1 >= clipMinY && y1 <= clipMaxY) {
                    context.fill(x1, y1, x1 + 1, y1 + 1, vertexCol);
                }
            }
        }

        // 4. 외곽선 테두리
        context.fill(x, y, x + w, y + 1, borderCol);
        context.fill(x, y + h - 1, x + w, y + h, borderCol);
        context.fill(x, y, x + 1, y + h, borderCol);
        context.fill(x + w - 1, y, x + w, y + h, borderCol);

        // 좌하단 회전 각도 뱃지
        String degStr = GuiText.tr("gui.deform.view_angle", (int) yaw % 360, (int) pitch).getString();
        context.drawText(tr, degStr, x + 6, y + h - 11, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
    }

    protected static int getGradientColor(double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        if (clamped < 0.5) {
            double p = clamped * 2.0;
            int r = (int) (0x38 + p * (0x10 - 0x38));
            int g = (int) (0xBD + p * (0xB9 - 0xBD));
            int b = (int) (0xF8 + p * (0x81 - 0xF8));
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        } else {
            double p = (clamped - 0.5) * 2.0;
            int r = (int) (0x10 + p * (0xF5 - 0x10));
            int g = (int) (0xB9 + p * (0x9E - 0xB9));
            int b = (int) (0x81 + p * (0x0B - 0x81));
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    /** Clips a segment onto [minX,maxX] x [minY,maxY] via Liang-Barsky, or returns null when outside. */
    public static int[] clipLine(int x1, int y1, int x2, int y2, int minX, int minY, int maxX, int maxY) {
        if (minX > maxX || minY > maxY) return null;
        double dx = (double) x2 - x1;
        double dy = (double) y2 - y1;
        double t0 = 0.0;
        double t1 = 1.0;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {(double) x1 - minX, (double) maxX - x1, (double) y1 - minY, (double) maxY - y1};
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0.0) {
                if (q[i] < 0.0) return null;
            } else {
                double t = q[i] / p[i];
                if (p[i] < 0.0) {
                    if (t > t1) return null;
                    if (t > t0) t0 = t;
                } else {
                    if (t < t0) return null;
                    if (t < t1) t1 = t;
                }
            }
        }
        return new int[]{
            (int) Math.round(x1 + t0 * dx),
            (int) Math.round(y1 + t0 * dy),
            (int) Math.round(x1 + t1 * dx),
            (int) Math.round(y1 + t1 * dy)
        };
    }

    protected static void drawLineClipped(DrawContext context, int x1, int y1, int x2, int y2,
                                          int minX, int minY, int maxX, int maxY, int color) {
        int[] clipped = clipLine(x1, y1, x2, y2, minX, minY, maxX, maxY);
        if (clipped == null) return;
        int cx1 = clipped[0], cy1 = clipped[1], cx2 = clipped[2], cy2 = clipped[3];
        int dx = Math.abs(cx2 - cx1);
        int dy = Math.abs(cy2 - cy1);
        int sx = cx1 < cx2 ? 1 : -1;
        int sy = cy1 < cy2 ? 1 : -1;
        int err = dx - dy;

        int maxSteps = Math.max(maxX - minX, maxY - minY) * 2 + 16;
        int curX = cx1, curY = cy1;
        for (int step = 0; step <= maxSteps; step++) {
            context.fill(curX, curY, curX + 1, curY + 1, color);
            if (curX == cx2 && curY == cy2) break;

            int e2 = 2 * err;
            if (e2 > -dy) {
                err -= dy;
                curX += sx;
            }
            if (e2 < dx) {
                err += dx;
                curY += sy;
            }
        }
    }

    protected static void drawLine(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        drawLineClipped(context, x1, y1, x2, y2, -10_000, -10_000, 10_000, 10_000, color);
    }
}
