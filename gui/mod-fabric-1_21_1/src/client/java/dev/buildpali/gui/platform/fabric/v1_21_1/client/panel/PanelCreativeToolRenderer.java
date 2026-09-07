package dev.buildpali.gui.platform.fabric.v1_21_1.client.panel;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockHistoryManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockPropertyFilter;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.BlockStateInspector;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.ColorFilterSystem;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.CustomCollectionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.EnhancedCreativeTabManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.ViewportRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.registry.Registries;

/**
 * Handles rendering creative tool sub-panels (history, state inspector, palette, etc.).
 */
@Environment(EnvType.CLIENT)
public final class PanelCreativeToolRenderer {
    private PanelCreativeToolRenderer() {}

    public static void renderCreativeToolContent(DrawContext context, DockablePanel panel,
                                                PanelScrollManager scrollManager, TextRenderer textRenderer) {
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

    private static String boolStr(boolean val) {
        return val ? "§a켜짐" : "§8꺼짐";
    }
}