package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import dev.buildpali.core.logic.expression.ExpressionParser;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * 📐 사이드패널 특화 실시간 3D 기하 변형 메쉬 캔버스 (DeformMeshCanvas)
 *
 * <p>세로가 긴 사이드패널(폭 180~240px)에 최적화된 컴팩트한 인터랙티브 3D 캔버스입니다.
 * 사용자가 입력한 X', Y', Z' 수식에 따라 9×9 점 그리드가 실시간으로 왜곡되는 형태를
 * 마우스 회전(Orbit) 및 고도별 그라데이션 와이어프레임으로 렌더링합니다.</p>
 */
public class DeformMeshCanvas {

    private static final int GRID_SIZE = 9; // 9x9 = 81 포인트
    private static final double RANGE = 4.0; // x, z 범위: -4 ~ +4

    private final FlowLayout container;
    private String xExpr = "x";
    private String yExpr = "y + sin(x/3.0)*2.0";
    private String zExpr = "z";

    private float yaw = 35.0f;
    private float pitch = 22.0f;
    private double lastMouseX = 0;
    private double lastMouseY = 0;
    private boolean isDragging = false;

    // 캐시된 3D 정점 좌표 [i][j][3] (x, y, z)
    private final double[][][] vertices = new double[GRID_SIZE][GRID_SIZE][3];
    private double minY = 0;
    private double maxY = 1;
    private boolean validSyntax = true;

    public DeformMeshCanvas(int height) {
        this.container = Containers.verticalFlow(Sizing.fill(100), Sizing.fixed(height));
        this.container.padding(Insets.of(0));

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
                yaw = 35.0f;
                pitch = 22.0f;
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

        recomputeMesh();
    }

    public FlowLayout getContainer() {
        return container;
    }

    public void updateFormulas(String xFormula, String yFormula, String zFormula) {
        this.xExpr = (xFormula != null && !xFormula.isBlank()) ? xFormula.trim() : "x";
        this.yExpr = (yFormula != null && !yFormula.isBlank()) ? yFormula.trim() : "y";
        this.zExpr = (zFormula != null && !zFormula.isBlank()) ? zFormula.trim() : "z";
        recomputeMesh();
    }

    public void resetView() {
        this.yaw = 35.0f;
        this.pitch = 22.0f;
    }

    /**
     * 9x9 메쉬 포인트들의 변형 좌표를 실시간 파싱 및 계산합니다.
     */
    private void recomputeMesh() {
        try {
            ExpressionParser px = new ExpressionParser(xExpr);
            ExpressionParser py = new ExpressionParser(yExpr);
            ExpressionParser pz = new ExpressionParser(zExpr);

            double step = (RANGE * 2.0) / (GRID_SIZE - 1);
            minY = Double.MAX_VALUE;
            maxY = -Double.MAX_VALUE;

            for (int i = 0; i < GRID_SIZE; i++) {
                double rawX = -RANGE + i * step;
                for (int j = 0; j < GRID_SIZE; j++) {
                    double rawZ = -RANGE + j * step;
                    double rawY = 0.0; // 기본 평면 그리드 기준

                    double nx = px.evaluate(rawX, rawY, rawZ);
                    double ny = py.evaluate(rawX, rawY, rawZ);
                    double nz = pz.evaluate(rawX, rawY, rawZ);

                    if (Double.isNaN(nx) || Double.isInfinite(nx)) nx = rawX;
                    if (Double.isNaN(ny) || Double.isInfinite(ny)) ny = rawY;
                    if (Double.isNaN(nz) || Double.isInfinite(nz)) nz = rawZ;

                    vertices[i][j][0] = nx;
                    vertices[i][j][1] = ny;
                    vertices[i][j][2] = nz;

                    if (ny < minY) minY = ny;
                    if (ny > maxY) maxY = ny;
                }
            }
            if (maxY <= minY) {
                maxY = minY + 1.0;
            }
            validSyntax = true;
        } catch (Exception e) {
            // 타이핑 중 불완전한 문법일 경우 플래그만 설정하고 이전 유효 메쉬 유지
            validSyntax = false;
        }
    }

    private void renderCanvas(DrawContext context, int x, int y, int w, int h) {
        // 1. 캔버스 배경 (다크 엔지니어링 그리드)
        context.fill(x, y, x + w, y + h, 0xFF0D1117);
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF121620);

        // 상단 안내 바
        var tr = MinecraftClient.getInstance().textRenderer;
        String titleStr = validSyntax ? "📐 3D 변형 메쉬 뷰포트 (드래그 회전)" : "⚠ 수식 문법 오류 (수정 중...)";
        int titleColor = validSyntax ? 0xFF94A3B8 : 0xFFF87171;
        context.drawText(tr, titleStr, x + 6, y + 5, titleColor, false);

