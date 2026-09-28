package dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/**
 * 향상된 기능 오버레이 패널 렌더러 코디네이터
 *
 * 책임:
 * - 10가지 향상된 크리에이티브 기능 패널의 가시성 상태에 따른 렌더링 조정
 */
@Environment(EnvType.CLIENT)
public class EnhancedFeaturePanelRenderer {

    private final EnhancedFeaturePanelManager panelManager;

    public EnhancedFeaturePanelRenderer(EnhancedFeaturePanelManager panelManager) {
        this.panelManager = panelManager;
    }

    /**
     * 열려 있는 모든 패널 렌더링
     */
    public void render(DrawContext context, int startX, int startY, int panelWidth, TextRenderer textRenderer) {
        EnhancedCreativeTabManager enhancedTab = EnhancedCreativeTabManager.getInstance();

        if (panelManager.isPanelOpen(5)) { // Property Filter (기능 6)
            FilterPanelsRenderer.renderPropertyFilterPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (panelManager.isPanelOpen(0)) { // Color Filter (기능 1)
            FilterPanelsRenderer.renderColorFilterPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(7)) { // Custom Collections (기능 8)
            PalettePanelsRenderer.renderCustomCollectionsPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(9)) { // Block State Inspector (기능 10)
            FilterPanelsRenderer.renderBlockStateInspectorPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(3)) { // Gradient Builder (기능 4)
            PalettePanelsRenderer.renderGradientBuilderPanel(context, startX, startY, panelWidth, textRenderer, panelManager);
        }
        if (panelManager.isPanelOpen(8)) { // Share Codec (기능 9)
            PalettePanelsRenderer.renderShareCodecPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(1)) { // Palette Presets (기능 2)
            PalettePanelsRenderer.renderPalettePresetPanel(context, startX, startY, panelWidth, textRenderer);
        }
        if (panelManager.isPanelOpen(2)) { // 3D Viewport (기능 3)
            InteractivePanelsRenderer.renderViewport3DPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (panelManager.isPanelOpen(4)) { // History (기능 5)
            InteractivePanelsRenderer.renderHistoryPanel(context, startX, startY, panelWidth, textRenderer, enhancedTab);
        }
        if (panelManager.isPanelOpen(6)) { // Radial Menu (기능 7)
            InteractivePanelsRenderer.renderRadialMenuPanel(context, startX, startY, panelWidth, textRenderer);
        }
    }
}
