package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;

/**
 * 제약조건 기반 적응형 레이아웃 팩토리 (AdaptiveContainer)
 * OwO-UI의 Sizing.fill()과 Sizing.content() 충돌로 인한 0px 찌그러짐을 영구 방지하고,
 * 마인크래프트 창 크기(Window Size) 및 GUI 스케일 변경 시 항상 최적의 비율로 동적 스케일링을 보장한다.
 */
public final class AdaptiveContainer {

    private AdaptiveContainer() {}

    /**
     * 화면 크기 비율과 최소/최대 제약 픽셀을 적용한 적응형 2D 카드 컨테이너를 생성한다.
     *
     * @param widthRatio  화면 가로 차지 비율 (0.1 ~ 1.0)
     * @param heightRatio 화면 세로 차지 비율 (0.1 ~ 1.0)
     * @param minW 최소 가로 픽셀
     * @param maxW 최대 가로 픽셀
     * @param minH 최소 세로 픽셀
     * @param maxH 최대 세로 픽셀
     * @return 0px 붕괴가 원천 차단된 FlowLayout 카드
     */
    public static FlowLayout autoCard(double widthRatio, double heightRatio, int minW, int maxW, int minH, int maxH) {
        int screenW = getScreenWidth();
        int screenH = getScreenHeight();

        int targetW = resolveResponsiveWidth(screenW, widthRatio, minW, maxW);
        int targetH = Math.max(minH, Math.min(maxH, (int) Math.round(screenH * heightRatio)));

        // 세로 화면 보호: min 제약이 세로 화면을 넘기면 화면 안으로 강제 축소
        targetH = Math.min(targetH, Math.max(120, screenH - 16));

        return Containers.verticalFlow(Sizing.fixed(targetW), Sizing.fixed(targetH));
    }

    public static FlowLayout fluidCard(int targetW) {
        return Containers.verticalFlow(Sizing.fixed(targetW), Sizing.content());
    }

    /**
     * 가로 너비는 화면 비율에 맞춰 동적 계산되고, 세로는 내용물 크기(content)에 맞추는 유동형 카드.
     * 작은 화면(<=480px)에서는 양끝 잘림을 방지하고 내부 요소를 충분히 표시하기 위해
     * 화면 너비의 최대 90%까지 적응형으로 확장되며, 최소 12px 이상의 안전 여백을 항상 보장한다.
     */
    public static FlowLayout fluidCard(double widthRatio, int minW, int maxW) {
        int screenW = getScreenWidth();
        int targetW = resolveResponsiveWidth(screenW, widthRatio, minW, maxW);
        return fluidCard(targetW);
    }

    /**
     * 화면 너비에 따라 동적으로 최적 비율을 산출하고 양끝 잘림 방지 안전 여백을 적용하는 너비 계산기.
     *
     * - 소형 화면 (<= 480px): 화면의 ~90%를 활용해 내부 텍스트 및 버튼 잘림 방지
     * - 중형 화면 (480px ~ 800px): 90%에서 defaultRatio까지 부드럽게 선형 보간
     * - 대형 화면 (> 800px): defaultRatio 유지 및 maxW 캡 적용으로 안정적인 시각적 비례 유지
     */
    public static int resolveResponsiveWidth(int screenW, double defaultRatio, int minW, int maxW) {
        int safeMargin = 24; // 좌우 각각 최소 12px 안전 여백 보장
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

    public static int resolveResponsiveWidth(double defaultRatio, int minW, int maxW) {
        return resolveResponsiveWidth(getScreenWidth(), defaultRatio, minW, maxW);
    }

    /**
     * 화면 가로 비율 기반 안전 픽셀 너비를 계산한다.
     */
    public static int resolveWidth(double widthRatio, int minW, int maxW) {
        int screenW = getScreenWidth();
        int safeMax = Math.max(20, screenW - 16);
        int targetW = Math.max(minW, Math.min(maxW, (int) Math.round(screenW * widthRatio)));
        return Math.min(targetW, safeMax);
    }

    /**
     * 화면 세로 비율 기반 안전 픽셀 높이를 계산한다.
     */
    public static int resolveHeight(double heightRatio, int minH, int maxH) {
        int screenH = getScreenHeight();
        return Math.max(minH, Math.min(maxH, (int) Math.round(screenH * heightRatio)));
    }

    private static int getScreenWidth() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getWindow() != null) {
            return client.getWindow().getScaledWidth();
        }
        return 854; // 마인크래프트 기본 스케일 가로 폴백
    }

    private static int getScreenHeight() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.getWindow() != null) {
            return client.getWindow().getScaledHeight();
        }
        return 480; // 마인크래프트 기본 스케일 세로 폴백
    }
}
