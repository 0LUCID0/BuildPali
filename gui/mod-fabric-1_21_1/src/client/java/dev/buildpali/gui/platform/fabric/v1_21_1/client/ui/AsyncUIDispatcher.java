package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.client.MinecraftClient;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * ⚡ 비동기 스레드 안전 UI 디스패처 (AsyncUIDispatcher)
 * AI 파이프라인, 스키매틱 백그라운드 IO, 비동기 스레드에서 발생하는 UI 변경 요청을
 * 마인크래프트 Render Thread로 안전하게 배칭 전송하여 ConcurrentModificationException 및 크래시를 원천 차단한다.
 */
public final class AsyncUIDispatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger(AsyncUIDispatcher.class);
    private static final Queue<Runnable> UI_TASK_QUEUE = new ConcurrentLinkedQueue<>();

    private AsyncUIDispatcher() {}

    /**
     * 작업을 렌더 스레드에서 안전하게 실행하도록 디스패치한다.
     * 이미 렌더 스레드인 경우 즉시 실행, 비동기 스레드인 경우 큐에 적재.
     */
    public static void runOnRenderThread(Runnable task) {
        if (task == null) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.isOnThread()) {
            try {
                task.run();
            } catch (Throwable t) {
                LOGGER.error("Failed to execute async UI task on render thread", t);
            }
        } else {
            UI_TASK_QUEUE.offer(task);
        }
    }

    /**
     * 클라이언트 틱마다 큐에 누적된 UI 작업을 일괄 처리한다.
     */
    public static void drainQueue() {
        Runnable task;
        int processed = 0;
        // 한 프레임에 최대 64개 작업 처리로 프레임 드랍 방어
        while ((task = UI_TASK_QUEUE.poll()) != null && processed < 64) {
            try {
                task.run();
            } catch (Throwable t) {
                LOGGER.error("Failed to drain async UI task", t);
            }
            processed++;
        }
    }

    /**
     * 비동기 스레드에서 안전하게 토스트 알림을 띄운다.
     */
    public static void postToast(String message, boolean isError) {
        runOnRenderThread(() -> {
            EditorState.get().showToast(message, isError);
        });
    }
}
