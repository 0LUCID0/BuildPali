package dev.buildpali.gui.platform.fabric.v1_21_1.client.performance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Locale;

/**
 * 이벤트 배칭 시스템
 *
 * 짧은 시간 내 발생하는 이벤트를 그룹화하여 배치 처리함으로써
 * 불필요한 처리를 줄이고 성능을 개선합니다.
 */
public class EventBatcher {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-event-batcher");

    // 배치 간격 (16ms = 1 프레임 @ 60 FPS)
    private static final long BATCH_INTERVAL_MS = 16;

    // 이벤트 큐 (스레드 안전)
    private static final Queue<BatchedEvent> pendingEvents = new ConcurrentLinkedQueue<>();

    // 마지막 배치 처리 시간
    private static long lastBatchTime = 0;

    // 통계
    private static int totalEvents = 0;
    private static int batchedEvents = 0;
    private static int deduplicatedEvents = 0;

    /**
     * 이벤트 우선순위
     */
    public enum Priority {
        CRITICAL,  // 즉시 처리 (사용자 입력)
        HIGH,      // 다음 프레임 (UI 업데이트)
        NORMAL,    // 배치 처리 (일반 작업)
        LOW        // 백그라운드 (캐시, 정리)
    }

    /**
     * 배치 이벤트
     */
    public static class BatchedEvent {
        public final String type;
        public final Priority priority;
        public final Runnable handler;
        public final long timestamp;
        public final Object key;  // 중복 제거용

        public BatchedEvent(String type, Priority priority, Runnable handler, Object key) {
            this.type = type;
            this.priority = priority;
            this.handler = handler;
            this.timestamp = System.currentTimeMillis();
            this.key = key;
        }
    }

    /**
     * 이벤트 추가
     */
    public static void addEvent(String type, Priority priority, Runnable handler) {
        addEvent(type, priority, handler, null);
    }

    /**
     * 이벤트 추가 (중복 제거 키 포함)
     */
    public static void addEvent(String type, Priority priority, Runnable handler, Object dedupeKey) {
        totalEvents++;

        // CRITICAL 이벤트는 즉시 처리
        if (priority == Priority.CRITICAL) {
            handler.run();
            return;
        }

        // 중복 제거
        if (dedupeKey != null) {
            // 같은 키를 가진 이벤트가 이미 큐에 있으면 제거
            pendingEvents.removeIf(e ->
                Objects.equals(e.key, dedupeKey) && e.type.equals(type)
            );
            deduplicatedEvents++;
        }

        pendingEvents.offer(new BatchedEvent(type, priority, handler, dedupeKey));
        batchedEvents++;
    }

    /**
     * 배치 처리 (매 프레임 호출)
     */
    public static void processBatch() {
        long now = System.currentTimeMillis();

        // 배치 간격이 지나지 않았으면 대기
        if (now - lastBatchTime < BATCH_INTERVAL_MS) {
            return;
        }

        lastBatchTime = now;

        if (pendingEvents.isEmpty()) {
            return;
        }

        // 이벤트를 우선순위별로 정렬
        List<BatchedEvent> events = new ArrayList<>(pendingEvents);
        pendingEvents.clear();

        events.sort((a, b) -> {
            // 우선순위 비교
            int priorityCompare = a.priority.compareTo(b.priority);
            if (priorityCompare != 0) {
                return priorityCompare;
            }
            // 같은 우선순위면 시간순
            return Long.compare(a.timestamp, b.timestamp);
        });

        // 배치 처리
        int processed = 0;
        for (BatchedEvent event : events) {
            try {
                event.handler.run();
                processed++;
            } catch (Exception e) {
                LOGGER.error("Error processing batched event: {}", event.type, e);
            }
        }

        if (processed > 0) {
            LOGGER.debug("Processed {} batched events", processed);
        }
    }

    /**
     * HIGH 우선순위 이벤트 즉시 처리
     */
    public static void processHighPriority() {
        List<BatchedEvent> highPriorityEvents = new ArrayList<>();

        Iterator<BatchedEvent> iterator = pendingEvents.iterator();
        while (iterator.hasNext()) {
            BatchedEvent event = iterator.next();
            if (event.priority == Priority.HIGH) {
                highPriorityEvents.add(event);
                iterator.remove();
            }
        }

        for (BatchedEvent event : highPriorityEvents) {
            try {
                event.handler.run();
            } catch (Exception e) {
                LOGGER.error("Error processing high priority event: {}", event.type, e);
            }
        }
    }

    /**
     * 큐 크기
     */
    public static int getQueueSize() {
        return pendingEvents.size();
    }

    /**
     * 통계 리셋
     */
    public static void resetStatistics() {
        totalEvents = 0;
        batchedEvents = 0;
        deduplicatedEvents = 0;
    }

    /**
     * 배칭 효율성 (%)
     */
    public static float getBatchingEfficiency() {
        if (totalEvents == 0) return 0;
        return (float) deduplicatedEvents / totalEvents * 100;
    }

    /**
     * 통계 로깅
     */
    public static void logStatistics() {
        LOGGER.info("=== Event Batcher Statistics ===");
        LOGGER.info("Total events: {}", totalEvents);
        LOGGER.info("Batched events: {}", batchedEvents);
        LOGGER.info("Deduplicated: {}", deduplicatedEvents);
        LOGGER.info(String.format(Locale.ROOT, "Efficiency: %.1f%%", getBatchingEfficiency()));
        LOGGER.info("Queue size: {}", getQueueSize());
    }

    /**
     * 큐 클리어
     */
    public static void clear() {
        pendingEvents.clear();
    }
}

