package dev.buildpali.gui.common;

import dev.buildpali.gui.common.toast.ToastQueue;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the toast queue's capacity limit, expiry after the timeout and fade-out alpha.
 */
class ToastQueueTest {

    @Test
    @DisplayName("토스트 큐에 메시지 추가 및 최대 개수 제한(FIFO 팝)이 올바르게 동작해야 한다")
    void testQueueCapacity() {
        ToastQueue queue = new ToastQueue(3, 3000L);
        queue.push("Msg 1", ToastQueue.Level.INFO);
        queue.push("Msg 2", ToastQueue.Level.SUCCESS);
        queue.push("Msg 3", ToastQueue.Level.WARNING);
        assertEquals(3, queue.size());

        queue.push("Msg 4", ToastQueue.Level.ERROR);
        assertEquals(3, queue.size());

        List<ToastQueue.ToastItem> active = queue.getActiveToasts(System.currentTimeMillis());
        assertEquals(3, active.size());
        assertEquals("Msg 2", active.get(0).message());
        assertEquals("Msg 4", active.get(2).message());
    }

    @Test
    @DisplayName("수명이 지난 토스트는 getActiveToasts 시 자동 만료되어야 한다")
    void testExpiration() {
        ToastQueue queue = new ToastQueue(3, 1000L);
        long now = System.currentTimeMillis();
        queue.push("Expiring Msg", ToastQueue.Level.INFO, 500L);

        assertFalse(queue.getActiveToasts(now + 200L).isEmpty());
        assertTrue(queue.getActiveToasts(now + 600L).isEmpty());
    }

    @Test
    @DisplayName("페이드 인 및 페이드 아웃 투명도 계산이 올바라야 한다")
    void testAlphaCalculation() {
        long now = 10000L;
        ToastQueue.ToastItem item = new ToastQueue.ToastItem(1, "Test", ToastQueue.Level.INFO, now, 3200L);

        // At t=0 -> 0.0 alpha
        assertEquals(0.0f, item.calculateAlpha(now));
        // At t=90 (half of 180ms fade-in) -> 0.5 alpha
        assertEquals(0.5f, item.calculateAlpha(now + 90L), 0.05f);
        // At t=1000 (fully visible) -> 1.0 alpha
        assertEquals(1.0f, item.calculateAlpha(now + 1000L));
        // At t=3000 (remaining 200ms of 400ms fade-out) -> 0.5 alpha
        assertEquals(0.5f, item.calculateAlpha(now + 3000L), 0.05f);
        // At t=3200 (expired) -> 0.0 alpha
        assertEquals(0.0f, item.calculateAlpha(now + 3200L));
    }

    @Test
    void recentKeepsFadedMessagesNewestFirstAndARepeatOnce() {
        ToastQueue queue = new ToastQueue(3, 3000L);
        for (int i = 1; i <= 25; i++) queue.push("Msg " + i, ToastQueue.Level.INFO);
        queue.push("Again", ToastQueue.Level.ERROR);
        ToastQueue.ToastItem last = queue.push("Again", ToastQueue.Level.ERROR);
        queue.clear();
        List<ToastQueue.ToastItem> recent = queue.recent();
        assertEquals(20, recent.size());
        assertEquals(last.id(), recent.get(0).id());
        assertEquals("Msg 25", recent.get(1).message());
        assertEquals("Msg 7", recent.get(19).message());
    }
}
