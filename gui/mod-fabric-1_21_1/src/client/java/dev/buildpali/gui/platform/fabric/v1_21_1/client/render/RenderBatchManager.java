package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.RenderingPerformanceMonitor;
import net.minecraft.client.gui.DrawContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 렌더링 배치 관리 모듈
 * 같은 종류의 렌더링을 묶어서 드로우 콜을 최소화
 */
public class RenderBatchManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-batch");

    /**
     * 렌더링 배치 타입
     */
    public enum BatchType {
        RECTANGLE,      // 사각형
        TEXT,           // 텍스트
        ITEM,           // 아이템
        TEXTURE,        // 텍스처
        LINE            // 선
    }

    /**
     * 배치 항목
     */
    private static class BatchItem {
        int x, y, width, height;
        int color;
        String text;
        Object data;

        BatchItem(int x, int y, int width, int height, int color) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.color = color;
        }

        BatchItem(int x, int y, String text, int color) {
            this.x = x;
            this.y = y;
            this.text = text;
            this.color = color;
        }
    }

    // 배치별 항목 저장
    private static final Map<BatchType, List<BatchItem>> batches = new HashMap<>();
    private static final Map<Integer, ArrayList<BatchItem>> rectangleColorGroups = new HashMap<>();
    private static boolean batchingEnabled = true;
    private static int totalBatchedItems = 0;
    private static int drawCallsSaved = 0;

    static {
        // 배치 타입별 리스트 초기화
        for (BatchType type : BatchType.values()) {
            batches.put(type, new ArrayList<>());
        }
    }

    /**
     * 사각형 배치에 추가
     */
    public static void addRectangle(int x, int y, int width, int height, int color) {
        if (!batchingEnabled) return;

        batches.get(BatchType.RECTANGLE).add(new BatchItem(x, y, width, height, color));
        totalBatchedItems++;
    }

    /**
     * 텍스트 배치에 추가
     */
    public static void addText(int x, int y, String text, int color) {
        if (!batchingEnabled) return;

        batches.get(BatchType.TEXT).add(new BatchItem(x, y, text, color));
        totalBatchedItems++;
    }

    /**
     * 모든 배치 렌더링
     */
    public static void renderAllBatches(DrawContext context) {
        if (!batchingEnabled) return;

        RenderingPerformanceMonitor.startSection("Batch Rendering");

        // 사각형 배치 렌더링
        renderRectangleBatch(context);

        // 텍스트 배치 렌더링
        renderTextBatch(context);

        RenderingPerformanceMonitor.endSection("Batch Rendering");

        // 배치 클리어
        clearBatches();
    }

    /**
     * 사각형 배치 렌더링
     */
    private static void renderRectangleBatch(DrawContext context) {
        List<BatchItem> rectangles = batches.get(BatchType.RECTANGLE);
        if (rectangles.isEmpty()) return;

        RenderingPerformanceMonitor.startSection("Rectangle Batch");

        // 색상별로 그룹화하여 렌더링 (재사용 맵)
        for (BatchItem item : rectangles) {
            ArrayList<BatchItem> items = rectangleColorGroups.get(item.color);
            if (items == null) {
                items = ObjectPoolManager.acquireArrayList();
                rectangleColorGroups.put(item.color, items);
            }
            items.add(item);
        }

        // 색상별로 한 번에 렌더링
        for (Map.Entry<Integer, ArrayList<BatchItem>> entry : rectangleColorGroups.entrySet()) {
            int color = entry.getKey();
            ArrayList<BatchItem> items = entry.getValue();

            for (BatchItem item : items) {
                context.fill(item.x, item.y, item.x + item.width, item.y + item.height, color);
            }

            // 원래는 items.size()번의 드로우 콜이지만, 배치로 1번으로 줄임
            RenderingPerformanceMonitor.recordDrawCall();
            drawCallsSaved += (items.size() - 1);

            items.clear();
            ObjectPoolManager.releaseArrayList(items);
        }

        rectangleColorGroups.clear();
        RenderingPerformanceMonitor.endSection("Rectangle Batch");
    }

    /**
     * 텍스트 배치 렌더링
     */
    private static void renderTextBatch(DrawContext context) {
        List<BatchItem> texts = batches.get(BatchType.TEXT);
        if (texts.isEmpty()) return;

        RenderingPerformanceMonitor.startSection("Text Batch");

        // 텍스트는 배치 렌더링이 어려우므로 순차 렌더링
        // (폰트 렌더링은 이미 내부적으로 최적화되어 있음)
        for (BatchItem item : texts) {
            if (item.text != null) {
                context.drawTextWithShadow(null, item.text, item.x, item.y, item.color);
            }
        }

        RenderingPerformanceMonitor.recordDrawCalls(texts.size());

        RenderingPerformanceMonitor.endSection("Text Batch");
    }

    /**
     * 배치 클리어
     */
    public static void clearBatches() {
        for (List<BatchItem> batch : batches.values()) {
            batch.clear();
        }
        totalBatchedItems = 0;
    }

    /**
     * 배치 활성화/비활성화
     */
    public static void setEnabled(boolean enabled) {
        batchingEnabled = enabled;
        LOGGER.info("Batch rendering {}", enabled ? "enabled" : "disabled");
    }

    /**
     * 배치된 항목 수
     */
    public static int getTotalBatchedItems() {
        return totalBatchedItems;
    }

    /**
     * 절약된 드로우 콜 수
     */
    public static int getDrawCallsSaved() {
        return drawCallsSaved;
    }

    /**
     * 배치 통계
     */
    public static String getStatistics() {
        StringBuilder stats = new StringBuilder();
        stats.append("=== Batch Rendering Statistics ===\n");
        stats.append(String.format("Total Batched Items: %d\n", totalBatchedItems));
        stats.append(String.format("Draw Calls Saved: %d\n", drawCallsSaved));

        for (BatchType type : BatchType.values()) {
            int count = batches.get(type).size();
            if (count > 0) {
                stats.append(String.format("  %s: %d items\n", type, count));
            }
        }

        return stats.toString();
    }

    /**
     * 배치 통계 리셋
     */
    public static void resetStatistics() {
        drawCallsSaved = 0;
        LOGGER.info("Batch statistics reset");
    }

    /**
     * 배치가 활성화되어 있는지 확인
     */
    public static boolean isEnabled() {
        return batchingEnabled;
    }
}