        // 2. 3D 투영 매트릭스 계산
        double radYaw = Math.toRadians(yaw);
        double radPitch = Math.toRadians(pitch);
        double cosY = Math.cos(radYaw), sinY = Math.sin(radYaw);
        double cosP = Math.cos(radPitch), sinP = Math.sin(radPitch);

        int cx = x + w / 2;
        int cy = y + h / 2 + 6;
        double scale = Math.min(w, h) / 13.0; // 패널 폭에 맞춘 동적 배율

        int[][] screenX = new int[GRID_SIZE][GRID_SIZE];
        int[][] screenY = new int[GRID_SIZE][GRID_SIZE];

        for (int i = 0; i < GRID_SIZE; i++) {
            for (int j = 0; j < GRID_SIZE; j++) {
                double vx = vertices[i][j][0];
                double vy = vertices[i][j][1];
                double vz = vertices[i][j][2];

                // Yaw 회전 (Y축 기준)
                double rx = vx * cosY - vz * sinY;
                double rz = vx * sinY + vz * cosY;

                // Pitch 회전 (X축 기준)
                double ry = vy * cosP - rz * sinP;

                screenX[i][j] = cx + (int) Math.round(rx * scale);
                screenY[i][j] = cy - (int) Math.round(ry * scale);
            }
        }

        // 3. 와이어프레임 라인 렌더링
        for (int i = 0; i < GRID_SIZE; i++) {
            for (int j = 0; j < GRID_SIZE; j++) {
                int x1 = screenX[i][j];
                int y1 = screenY[i][j];
                double heightNorm = (vertices[i][j][1] - minY) / (maxY - minY);
                int lineColor = getGradientColor(heightNorm);

                // 가로선 (i -> i+1)
                if (i + 1 < GRID_SIZE) {
                    int x2 = screenX[i + 1][j];
                    int y2 = screenY[i + 1][j];
                    drawLine(context, x1, y1, x2, y2, lineColor);
                }

                // 세로선 (j -> j+1)
                if (j + 1 < GRID_SIZE) {
                    int x2 = screenX[i][j + 1];
                    int y2 = screenY[i][j + 1];
                    drawLine(context, x1, y1, x2, y2, lineColor);
                }

                // 정점 포인트 도트 강조
                if (x1 >= x && x1 < x + w && y1 >= y + 14 && y1 < y + h) {
                    context.fill(x1, y1, x1 + 1, y1 + 1, 0xFFE2E8F0);
                }
            }
        }

        // 4. 외곽선 테두리
        context.fill(x, y, x + w, y + 1, 0xFF1E293B);
        context.fill(x, y + h - 1, x + w, y + h, 0xFF1E293B);
        context.fill(x, y, x + 1, y + h, 0xFF1E293B);
        context.fill(x + w - 1, y, x + w, y + h, 0xFF1E293B);

        // 좌하단 회전 각도 뱃지
        String degStr = String.format("Yaw: %d°  Pitch: %d°", (int) yaw % 360, (int) pitch);
        context.drawText(tr, degStr, x + 6, y + h - 11, 0xFF64748B, false);
    }

    /**
     * 고도(Y)에 따른 깊이 그라데이션 색상 산출
     * 저지대(Cyan/Blue) -> 중지대(Emerald Green) -> 고지대(Amber/Orange)
     */
    private static int getGradientColor(double t) {
        double clamped = Math.max(0.0, Math.min(1.0, t));
        if (clamped < 0.5) {
            double p = clamped * 2.0; // 0.0 -> 1.0
            int r = (int) (0x38 + p * (0x10 - 0x38));
            int g = (int) (0xBD + p * (0xB9 - 0xBD));
            int b = (int) (0xF8 + p * (0x81 - 0xF8));
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        } else {
            double p = (clamped - 0.5) * 2.0; // 0.0 -> 1.0
            int r = (int) (0x10 + p * (0xF5 - 0x10));
            int g = (int) (0xB9 + p * (0x9E - 0xB9));
            int b = (int) (0x81 + p * (0x0B - 0x81));
            return 0xFF000000 | (r << 16) | (g << 8) | b;
        }
    }

    /**
     * Bresenham 알고리즘을 사용한 2D 라인 렌더링
     */
    private static void drawLine(DrawContext context, int x1, int y1, int x2, int y2, int color) {
        int dx = Math.abs(x2 - x1);
        int dy = Math.abs(y2 - y1);
        int sx = x1 < x2 ? 1 : -1;
        int sy = y1 < y2 ? 1 : -1;
        int err = dx - dy;

        int curX = x1, curY = y1;
        while (true) {
            context.fill(curX, curY, curX + 1, curY + 1, color);
            if (curX == x2 && curY == y2) break;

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
}
