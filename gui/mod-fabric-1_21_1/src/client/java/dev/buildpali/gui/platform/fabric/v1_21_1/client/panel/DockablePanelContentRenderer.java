package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.EventBatcher;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ModuleAvailabilityRegistry;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockPropertyFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockStateInspector;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.InputLatencyMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.MemoryProfiler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.performance.RenderingPerformanceMonitor;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.pool.ObjectPoolManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RenderCacheManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;

/**
 * 도킹 패널 콘텐츠 렌더러
 *
 * 책임:
 * - 패널 타입별 실제 콘텐츠 그리기 (Inventory, Creative, NBT, WorldEditor 등)
 * - 모니터링 데이터 주기적 업데이트 및 캐싱 렌더링
 * - 미지원 모듈 진입 시 경고 락 스크린 표시
 */
@Environment(EnvType.CLIENT)
public class DockablePanelContentRenderer {

    private final DockablePanel panel;
    private final PanelScrollManager scrollManager;

    // 모니터링 갱신 속도 제어
    private long lastMonitoringUpdateTime = 0;
    private static final long MONITORING_UPDATE_INTERVAL = 200;

    public DockablePanelContentRenderer(DockablePanel panel, PanelScrollManager scrollManager) {
        this.panel = panel;
        this.scrollManager = scrollManager;
    }

