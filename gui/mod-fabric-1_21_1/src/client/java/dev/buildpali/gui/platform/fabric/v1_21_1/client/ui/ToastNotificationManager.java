package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.common.toast.ToastQueue;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.ViewportBounds;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 큐 기반 고성능 토스트 알림 관리자 (Toast Notification Manager).
 * <p>Axiom / VS Code 스타일의 스택형 비동기 알림 시스템으로,
 * 비동기 작업(AI, I/O, NBT 검증, 월드 에디트) 시 메시지 유실 없이
 * 순차/스택 형태로 화면에 부드러운 애니메이션과 함께 렌더링합니다.</p>
 * <p>공통 플랫폼 비종속 큐 로직은 {@link ToastQueue}에 전담/위임합니다.</p>
 */
public final class ToastNotificationManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-toast");
    private static final ToastNotificationManager INSTANCE = new ToastNotificationManager();

    public static final long DEFAULT_DURATION_MS = ToastQueue.DEFAULT_DURATION_MS;
    public static final int MAX_CONCURRENT_TOASTS = ToastQueue.DEFAULT_MAX_CONCURRENT;

    public enum ToastType {
        INFO(ToastQueue.Level.INFO),
        SUCCESS(ToastQueue.Level.SUCCESS),
        WARNING(ToastQueue.Level.WARNING),
        ERROR(ToastQueue.Level.ERROR);

        private final ToastQueue.Level level;

        ToastType(ToastQueue.Level level) {
            this.level = level;
        }

        public ToastQueue.Level toLevel() {
            return level;
        }

        public static ToastType fromLevel(ToastQueue.Level level) {
            if (level == null) return INFO;
            return switch (level) {
                case SUCCESS -> SUCCESS;
                case WARNING -> WARNING;
                case ERROR -> ERROR;
                default -> INFO;
            };
        }

        public static ToastType fromString(String str) {
            if (str == null) return INFO;
            return switch (str.toLowerCase(Locale.ROOT)) {
                case "success" -> SUCCESS;
                case "warning", "warn" -> WARNING;
                case "error", "danger" -> ERROR;
                default -> INFO;
            };
        }
    }

    public record ToastItem(
        long id,
        String message,
        ToastType type,
        long createdAt,
        long durationMs
    ) {
        public static ToastItem from(ToastQueue.ToastItem item) {
            return new ToastItem(
                item.id(),
                item.message(),
                ToastType.fromLevel(item.level()),
                item.createdAt(),
                item.durationMs()
            );
        }

        public boolean isExpired(long now) {
            return now - createdAt >= durationMs;
        }

        public float getAlpha(long now) {
            long elapsed = now - createdAt;
            if (elapsed < 0 || elapsed > durationMs) return 0.0f;
            if (elapsed < 180) {
                return Math.min(1.0f, elapsed / 180f); // 페이드 인
            }
            long remaining = durationMs - elapsed;
            if (remaining < 250) {
                return Math.max(0.0f, remaining / 250f); // 페이드 아웃
            }
            return 1.0f;
        }
    }

    private final ToastQueue queue = new ToastQueue(MAX_CONCURRENT_TOASTS, DEFAULT_DURATION_MS);

    private ToastNotificationManager() {}

    public static ToastNotificationManager getInstance() {
        return INSTANCE;
    }

    public ToastQueue getToastQueue() {
        return queue;
    }

    public void showToast(String message) {
        showToast(message, ToastType.INFO, DEFAULT_DURATION_MS);
    }

    public void showToast(String message, String typeStr) {
        showToast(message, ToastType.fromString(typeStr), DEFAULT_DURATION_MS);
    }

    public void showToast(String message, ToastType type) {
        showToast(message, type, DEFAULT_DURATION_MS);
    }

    private String lastMessage = "";
    private ToastType lastType = ToastType.INFO;
    private long lastPushAtMs = 0L;

    public void showToast(String message, ToastType type, long durationMs) {
        if (message == null || message.trim().isEmpty()) return;
        String trimmed = message.trim();
        ToastType resolvedType = type != null ? type : ToastType.INFO;
        long now = System.currentTimeMillis();
        if (trimmed.equals(lastMessage) && resolvedType == lastType && now - lastPushAtMs < 600L) {
            return;
        }
        lastMessage = trimmed;
        lastType = resolvedType;
        lastPushAtMs = now;
        ToastQueue.ToastItem item = queue.push(trimmed, resolvedType.toLevel(), durationMs);
        LOGGER.debug("Toast queued [#{}] [{}] {}", item.id(), resolvedType, item.message());
    }

    public void clear() {
        queue.clear();
        lastMessage = "";
        lastPushAtMs = 0L;
    }

    public int getActiveToastCount() {
        return queue.size();
    }

    public List<ToastItem> getSnapshot() {
        long now = System.currentTimeMillis();
        return queue.getActiveToasts(now).stream().map(ToastItem::from).toList();
    }

    /**
     * 메인 화면 오버레이에서 활성 토스트 목록을 렌더링합니다.
     */
    public void render(DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight) {
        render(context, textRenderer, screenWidth, screenHeight, null);
    }

    /**
     * 해상도/뷰포트 크기에 맞춘 일관된 토스트 카드 레이아웃 규격.
     * 스택 내 모든 토스트가 동일한 폭을 공유해 크기가 제각각이지 않도록 보장하며,
     * 소형 해상도에서는 축소 배율과 최대 표시 개수를 줄여 화면 점유 비율을 억제한다.
     */
    public record ToastLayout(int cardWidth, float scale, int maxVisible, int margin, int gap) {}

    public static ToastLayout computeLayout(int availW, int availH) {
        int safeW = Math.max(120, availW);
        int safeH = Math.max(120, availH);
        boolean compact = safeW < 340 || safeH < 280;
        float scale = compact ? 0.82f : 1.0f;
        int margin = compact ? 6 : 10;
        int gap = compact ? 3 : 5;
        int maxVisible = safeH < 260 ? 2 : MAX_CONCURRENT_TOASTS;

        // 화면상 실제 점유 폭을 가용 영역의 최대 ~36% (최대 220px, 최소 110px)로 고정해 일관성 유지
        int targetScreenW = Math.min(220, Math.max(110, Math.round(safeW * 0.36f)));
        targetScreenW = Math.min(targetScreenW, Math.max(96, safeW - margin * 2));
        int cardWidth = Math.max(116, Math.round(targetScreenW / scale));
        return new ToastLayout(cardWidth, scale, maxVisible, margin, gap);
    }

    /**
     * 메인 화면에서 토스트 알림을 렌더링합니다.
     * <p>스택 내 모든 토스트는 동일한 고정 폭을 사용하며, 3D 뷰포트 우측 상단에 배치됩니다.
     * 소형 해상도에서는 비율을 축소하고 표시 개수를 제한해 시야를 가리지 않도록 합니다.</p>
     */
    public void render(DrawContext context, TextRenderer textRenderer, int screenWidth, int screenHeight, ViewportBounds viewport) {
        long now = System.currentTimeMillis();
        List<ToastQueue.ToastItem> active = queue.getActiveToasts(now);
        if (active.isEmpty()) return;

        boolean hasViewport = viewport != null && viewport.width >= 120;
        int availW = hasViewport ? viewport.width : screenWidth;
        int availH = hasViewport ? viewport.height : Math.max(120, screenHeight - 52);
        int areaRight = hasViewport ? (viewport.x + viewport.width) : screenWidth;
        int baseTop = hasViewport ? viewport.y : 32;
        int areaBottom = baseTop + availH;

        ToastLayout layout = computeLayout(availW, availH);
        int width = layout.cardWidth();
        float scale = layout.scale();
        int margin = layout.margin();
        int curY = baseTop + margin;

        // 최신 토스트 우선으로 최대 maxVisible개만 표시
        int startIdx = Math.max(0, active.size() - layout.maxVisible());
        for (int idx = startIdx; idx < active.size(); idx++) {
            ToastQueue.ToastItem toast = active.get(idx);
            float alpha = toast.calculateAlpha(now);
            if (alpha <= 0.01f) continue;

            String msg = toast.message();
            int maxTextW = Math.max(72, width - 30);
            List<OrderedText> lines = textRenderer != null
                ? textRenderer.wrapLines(Text.literal(msg), maxTextW)
                : List.of();
            int lineH = 10;
            int height = Math.max(22, Math.max(1, lines.size()) * lineH + 10);
            int scaledW = Math.round(width * scale);
            int scaledH = Math.round(height * scale);

            if (curY + scaledH > areaBottom - margin) break;

            int screenX = areaRight - scaledW - margin;
            int screenY = curY;

            int bgAlphaInt = (int) (alpha * 238);
            int bgColor = (bgAlphaInt << 24) | (EditorStyle.get(EditorStyle.Token.POPUP_BG) & 0x00FFFFFF);

            ToastType toastType = ToastType.fromLevel(toast.level());
            int accentRgb = switch (toastType) {
                case SUCCESS -> EditorFixedColors.Semantic.SUCCESS_HOVER;
                case WARNING -> EditorFixedColors.Semantic.WARNING_TEXT;
                case ERROR -> EditorFixedColors.Semantic.DANGER_TEXT;
                default -> EditorStyle.get(EditorStyle.Token.ACCENT);
            };
            int borderColor = ((int) (alpha * 255) << 24) | (accentRgb & 0x00FFFFFF);
            int outlineColor = ((int) (alpha * 180) << 24) | (EditorStyle.get(EditorStyle.Token.BORDER) & 0x00FFFFFF);
            int textColor = ((int) (alpha * 255) << 24) | (EditorStyle.get(EditorStyle.Token.TEXT) & 0x00FFFFFF);

            var matrices = context.getMatrices();
            matrices.push();
            matrices.translate(screenX, screenY, 0);
            if (scale != 1.0f) {
                matrices.scale(scale, scale, 1.0f);
            }

            // 배경 및 외곽선
            context.fill(-1, -1, width + 1, height + 1, outlineColor);
            context.fill(0, 0, width, height, bgColor);

            // 좌측 액센트 바 (3px)
            context.fill(0, 0, 3, height, borderColor);

            // 상태 아이콘 + 줄바꿈 메시지 (말줄임표 없이 전체 표시)
            var icon = switch (toastType) {
                case SUCCESS -> GuiIconResources.CHECK;
                case WARNING -> GuiIconResources.WARNING;
                case ERROR -> GuiIconResources.CLOSE;
                default -> GuiIconResources.INFO;
            };
            GuiIconResources.draw(context, icon, 5, (height - 16) / 2, borderColor);
            if (textRenderer != null) {
                int totalTextH = lines.size() * lineH - 2;
                int textY = (height - totalTextH) / 2;
                for (int li = 0; li < lines.size(); li++) {
                    context.drawTextWithShadow(textRenderer, lines.get(li), 22, textY + li * lineH, textColor);
                }
            }

            matrices.pop();

            curY += scaledH + layout.gap();
        }
    }
}
