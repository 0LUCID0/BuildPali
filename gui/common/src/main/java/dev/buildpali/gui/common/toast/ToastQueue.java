package dev.buildpali.gui.common.toast;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 플랫폼 비종속 토스트 알림 큐 (Toast Queue).
 * <p>스택형 토스트 알림의 생명주기(타임아웃, 투명도 보간, 최대 표시 수 제한)를
 * 렌더링 프레임워크(Minecraft DrawContext)와 완전히 분리하여 관리합니다.</p>
 */
public final class ToastQueue {

    public static final long DEFAULT_DURATION_MS = 3200L;
    public static final int DEFAULT_MAX_CONCURRENT = 3;

    public enum Level {
        INFO, SUCCESS, WARNING, ERROR
    }

    public record ToastItem(
            long id,
            String message,
            Level level,
            long createdAt,
            long durationMs
    ) {
        public boolean isExpired(long now) {
            return (now - createdAt) >= durationMs;
        }

        public float calculateAlpha(long now) {
            long elapsed = now - createdAt;
            if (elapsed < 0 || elapsed > durationMs) return 0.0f;

            // 180ms fade-in
            if (elapsed < 180) {
                return Math.min(1.0f, elapsed / 180.0f);
            }
            // 400ms fade-out
            long remaining = durationMs - elapsed;
            if (remaining < 400) {
                return Math.max(0.0f, remaining / 400.0f);
            }
            return 1.0f;
        }
    }

    /** How many messages stay readable after they have faded. */
    static final int RECENT = 20;

    private final ConcurrentLinkedDeque<ToastItem> queue = new ConcurrentLinkedDeque<>();
    private final ConcurrentLinkedDeque<ToastItem> recent = new ConcurrentLinkedDeque<>();
    private final AtomicLong idGen = new AtomicLong(0);
    private final int maxConcurrent;
    private final long defaultDurationMs;

    public ToastQueue() {
        this(DEFAULT_MAX_CONCURRENT, DEFAULT_DURATION_MS);
    }

    public ToastQueue(int maxConcurrent, long defaultDurationMs) {
        this.maxConcurrent = Math.max(1, maxConcurrent);
        this.defaultDurationMs = Math.max(500L, defaultDurationMs);
    }

    public ToastItem push(String message, Level level) {
        return push(message, level, defaultDurationMs);
    }

    public ToastItem push(String message, Level level, long durationMs) {
        long id = idGen.incrementAndGet();
        long now = System.currentTimeMillis();
        ToastItem item = new ToastItem(id, message, level != null ? level : Level.INFO, now, durationMs);
        queue.addLast(item);
        ToastItem before = recent.peekFirst();
        if (before != null && before.message().equals(message) && before.level() == item.level()) recent.pollFirst();
        recent.addFirst(item);
        while (recent.size() > RECENT) recent.pollLast();

        while (queue.size() > maxConcurrent) {
            queue.pollFirst();
        }
        return item;
    }

    /** The last messages, the newest first; one that came several times in a row is there once. */
    public List<ToastItem> recent() {
        return new ArrayList<>(recent);
    }

    public List<ToastItem> getActiveToasts(long now) {
        queue.removeIf(item -> item.isExpired(now));
        return new ArrayList<>(queue);
    }

    public void clear() {
        queue.clear();
    }

    public int size() {
        return queue.size();
    }
}
