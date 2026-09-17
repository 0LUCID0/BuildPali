package dev.buildpali.gui.common.layout;

/**
 * 플랫폼 비종속 반응형 레이아웃 연산 유틸리티 (Responsive Layout Math).
 * <p>화면 해상도(Window Scaled Width/Height)에 기반하여
 * 모달 카드, 패널 분할, 위젯 간격 및 비율을 순수 함수형으로 계산합니다.</p>
 */
public final class ResponsiveLayoutMath {

    private ResponsiveLayoutMath() {}

    /**
     * 화면 너비(screenW)에 따라 동적으로 최적 비율을 보간하고 양끝 안전 여백을 보장하는 카드 너비를 계산합니다.
     *
     * @param screenW      화면 가로 해상도 (픽셀)
     * @param defaultRatio 기본 차지 비율 (예: 0.38)
     * @param minW         최소 보장 너비
     * @param maxW         최대 허용 너비
     * @return 화면을 벗어나지 않는 안전한 카드 너비 (픽셀)
     */
    public static int resolveResponsiveWidth(int screenW, double defaultRatio, int minW, int maxW) {
        int safeMargin = 24; // 좌우 12px 안전 여백
        int safeMax = Math.max(160, screenW - safeMargin);

        double effectiveRatio = defaultRatio;
        if (screenW <= 480) {
            effectiveRatio = Math.max(defaultRatio, 0.90);
        } else if (screenW <= 800) {
            double t = (screenW - 480.0) / (800.0 - 480.0);
            effectiveRatio = Math.max(defaultRatio, 0.90 - t * (0.90 - defaultRatio));
        }

        int targetW = (int) Math.round(screenW * effectiveRatio);
        targetW = Math.max(Math.min(minW, safeMax), Math.min(maxW, targetW));
        return Math.min(targetW, safeMax);
    }

    /**
     * 고정 너비 요소(버튼, 아이콘, 갭 등)가 포함된 행에서 유동 컴포넌트가 차지할 안전한 백분율(%)을 산출합니다.
     */
    public static int fillRemainingPercent(int containerWidth, int fixedElementsWidth, int minPercent, int maxPercent) {
        if (containerWidth <= fixedElementsWidth) return minPercent;
        int remaining = containerWidth - fixedElementsWidth;
        int percent = (int) Math.floor((double) remaining / containerWidth * 100.0);
        return Math.max(minPercent, Math.min(maxPercent, percent));
    }

    /**
     * N개의 위젯이 동일 행에서 균등 분할 배치될 때, 위젯 간 간격(gap)을 고려한 개별 위젯 백분율(%)을 산출합니다.
     */
    public static int fillColumnsPercent(int containerWidth, int columnCount, int gapPx) {
        if (columnCount <= 0 || containerWidth <= 0) return 100;
        int totalGaps = (columnCount - 1) * gapPx;
        int available = Math.max(0, containerWidth - totalGaps);
        int percent = (int) Math.floor((double) available / columnCount / containerWidth * 100.0);
        return Math.max(1, Math.min(100 / columnCount, percent));
    }

    /**
     * 특정 비율 가중치(예: 0.4 vs 0.6)로 분할 배치될 때, 간격을 제외한 실제 유효 백분율(%)을 산출합니다.
     */
    public static int fillWeightedPercent(int containerWidth, double weight, int gapPx) {
        if (containerWidth <= gapPx || weight <= 0.0) return 0;
        int effectiveW = containerWidth - gapPx;
        int allocatedW = (int) Math.floor(effectiveW * weight);
        return Math.max(1, Math.min(99, (int) Math.floor((double) allocatedW / containerWidth * 100.0)));
    }
}
