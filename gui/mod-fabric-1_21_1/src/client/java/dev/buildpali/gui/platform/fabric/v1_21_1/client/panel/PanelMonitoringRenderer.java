package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.EventBatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.InputLatencyMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.MemoryProfiler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.RenderingPerformanceMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RenderCacheManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * Handles rendering the performance monitoring overlay inside dockable panels.
 */
@Environment(EnvType.CLIENT)
public final class PanelMonitoringRenderer {
    private static long lastMonitoringUpdateTime = 0;
    private static final long MONITORING_UPDATE_INTERVAL = 200;

    private PanelMonitoringRenderer() {}

    public static void renderMonitoringContent(DrawContext context, DockablePanel panel, PanelScrollManager scrollManager, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.MONITORING_CONTENT_HEIGHT, scrollManager.monitoringScrollY);
        int contentX = panel.x - scrollManager.monitoringScrollX;

        renderMonitoringPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.MONITORING_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.MONITORING_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.monitoringScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.monitoringScrollX, maxScrollX);
    }

    private static void renderMonitoringPanel(DrawContext context, int x, int y, TextRenderer textRenderer) {
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastMonitoringUpdateTime < MONITORING_UPDATE_INTERVAL) {
            renderMonitoringCached(context, x, y, textRenderer);
            return;
        }
        lastMonitoringUpdateTime = currentTime;

        int lineHeight = 12;
        int cursorY = y + 4;
        int textColor = UIThemeManager.getColor("text_primary");

        String fps = String.format("FPS: %.1f (Avg: %.1f)",
            RenderingPerformanceMonitor.getCurrentFPS(),
            RenderingPerformanceMonitor.getAverageFPS());
        context.drawTextWithShadow(textRenderer, fps, x, cursorY, textColor);
        cursorY += lineHeight;

        String frame = String.format("Frame: %.2fms", RenderingPerformanceMonitor.getFrameTimeMs());
        context.drawTextWithShadow(textRenderer, frame, x, cursorY, textColor);
        cursorY += lineHeight;

        String drawCalls = "Draw Calls: " + RenderingPerformanceMonitor.getDrawCallsThisFrame();
        context.drawTextWithShadow(textRenderer, drawCalls, x, cursorY, textColor);
        cursorY += lineHeight;

        String grade = RenderingPerformanceMonitor.getPerformanceGrade();
        context.drawTextWithShadow(textRenderer, grade, x, cursorY,
            grade.contains("A+") || grade.contains("A") ? 0xFF00FF00 : 0xFFFF0000);
        cursorY += lineHeight;

        String mem = String.format("Mem: %dMB (%.1f%%)",
            MemoryProfiler.getUsedMemoryMB(),
            MemoryProfiler.getMemoryUsagePercent());
        context.drawTextWithShadow(textRenderer, mem, x, cursorY, textColor);
        cursorY += lineHeight;

        String gc = "GC: " + MemoryProfiler.getGCCount() + " (last " +
            MemoryProfiler.getTimeSinceLastGC() + "ms)";
        context.drawTextWithShadow(textRenderer, gc, x, cursorY, textColor);
        cursorY += lineHeight;

        String pool = String.format("Pool: %.1f%% reuse", ObjectPoolManager.getTotalReuseRate());
        context.drawTextWithShadow(textRenderer, pool, x, cursorY, textColor);
        cursorY += lineHeight;

        String cache = String.format("Cache: %.1f%% hit", RenderCacheManager.getHitRate() * 100);
        context.drawTextWithShadow(textRenderer, cache, x, cursorY, textColor);
        cursorY += lineHeight;

        String latency = String.format("Latency: %.1fms", InputLatencyMonitor.getAverageLatency());
        context.drawTextWithShadow(textRenderer, latency, x, cursorY, textColor);
        cursorY += lineHeight;

        String batch = String.format("Batch: %.1f%% (Q:%d)",
            EventBatcher.getBatchingEfficiency(),
            EventBatcher.getQueueSize());
        context.drawTextWithShadow(textRenderer, batch, x, cursorY, textColor);
    }

    private static void renderMonitoringCached(DrawContext context, int x, int y, TextRenderer textRenderer) {
        int lineHeight = 12;
        int cursorY = y + 4;
        int textColor = UIThemeManager.getColor("text_primary");

        String fps = String.format("FPS: %.1f (Avg: %.1f)",
            RenderingPerformanceMonitor.getCurrentFPS(),
            RenderingPerformanceMonitor.getAverageFPS());
        context.drawTextWithShadow(textRenderer, fps, x, cursorY, textColor);
        cursorY += lineHeight;

        String frame = String.format("Frame: %.2fms", RenderingPerformanceMonitor.getFrameTimeMs());
        context.drawTextWithShadow(textRenderer, frame, x, cursorY, textColor);
        cursorY += lineHeight;

        String drawCalls = "Draw Calls: " + RenderingPerformanceMonitor.getDrawCallsThisFrame();
        context.drawTextWithShadow(textRenderer, drawCalls, x, cursorY, textColor);
        cursorY += lineHeight;

        String grade = RenderingPerformanceMonitor.getPerformanceGrade();
        context.drawTextWithShadow(textRenderer, grade, x, cursorY,
            grade.contains("A+") || grade.contains("A") ? 0xFF00FF00 : 0xFFFF0000);
        cursorY += lineHeight;

        String mem = String.format("Mem: %dMB (%.1f%%)",
            MemoryProfiler.getUsedMemoryMB(),
            MemoryProfiler.getMemoryUsagePercent());
        context.drawTextWithShadow(textRenderer, mem, x, cursorY, textColor);
        cursorY += lineHeight;

        String gc = "GC: " + MemoryProfiler.getGCCount() + " (last " +
            MemoryProfiler.getTimeSinceLastGC() + "ms)";
        context.drawTextWithShadow(textRenderer, gc, x, cursorY, textColor);
        cursorY += lineHeight;

        String pool = String.format("Pool: %.1f%% reuse", ObjectPoolManager.getTotalReuseRate());
        context.drawTextWithShadow(textRenderer, pool, x, cursorY, textColor);
        cursorY += lineHeight;

        String cache = String.format("Cache: %.1f%% hit", RenderCacheManager.getHitRate() * 100);
        context.drawTextWithShadow(textRenderer, cache, x, cursorY, textColor);
        cursorY += lineHeight;

        String latency = String.format("Latency: %.1fms", InputLatencyMonitor.getAverageLatency());
        context.drawTextWithShadow(textRenderer, latency, x, cursorY, textColor);
        cursorY += lineHeight;

        String batch = String.format("Batch: %.1f%% (Q:%d)",
            EventBatcher.getBatchingEfficiency(),
            EventBatcher.getQueueSize());
        context.drawTextWithShadow(textRenderer, batch, x, cursorY, textColor);
    }
}