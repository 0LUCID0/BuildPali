package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ToastNotificationManager Queue & Lifecycle Tests")
class ToastNotificationManagerTest {

    private ToastNotificationManager manager;

    @BeforeEach
    void setUp() {
        manager = ToastNotificationManager.getInstance();
        manager.clear();
    }

    @Test
    @DisplayName("showToast: 단일 및 다중 토스트 큐잉 검증")
    void testQueueingToasts() {
        assertEquals(0, manager.getActiveToastCount());

        manager.showToast("작업이 성공적으로 완료되었습니다.", ToastNotificationManager.ToastType.SUCCESS);
        assertEquals(1, manager.getActiveToastCount());

        var snapshot = manager.getSnapshot();
        assertEquals(1, snapshot.size());
        assertEquals("작업이 성공적으로 완료되었습니다.", snapshot.get(0).message());
        assertEquals(ToastNotificationManager.ToastType.SUCCESS, snapshot.get(0).type());
    }

    @Test
    @DisplayName("showToast: 최대 개수(3개) 초과 시 오래된 알림 자동 제거 검증")
    void testMaxConcurrentToasts() {
        manager.showToast("알림 1", ToastNotificationManager.ToastType.INFO);
        manager.showToast("알림 2", ToastNotificationManager.ToastType.WARNING);
        manager.showToast("알림 3", ToastNotificationManager.ToastType.ERROR);
        manager.showToast("알림 4", ToastNotificationManager.ToastType.SUCCESS);

        assertEquals(3, manager.getActiveToastCount());
        var snapshot = manager.getSnapshot();
        assertEquals("알림 2", snapshot.get(0).message());
        assertEquals("알림 3", snapshot.get(1).message());
        assertEquals("알림 4", snapshot.get(2).message());
    }

    @Test
    @DisplayName("ToastItem: 만료 및 페이드인/아웃 알파 보간 계산 검증")
    void testToastLifecycleAndAlpha() {
        long baseTime = 1000000L;
        ToastNotificationManager.ToastItem item = new ToastNotificationManager.ToastItem(
            1L, "테스트", ToastNotificationManager.ToastType.INFO, baseTime, 3000L
        );

        assertFalse(item.isExpired(baseTime + 1000L));
        assertTrue(item.isExpired(baseTime + 3001L));

        // 페이드 인 구간 (0~180ms)
        assertTrue(item.getAlpha(baseTime + 90L) > 0.0f);
        assertTrue(item.getAlpha(baseTime + 90L) < 1.0f);

        // 완전 표시 구간 (180ms ~ 2750ms)
        assertEquals(1.0f, item.getAlpha(baseTime + 1000L));

        // 페이드 아웃 구간 (2750ms ~ 3000ms)
        assertTrue(item.getAlpha(baseTime + 2900L) < 1.0f);
    }
}
