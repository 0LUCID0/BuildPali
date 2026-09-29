package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.common.layout.ResponsiveLayoutMath;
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
        FlowLayout card = Containers.verticalFlow(Sizing.fixed(1), Sizing.fixed(1));
        Runnable size = () -> {
            int[] wh = autoCardSize(widthRatio, heightRatio, minW, maxW, minH, maxH);
            card.sizing(Sizing.fixed(wh[0]), Sizing.fixed(wh[1]));
        };
        size.run();
        RESIZERS.put(card, size);
        return card;
    }

    /** {@link #autoCard}'s width and height for the current window. */
    private static int[] autoCardSize(double widthRatio, double heightRatio, int minW, int maxW, int minH, int maxH) {
        int screenW = getScreenWidth();
        int screenH = getScreenHeight();

        int targetW = resolveResponsiveWidth(screenW, widthRatio, minW, maxW);
        int targetH = Math.max(minH, Math.min(maxH, (int) Math.round(screenH * heightRatio)));

        // 세로 화면 보호: min 제약이 세로 화면을 넘기면 화면 안으로 강제 축소
        targetH = Math.min(targetH, Math.max(120, screenH - 16));

        return new int[]{targetW, targetH};
    }

    /**
     * Modal backdrops and cards, each with how it sizes itself from the window: they are sized once,
     * when the modal opens, and a window resize keeps the open modal (and what is typed in it), so
     * {@link #relayoutAll()} sizes them again for the new window. Weak keys: a closed modal's
     * components go with it.
     */
    private static final java.util.Map<io.wispforest.owo.ui.core.Component, Runnable> RESIZERS =
        java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** Runs {@code resize} now and again whenever the window changes size, while {@code c} lives. */
    public static <C extends io.wispforest.owo.ui.core.Component> C track(C c, Runnable resize) {
        resize.run();
        RESIZERS.put(c, resize);
        return c;
    }

    /**
     * A modal card whose middle scrolls: its first child (the header) and last (the footer, with the buttons) stay,
     * everything between goes into a scroll area that takes the height they leave. For a card kept to the screen's
     * height whose content can be taller (on a small screen the footer's buttons went off the bottom).
     */
    public static FlowLayout scrollMiddle(FlowLayout card) {
        var kids = new java.util.ArrayList<>(card.children());
        if (kids.size() < 3) return card;
        FlowLayout body = Containers.verticalFlow(Sizing.fill(100), Sizing.content());
        body.gap(card.gap());
        for (var k : kids) card.removeChild(k);
        for (int i = 1; i < kids.size() - 1; i++) body.child(kids.get(i));
        card.child(kids.get(0));
        var scroll = Containers.verticalScroll(Sizing.fill(100), Sizing.expand(), body);
        scroll.scrollbar(io.wispforest.owo.ui.container.ScrollContainer.Scrollbar.vanilla());
        scroll.scrollbarThiccness(4);
        card.child(scroll);
        card.child(kids.get(kids.size() - 1));
        return card;
    }

    /** A full-window modal backdrop (it follows the window's size). */
    public static FlowLayout screenOverlay() {
        FlowLayout overlay = Containers.verticalFlow(Sizing.fixed(getScreenWidth()), Sizing.fixed(getScreenHeight()));
        RESIZERS.put(overlay, () -> overlay.sizing(Sizing.fixed(getScreenWidth()), Sizing.fixed(getScreenHeight())));
        return overlay;
    }

    /** After the window changed size: every open modal's backdrop and card sized for the new window. */
    public static void relayoutAll() {
        java.util.List<Runnable> all;
        synchronized (RESIZERS) {
            all = new java.util.ArrayList<>(RESIZERS.values());
        }
        for (Runnable r : all) r.run();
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
        FlowLayout card = fluidCard(resolveResponsiveWidth(getScreenWidth(), widthRatio, minW, maxW));
        RESIZERS.put(card, () -> card.sizing(Sizing.fixed(resolveResponsiveWidth(getScreenWidth(), widthRatio, minW, maxW)),
            Sizing.content()));
        return card;
    }

    /**
     * 화면 너비에 따라 동적으로 최적 비율을 산출하고 양끝 잘림 방지 안전 여백을 적용하는 너비 계산기.
     *
     * - 소형 화면 (<= 480px): 화면의 ~90%를 활용해 내부 텍스트 및 버튼 잘림 방지
     * - 중형 화면 (480px ~ 800px): 90%에서 defaultRatio까지 부드럽게 선형 보간
     * - 대형 화면 (> 800px): defaultRatio 유지 및 maxW 캡 적용으로 안정적인 시각적 비례 유지
     */
    public static int resolveResponsiveWidth(int screenW, double defaultRatio, int minW, int maxW) {
        return ResponsiveLayoutMath.resolveResponsiveWidth(screenW, defaultRatio, minW, maxW);
    }

    public static int resolveResponsiveWidth(double defaultRatio, int minW, int maxW) {
        return ResponsiveLayoutMath.resolveResponsiveWidth(getScreenWidth(), defaultRatio, minW, maxW);
    }

    /**
     * 고정 너비 요소(버튼, 아이콘, 갭 등)가 포함된 행에서 유동 입력창/컴포넌트가 차지할
     * 안전한 Sizing.fill 백분율(%) 변수를 창 크기 및 컨테이너 유효 너비에 비례하여 동적으로 산출한다.
     *
     * @param containerWidth      부모 컨테이너(또는 카드 내부) 총 유효 너비
     * @param fixedElementsWidth  행에 포함된 모든 고정 너비(아이콘, 버튼, 갭 등)의 합산 픽셀
     * @param minPercent          최소 보장 비율 (예: 40%)
     * @param maxPercent          최대 제한 비율 (예: 85%)
     * @return Sizing.fill에 직접 대입 가능한 정수 백분율
     */
    public static int fillRemainingPercent(int containerWidth, int fixedElementsWidth, int minPercent, int maxPercent) {
        return ResponsiveLayoutMath.fillRemainingPercent(containerWidth, fixedElementsWidth, minPercent, maxPercent);
    }

    /**
     * N개의 위젯(버튼, 칩 등)이 동일 행에서 균등 분할 배치될 때,
     * 위젯 간 간격(gap)으로 인한 오버플로우를 원천 차단하는 개별 위젯 Sizing.fill 백분율(%) 변수를 동적으로 산출한다.
     *
     * @param containerWidth 부모 컨테이너 총 유효 너비
     * @param columnCount    열(위젯) 개수 (예: 2개, 4개 등)
     * @param gapPx          위젯 간 픽셀 간격
     * @return Sizing.fill에 직접 대입 가능한 정수 백분율
     */
    public static int fillColumnsPercent(int containerWidth, int columnCount, int gapPx) {
        return ResponsiveLayoutMath.fillColumnsPercent(containerWidth, columnCount, gapPx);
    }

    /**
     * 특정 비율 가중치(예: 40% vs 60%)로 나뉜 복수 위젯의 경우,
     * 간격(gap)을 제외한 실제 유효 너비에 기반해 정확한 Sizing.fill 백분율(%) 변수를 산출한다.
     *
     * @param containerWidth 부모 컨테이너 총 유효 너비
     * @param weight         해당 위젯의 가중치 비율 (0.0 ~ 1.0)
     * @param totalGapsPx    행 전체의 갭(gap) 합산 픽셀
     * @return Sizing.fill에 직접 대입 가능한 정수 백분율
     */
    public static int fillWeightedPercent(int containerWidth, double weight, int totalGapsPx) {
        if (containerWidth <= totalGapsPx) return (int) Math.round(weight * 100.0);
        int available = containerWidth - totalGapsPx;
        return (int) Math.floor((double) available * weight / containerWidth * 100.0);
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
