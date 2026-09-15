package dev.buildpali.gui.platform.fabric.v1_21_1.client.deform;

import dev.buildpali.core.logic.expression.ExpressionParser;

/**
 * 📐 사이드패널 특화 실시간 3D 기하 변형 메쉬 캔버스 (DeformMeshCanvas)
 *
 * <p>사용자가 입력한 X', Y', Z' 수식에 따라 점 그리드가 실시간으로 왜곡되는 형태를
 * 마우스 회전(Orbit) 및 고도별 그라데이션 와이어프레임으로 렌더링합니다.
 * {@link Abstract3DMeshCanvas}를 확장하여 동적 해상도(7x7, 9x9, 13x13)를 지원합니다.</p>
 */
public class DeformMeshCanvas extends Abstract3DMeshCanvas {

    private String xExpr = "x";
    private String yExpr = "y + sin(x/3.0)*2.0";
    private String zExpr = "z";

    public DeformMeshCanvas(int height) {
        this(height, 9);
    }

    public DeformMeshCanvas(int height, int initialGridSize) {
        super(height, initialGridSize);
        this.range = 4.0;
        recomputeMesh();
    }

    public String getXExpr() {
        return xExpr;
    }

    public String getYExpr() {
        return yExpr;
    }

    public String getZExpr() {
        return zExpr;
    }

    public void updateFormulas(String xFormula, String yFormula, String zFormula) {
        this.xExpr = (xFormula != null && !xFormula.isBlank()) ? xFormula.trim() : "x";
        this.yExpr = (yFormula != null && !yFormula.isBlank()) ? yFormula.trim() : "y";
        this.zExpr = (zFormula != null && !zFormula.isBlank()) ? zFormula.trim() : "z";
        recomputeMesh();
    }

    @Override
    protected boolean computeVertices(double[][][] outVertices, int size, double r) {
        try {
            ExpressionParser px = new ExpressionParser(xExpr);
            ExpressionParser py = new ExpressionParser(yExpr);
            ExpressionParser pz = new ExpressionParser(zExpr);

            double step = (r * 2.0) / (size - 1);

            for (int i = 0; i < size; i++) {
                double rawX = -r + i * step;
                for (int j = 0; j < size; j++) {
                    double rawZ = -r + j * step;
                    double rawY = 0.0; // 기본 평면 그리드 기준

                    double nx = px.evaluate(rawX, rawY, rawZ);
                    double ny = py.evaluate(rawX, rawY, rawZ);
                    double nz = pz.evaluate(rawX, rawY, rawZ);

                    if (Double.isNaN(nx) || Double.isInfinite(nx)) nx = rawX;
                    if (Double.isNaN(ny) || Double.isInfinite(ny)) ny = rawY;
                    if (Double.isNaN(nz) || Double.isInfinite(nz)) nz = rawZ;

                    outVertices[i][j][0] = nx;
                    outVertices[i][j][1] = ny;
                    outVertices[i][j][2] = nz;
                }
            }
            return true;
        } catch (Exception e) {
            // 수식 타이핑 도중 문법 오류 시 false 반환 -> 이전 유효 메쉬 유지
            return false;
        }
    }
}