    /**
     * 패널 Scissor 및 콘텐츠 렌더링
     */
    public void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (panel.panelType == DockablePanel.PanelType.PROPERTIES) {
            if (ItemPropertiesPanel.isVisible()) {
                ItemPropertiesPanel.render(context, textRenderer);
            } else {
                int contentX = panel.x + 15;
                int contentStartY = panel.y + 15;
                int viewportY = panel.y;
                int viewportHeight = panel.height;

                int scissorTop = Math.max(viewportY, dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants.TOOLBAR_HEIGHT);
                int scissorBottom = viewportY + viewportHeight;

                context.enableScissor(panel.x, scissorTop, panel.x + panel.width, scissorBottom);
                try {
                    context.drawTextWithShadow(textRenderer, "§l아이템 속성", contentX, contentStartY, 0xFFFFFF);
                    context.drawTextWithShadow(textRenderer, "", contentX, contentStartY + 20, 0xFF888888);
                    context.drawTextWithShadow(textRenderer, "§6Ctrl+클릭 §f또는 §6Ctrl+우클릭→속성", contentX, contentStartY + 40, 0xFFFFFF);
                    context.drawTextWithShadow(textRenderer, "으로 아이템 속성을 확인하세요", contentX, contentStartY + 55, 0xFF888888);
                } finally {
                    context.disableScissor();
                }

                int maxScrollY = 0;
                int maxScrollX = 0;

                ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, 0, maxScrollY);
                ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, 0, maxScrollX);
            }
        } else {
            int viewportY = panel.y;
            int viewportHeight = panel.height;

            int scissorTop = Math.max(viewportY, dev.buildpali.gui.platform.fabric.v1_21_1.client.layout.GuiLayoutConstants.TOOLBAR_HEIGHT);
            int scissorBottom = viewportY + viewportHeight;

            context.enableScissor(panel.x, scissorTop, panel.x + panel.width, scissorBottom);
            try {
                renderContent(context, mouseX, mouseY, textRenderer);
            } finally {
                context.disableScissor();
            }
        }
    }

    /**
     * 콘텐츠 타입 분기 및 렌더링
     */
    public void renderContent(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (panel.isCreativeBehavior()) {
            renderCreativeContent(context, textRenderer);
            return;
        }
        switch (panel.panelType) {
            case INVENTORY:
                renderInventoryContent(context, textRenderer);
                break;
            case CREATIVE:
                renderCreativeContent(context, textRenderer);
                break;
            case NBT_EDITOR:
                renderNBTEditorContent(context, textRenderer);
                break;
            case RECIPE_VIEWER:
                renderRecipeViewerContent(context, textRenderer);
                break;
            case ENTITY_MANAGER:
                renderEntityManagerContent(context, textRenderer);
                break;
            case MONITORING:
                renderMonitoringContent(context, textRenderer);
                break;
            case BLOCK_HISTORY:
            case BLOCK_STATE_INSPECTOR:
            case BLOCK_VIEWPORT_3D:
            case GRADIENT_BUILDER:
            case PALETTE_MANAGER:
            case COLOR_FILTER:
            case CUSTOM_COLLECTION:
            case PROPERTY_FILTER:
                renderCreativeToolContent(context, textRenderer);
                break;
            case SHAPE:
            case SELECTION:
            case CLIPBOARD:
            case HISTORY:
            case TERRAIN:
            case IO:
            case AI:
            case SETTINGS:
                renderWorldEditorContent(context, mouseX, mouseY, textRenderer);
                break;
            default:
                break;
        }
    }

    // NBT 편집기 패널 렌더링
    private void renderNBTEditorPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "NBT 편집기", contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "[구현 예정]", contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    // 레시피 뷰어 패널 렌더링
    private void renderRecipeViewerPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "레시피 뷰어", contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "[구현 예정]", contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    // 엔티티 관리 패널 렌더링
    private void renderEntityManagerPanel(DrawContext context, int contentX, int contentStartY, TextRenderer textRenderer) {
        context.drawTextWithShadow(textRenderer, "엔티티 관리", contentX, contentStartY, 0xFFFFFF);
        context.drawTextWithShadow(textRenderer, "[구현 예정]", contentX, contentStartY + 20, 0xFFAAAAAA);
    }

    private void renderMonitoringPanel(DrawContext context, int x, int y, TextRenderer textRenderer) {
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

    private void renderMonitoringCached(DrawContext context, int x, int y, TextRenderer textRenderer) {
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

    private void renderInventoryContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.INVENTORY_CONTENT_HEIGHT, scrollManager.inventoryScrollY);
        int contentX = panel.x - scrollManager.inventoryScrollX;

        PanelContentRenderer.renderInventoryContent(context, contentX + 15, contentY + 5, textRenderer);

        int inventoryStartX = contentX + 25;
        int hotbarCenterX = inventoryStartX + (4 * 20) + 9;
        int mannequinX = hotbarCenterX - 5;
        int offhandSlotX = mannequinX - 63;
        int offhandSlotY = contentY + 55;
        PanelContentRenderer.renderHandSwapButton(context, offhandSlotX, offhandSlotY);

        int maxScrollY = Math.max(0, DockablePanel.INVENTORY_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.INVENTORY_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.inventoryScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.inventoryScrollX, maxScrollX);
    }

    private void renderCreativeContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.CREATIVE_CONTENT_HEIGHT, scrollManager.creativeScrollY);
        int contentX = panel.x - scrollManager.creativeScrollX;

        PanelContentRenderer.renderCreativeInventory(context, contentX + 5, contentY + 5,
                                                    viewportWidth - 10, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.CREATIVE_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.CREATIVE_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeScrollX, maxScrollX);
    }

    private void renderNBTEditorContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT, scrollManager.nbtEditorScrollY);
        int contentX = panel.x - scrollManager.nbtEditorScrollX;

        renderNBTEditorPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.NBT_EDITOR_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.nbtEditorScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.nbtEditorScrollX, maxScrollX);
    }

    private void renderRecipeViewerContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT, scrollManager.recipeViewerScrollY);
        int contentX = panel.x - scrollManager.recipeViewerScrollX;

        renderRecipeViewerPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.RECIPE_VIEWER_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.recipeViewerScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.recipeViewerScrollX, maxScrollX);
    }

    private void renderEntityManagerContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT, scrollManager.entityManagerScrollY);
        int contentX = panel.x - scrollManager.entityManagerScrollX;

        renderEntityManagerPanel(context, contentX + 5, contentY + 5, textRenderer);

        int maxScrollY = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.ENTITY_MANAGER_CONTENT_WIDTH - viewportWidth);

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.entityManagerScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.entityManagerScrollX, maxScrollX);
    }

    private void renderMonitoringContent(DrawContext context, TextRenderer textRenderer) {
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

    private void renderCreativeToolContent(DrawContext context, TextRenderer textRenderer) {
        int viewportY = panel.y;
        int viewportWidth = panel.width - ViewportRenderer.SCROLLBAR_WIDTH;
        int viewportHeight = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;

        int contentY = panel.getSmartContentY(viewportY, DockablePanel.CREATIVE_TOOL_CONTENT_HEIGHT, scrollManager.creativeToolScrollY);
        int contentX = panel.x - scrollManager.creativeToolScrollX + 8;

        int textColor = UIThemeManager.getColor("text_primary");
        int accentColor = UIThemeManager.getColor("primary");
        int mutedColor = UIThemeManager.getColor("text_secondary");
        int lineH = 13;
        int cy = contentY + 6;

        context.drawTextWithShadow(textRenderer, "§l" + panel.panelType.displayName, contentX, cy, accentColor);
        cy += lineH + 4;

        try {
            EnhancedCreativeTabManager mgr = EnhancedCreativeTabManager.getInstance();

            switch (panel.panelType) {
                case BLOCK_HISTORY: {
                    BlockHistoryManager hist = mgr.getHistoryManager();
                    java.util.List<BlockHistoryManager.HistoryEntry> entries = hist.getAllHistory();
                    context.drawTextWithShadow(textRenderer,
                        "최근 사용 블록 (" + entries.size() + "개)",
                        contentX, cy, textColor);
                    cy += lineH;
                    int shown = 0;
                    for (BlockHistoryManager.HistoryEntry e : entries) {
                        if (shown >= 15) break;
                        String blockName = Registries.BLOCK.getId(e.block).getPath();
                        String line = "§7[" + e.action + "] §f" + blockName;
                        context.drawTextWithShadow(textRenderer, line, contentX + 4, cy, textColor);
                        cy += lineH;
                        shown++;
                    }
                    if (entries.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "§8(히스토리 없음)", contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case BLOCK_STATE_INSPECTOR: {
                    BlockStateInspector insp = mgr.getStateInspector();
                    Block inspected = insp.getInspectedBlock();
                    if (inspected != null) {
                        String blockId = Registries.BLOCK.getId(inspected).toString();
                        context.drawTextWithShadow(textRenderer, "§6검사 대상:", contentX, cy, textColor);
                        cy += lineH;
                        context.drawTextWithShadow(textRenderer, "§f" + blockId, contentX + 4, cy, accentColor);
                        cy += lineH + 2;
                        java.util.List<BlockStateInspector.PropertyEditor> editors = insp.getPropertyEditors();
                        if (editors.isEmpty()) {
                            context.drawTextWithShadow(textRenderer, "§8(속성 없음)", contentX + 4, cy, mutedColor);
                        } else {
                            for (BlockStateInspector.PropertyEditor editor : editors) {
                                String propLine = "§e" + editor.getName() + ": §f" + editor.currentValue;
                                context.drawTextWithShadow(textRenderer, propLine, contentX + 4, cy, textColor);
                                cy += lineH;
                            }
                        }
                    } else {
                        context.drawTextWithShadow(textRenderer, "§8크리에이티브 패널에서", contentX, cy, mutedColor); cy += lineH;
                        context.drawTextWithShadow(textRenderer, "§8블록을 우클릭해 검사하세요", contentX, cy, mutedColor);
                    }
                    break;
                }
                case BLOCK_VIEWPORT_3D: {
                    context.drawTextWithShadow(textRenderer, "§7원하는 블록을 크리에이티브에서", contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§7Shift+클릭하면 여기에 표시됩니다", contentX, cy, mutedColor); cy += lineH + 6;
                    int vpSize = Math.min(panel.width - 20, panel.height - 60);
                    if (vpSize > 40) {
                        context.drawTextWithShadow(textRenderer, "§e3D 미리보기 영역", contentX, cy, accentColor); cy += lineH + 2;
                        context.fill(panel.x + 8, cy, panel.x + panel.width - 12, cy + vpSize, 0xFF1A1A2E);
                        int midX = panel.x + panel.width / 2 - 25;
                        int midY = cy + vpSize / 2 - 4;
                        context.drawTextWithShadow(textRenderer, "§8(드래그: 회전)", midX, midY, mutedColor);
                    }
                    break;
                }
                case GRADIENT_BUILDER: {
                    context.drawTextWithShadow(textRenderer, "§7두 가지 블록 색상을", contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§7선택해 그라디언트를 생성합니다", contentX, cy, mutedColor); cy += lineH + 4;
                    context.drawTextWithShadow(textRenderer, "§e사용법:", contentX, cy, accentColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§71. 크리에이티브에서 시작 블록 선택", contentX + 4, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§72. Shift+클릭으로 끝 블록 선택", contentX + 4, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§73. 그라디언트 단계 조절 (2~20)", contentX + 4, cy, textColor); cy += lineH;
                    break;
                }
                case PALETTE_MANAGER: {
                    java.util.Collection<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
                    context.drawTextWithShadow(textRenderer, "팔레트 (" + presets.size() + "개)", contentX, cy, textColor); cy += lineH + 2;
                    int shown = 0;
                    for (PalettePresetManager.PalettePreset preset : presets) {
                        if (shown >= 12) break;
                        String desc = preset.description.isEmpty() ? "" : " §8(" + preset.description + ")";
                        context.drawTextWithShadow(textRenderer,
                            "§e" + preset.name + desc + " §7[" + preset.blockIds.size() + "]",
                            contentX + 4, cy, textColor);
                        cy += lineH;
                        shown++;
                    }
                    if (presets.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "§8(저장된 팔레트 없음)", contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case COLOR_FILTER: {
                    context.drawTextWithShadow(textRenderer, "§7색상/재질 필터", contentX, cy, mutedColor); cy += lineH + 2;
                    ColorFilterSystem.MaterialType[] materials = ColorFilterSystem.MaterialType.values();
                    context.drawTextWithShadow(textRenderer, "재질 분류:", contentX, cy, textColor); cy += lineH;
                    int col = 0;
                    for (ColorFilterSystem.MaterialType mat : materials) {
                        int tx = contentX + 4 + (col % 2) * 120;
                        int ty = cy + (col / 2) * lineH;
                        context.drawTextWithShadow(textRenderer, "§7▪ §f" + mat.name(), tx, ty, textColor);
                        col++;
                    }
                    cy += ((materials.length + 1) / 2) * lineH + 4;
                    context.drawTextWithShadow(textRenderer, "§8크리에이티브에서 색상 스포이드로", contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, "§8블록을 필터링하세요", contentX, cy, mutedColor);
                    break;
                }
                case CUSTOM_COLLECTION: {
                    java.util.Collection<CustomCollectionManager.BlockCollection> collections = CustomCollectionManager.getAllCollections();
                    context.drawTextWithShadow(textRenderer, "컬렉션 (" + collections.size() + "개)", contentX, cy, textColor); cy += lineH + 2;
                    int shown = 0;
                    for (CustomCollectionManager.BlockCollection col2 : collections) {
                        if (shown >= 12) break;
                        context.drawTextWithShadow(textRenderer,
                            "§e" + col2.name + " §7[" + col2.blockIds.size() + "블록]",
                            contentX + 4, cy, textColor);
                        if (!col2.description.isEmpty()) {
                            cy += lineH;
                            context.drawTextWithShadow(textRenderer, "  §8" + col2.description, contentX + 4, cy, mutedColor);
                        }
                        cy += lineH;
                        shown++;
                    }
                    if (collections.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "§8(컬렉션 없음)", contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case PROPERTY_FILTER: {
                    BlockPropertyFilter.FilterSettings fs = mgr.getPropertyFilter().getSettings();
                    context.drawTextWithShadow(textRenderer, "§7블록 속성 필터", contentX, cy, mutedColor); cy += lineH + 2;
                    context.drawTextWithShadow(textRenderer,
                        "밝기: " + fs.minLightLevel + " ~ " + fs.maxLightLevel +
                        (fs.filterByLight ? " §a[활성]" : " §8[비활성]"),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        "경도: " + String.format("%.1f", fs.minHardness) + " ~ " + String.format("%.1f", fs.maxHardness) +
                        (fs.filterByHardness ? " §a[활성]" : " §8[비활성]"),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        "폭발 저항: " + String.format("%.0f", fs.minBlastResistance) + " ~ " +
                        String.format("%.0f", fs.maxBlastResistance) +
                        (fs.filterByBlastResistance ? " §a[활성]" : " §8[비활성]"),
                        contentX, cy, textColor); cy += lineH + 2;
                    context.drawTextWithShadow(textRenderer,
                        "투명: " + boolStr(fs.requiresTransparent) +
                        "  불투명: " + boolStr(fs.requiresOpaque),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        "고체: " + boolStr(fs.requiresSolid) +
                        "  가연성: " + boolStr(fs.requiresFlammable),
                        contentX, cy, textColor); cy += lineH;
                    if (!fs.searchText.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, "검색: §e" + fs.searchText, contentX, cy, textColor);
                    }
                    break;
                }
                default:
                    break;
            }
        } catch (Exception e) {
            context.drawTextWithShadow(textRenderer, "§c오류: " + e.getMessage(), contentX, cy, 0xFFFF4444);
        }

        int maxScrollY = Math.max(0, DockablePanel.CREATIVE_TOOL_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.CREATIVE_TOOL_CONTENT_WIDTH - viewportWidth);
        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeToolScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeToolScrollX, maxScrollX);
    }

    private String boolStr(boolean val) {
        return val ? "§a켜짐" : "§8꺼짐";
    }

    private void renderWorldEditorContent(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (!ModuleAvailabilityRegistry.isPanelAvailable(panel.panelType)) {
            renderModuleUnavailable(context, textRenderer);
            return;
        }

        if (panel.skipWorldEditorContent) {
            WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
            int contentH = panel.getWorldEditorContentHeight();
            int viewportH = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
            int maxScrollY = Math.max(0, contentH - viewportH);
            ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, state.scrollY, maxScrollY);
            return;
        }

        WorldEditorPanelState state = panel.getOrCreateWorldEditorState();
        int contentH = panel.getWorldEditorContentHeight();
        int viewportH = panel.height - ViewportRenderer.SCROLLBAR_HEIGHT;
        int maxScrollY = Math.max(0, contentH - viewportH);

        int startY = panel.y;

        switch (panel.panelType) {
            case SHAPE:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderShape(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case SELECTION:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderSelection(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case CLIPBOARD:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderClipboard(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case HISTORY:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderHistory(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case TERRAIN:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderTerrain(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case IO:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderIo(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case AI:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderAi(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            case SETTINGS:
                dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelRenderer.renderSettings(context, textRenderer, panel.x, startY, panel.width, panel.height, mouseX, mouseY, state);
                break;
            default:
                break;
        }

        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, state.scrollY, maxScrollY);
    }

    private void renderModuleUnavailable(DrawContext context, TextRenderer textRenderer) {
        String requiredMod = ModuleAvailabilityRegistry.getRequiredModuleName(panel.panelType);
        int cx = panel.x + panel.width / 2;
        int cy = panel.y + panel.height / 2;

        context.fill(panel.x, panel.y, panel.x + panel.width, panel.y + panel.height, 0xCC111111);

        String icon = "🔒";
        int iconW = textRenderer.getWidth(icon) * 2;
        context.drawTextWithShadow(textRenderer, icon, cx - iconW / 2, cy - 28, 0xFFAAAAAA);

        String modLine = requiredMod != null ? requiredMod : "알 수 없는 모듈";
        int modW = textRenderer.getWidth(modLine);
        context.drawTextWithShadow(textRenderer, "§c" + modLine, cx - modW / 2, cy - 6, 0xFFFFFFFF);

        String desc1 = "이 패널은 위 모듈이 필요합니다.";
        String desc2 = "모드 폴더에 해당 jar를 추가하세요.";
        int d1w = textRenderer.getWidth(desc1);
        int d2w = textRenderer.getWidth(desc2);
        context.drawTextWithShadow(textRenderer, "§7" + desc1, cx - d1w / 2, cy + 10, 0xFFAAAAAA);
        context.drawTextWithShadow(textRenderer, "§8" + desc2, cx - d2w / 2, cy + 22, 0xFF777777);

        String panelName = "§8[" + panel.panelType.displayName + "]";
        context.drawTextWithShadow(textRenderer, panelName, panel.x + 8, panel.y + 8, 0xFF555555);
    }
}
