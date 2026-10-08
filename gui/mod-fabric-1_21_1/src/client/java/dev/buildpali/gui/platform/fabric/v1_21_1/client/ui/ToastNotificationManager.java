package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.common.toast.ToastQueue;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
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

    public void showToast(String message, ToastType type, long durationMs) {
        if (message == null || message.trim().isEmpty()) return;
        ToastType resolvedType = type != null ? type : ToastType.INFO;
        ToastQueue.ToastItem item = queue.push(message.trim(), resolvedType.toLevel(), durationMs);
        LOGGER.debug("Toast queued [#{}] [{}] {}", item.id(), resolvedType, item.message());
    }

    public void clear() {
        queue.clear();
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
        long now = System.currentTimeMillis();
        List<ToastQueue.ToastItem> active = queue.getActiveToasts(now);
        if (active.isEmpty()) return;

        int width = 210;
        int height = 36;
        int marginX = 16;
        int marginY = 32; // 하단 상태바 바로 위

        int index = 0;
        for (ToastQueue.ToastItem toast : active) {
            float alpha = toast.calculateAlpha(now);
            if (alpha <= 0.01f) continue;

            int x = screenWidth - width - marginX;
            int y = screenHeight - marginY - ((index + 1) * (height + 6));

            int bgAlphaInt = (int) (alpha * 240);
            int bgColor = (bgAlphaInt << 24) | (UIThemeManager.getColor("surface") & 0x00FFFFFF);

            ToastType toastType = ToastType.fromLevel(toast.level());
            int accentRgb = switch (toastType) {
                case SUCCESS -> UIThemeManager.getColor("success");
                case WARNING -> UIThemeManager.getColor("warning");
                case ERROR -> UIThemeManager.getColor("danger");
                default -> UIThemeManager.getColor("info");
            };
            int borderColor = ((int) (alpha * 255) << 24) | (accentRgb & 0x00FFFFFF);
            int outlineColor = ((int) (alpha * 120) << 24) | (UIThemeManager.getColor("border") & 0x00FFFFFF);
            int textColor = ((int) (alpha * 255) << 24) | 0x00FFFFFF;

            // 배경 및 아웃라인
            context.fill(x - 1, y - 1, x + width + 1, y + height + 1, outlineColor);
            context.fill(x, y, x + width, y + height, bgColor);

            // 좌측 액센트 바 (4px)
            context.fill(x, y, x + 4, y + height, borderColor);

            // 상태 아이콘
            String icon = switch (toastType) {
                case SUCCESS -> "✔";
                case WARNING -> "⚠";
                case ERROR -> "×";
                default -> "ℹ";
            };
            if (textRenderer != null) {
                context.drawTextWithShadow(textRenderer, icon, x + 10, y + (height - 8) / 2, borderColor);

                // 말줄임표 처리 (24자 초과 시)
                String msg = toast.message();
                if (textRenderer.getWidth(msg) > width - 36) {
                    msg = textRenderer.trimToWidth(msg, width - 46) + "…";
                }
                context.drawTextWithShadow(textRenderer, msg, x + 24, y + (height - 8) / 2, textColor);
            }

            index++;
        }
    }
}
