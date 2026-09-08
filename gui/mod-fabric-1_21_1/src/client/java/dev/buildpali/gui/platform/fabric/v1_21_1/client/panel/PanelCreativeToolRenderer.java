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
import net.minecraft.text.Text;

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

        context.drawTextWithShadow(textRenderer, "§l" + panel.panelType.getDisplayName(), contentX, cy, accentColor);
        cy += lineH + 4;

        try {
            EnhancedCreativeTabManager mgr = EnhancedCreativeTabManager.getInstance();

            switch (panel.panelType) {
                case BLOCK_HISTORY: {
                    BlockHistoryManager hist = mgr.getHistoryManager();
                    java.util.List<BlockHistoryManager.HistoryEntry> entries = hist.getAllHistory();
                    context.drawTextWithShadow(textRenderer,
                        Text.translatable("gui.creative_tool.recent_blocks", entries.size()).getString(),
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
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.no_history").getString(), contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case BLOCK_STATE_INSPECTOR: {
                    BlockStateInspector insp = mgr.getStateInspector();
                    Block inspected = insp.getInspectedBlock();
                    if (inspected != null) {
                        String blockId = Registries.BLOCK.getId(inspected).toString();
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.inspect_target").getString(), contentX, cy, textColor);
                        cy += lineH;
                        context.drawTextWithShadow(textRenderer, "§f" + blockId, contentX + 4, cy, accentColor);
                        cy += lineH + 2;
                        java.util.List<BlockStateInspector.PropertyEditor> editors = insp.getPropertyEditors();
                        if (editors.isEmpty()) {
                            context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.no_properties").getString(), contentX + 4, cy, mutedColor);
                        } else {
                            for (BlockStateInspector.PropertyEditor editor : editors) {
                                String propLine = "§e" + editor.getName() + ": §f" + editor.currentValue;
                                context.drawTextWithShadow(textRenderer, propLine, contentX + 4, cy, textColor);
                                cy += lineH;
                            }
                        }
                    } else {
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.inspect_hint1").getString(), contentX, cy, mutedColor); cy += lineH;
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.inspect_hint2").getString(), contentX, cy, mutedColor);
                    }
                    break;
                }
                case BLOCK_VIEWPORT_3D: {
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.preview_hint1").getString(), contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.preview_hint2").getString(), contentX, cy, mutedColor); cy += lineH + 6;
                    int vpSize = Math.min(panel.width - 20, panel.height - 60);
                    if (vpSize > 40) {
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.preview_area").getString(), contentX, cy, accentColor); cy += lineH + 2;
                        context.fill(panel.x + 8, cy, panel.x + panel.width - 12, cy + vpSize, 0xFF1A1A2E);
                        int midX = panel.x + panel.width / 2 - 25;
                        int midY = cy + vpSize / 2 - 4;
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.preview_drag").getString(), midX, midY, mutedColor);
                    }
                    break;
                }
                case GRADIENT_BUILDER: {
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.gradient_hint1").getString(), contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.gradient_hint2").getString(), contentX, cy, mutedColor); cy += lineH + 4;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.gradient_usage").getString(), contentX, cy, accentColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.gradient_step1").getString(), contentX + 4, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.gradient_step2").getString(), contentX + 4, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.gradient_step3").getString(), contentX + 4, cy, textColor); cy += lineH;
                    break;
                }
                case PALETTE_MANAGER: {
                    java.util.Collection<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.palettes", presets.size()).getString(), contentX, cy, textColor); cy += lineH + 2;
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
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.no_palettes").getString(), contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case COLOR_FILTER: {
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.color_material_filter").getString(), contentX, cy, mutedColor); cy += lineH + 2;
                    ColorFilterSystem.MaterialType[] materials = ColorFilterSystem.MaterialType.values();
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.material_category").getString(), contentX, cy, textColor); cy += lineH;
                    int col = 0;
                    for (ColorFilterSystem.MaterialType mat : materials) {
                        int tx = contentX + 4 + (col % 2) * 120;
                        int ty = cy + (col / 2) * lineH;
                        context.drawTextWithShadow(textRenderer, "§7▪ §f" + mat.name(), tx, ty, textColor);
                        col++;
                    }
                    cy += ((materials.length + 1) / 2) * lineH + 4;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.eyedropper_hint1").getString(), contentX, cy, mutedColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.eyedropper_hint2").getString(), contentX, cy, mutedColor);
                    break;
                }
                case CUSTOM_COLLECTION: {
                    java.util.Collection<CustomCollectionManager.BlockCollection> collections = CustomCollectionManager.getAllCollections();
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.collections", collections.size()).getString(), contentX, cy, textColor); cy += lineH + 2;
                    int shown = 0;
                    for (CustomCollectionManager.BlockCollection col2 : collections) {
                        if (shown >= 12) break;
                        context.drawTextWithShadow(textRenderer,
                            Text.translatable("gui.creative_tool.collection_item", col2.name, col2.blockIds.size()).getString(),
                            contentX + 4, cy, textColor);
                        if (!col2.description.isEmpty()) {
                            cy += lineH;
                            context.drawTextWithShadow(textRenderer, "  §8" + col2.description, contentX + 4, cy, mutedColor);
                        }
                        cy += lineH;
                        shown++;
                    }
                    if (collections.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.no_collections").getString(), contentX + 4, cy, mutedColor);
                    }
                    break;
                }
                case PROPERTY_FILTER: {
                    BlockPropertyFilter.FilterSettings fs = mgr.getPropertyFilter().getSettings();
                    context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.block_prop_filter").getString(), contentX, cy, mutedColor); cy += lineH + 2;
                    context.drawTextWithShadow(textRenderer,
                        Text.translatable("gui.creative_tool.light", fs.minLightLevel, fs.maxLightLevel,
                            (fs.filterByLight ? Text.translatable("gui.creative_tool.active_badge").getString() : Text.translatable("gui.creative_tool.inactive_badge").getString())).getString(),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        Text.translatable("gui.creative_tool.hardness", String.format("%.1f", fs.minHardness), String.format("%.1f", fs.maxHardness),
                            (fs.filterByHardness ? Text.translatable("gui.creative_tool.active_badge").getString() : Text.translatable("gui.creative_tool.inactive_badge").getString())).getString(),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        Text.translatable("gui.creative_tool.blast_resistance", String.format("%.0f", fs.minBlastResistance),
                            String.format("%.0f", fs.maxBlastResistance),
                            (fs.filterByBlastResistance ? Text.translatable("gui.creative_tool.active_badge").getString() : Text.translatable("gui.creative_tool.inactive_badge").getString())).getString(),
                        contentX, cy, textColor); cy += lineH + 2;
                    context.drawTextWithShadow(textRenderer,
                        Text.translatable("gui.creative_tool.transparency", boolStr(fs.requiresTransparent), boolStr(fs.requiresOpaque)).getString(),
                        contentX, cy, textColor); cy += lineH;
                    context.drawTextWithShadow(textRenderer,
                        Text.translatable("gui.creative_tool.solid_flammable", boolStr(fs.requiresSolid), boolStr(fs.requiresFlammable)).getString(),
                        contentX, cy, textColor); cy += lineH;
                    if (!fs.searchText.isEmpty()) {
                        context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.search", fs.searchText).getString(), contentX, cy, textColor);
                    }
                    break;
                }
                default:
                    break;
            }
        } catch (Exception e) {
            context.drawTextWithShadow(textRenderer, Text.translatable("gui.creative_tool.error", e.getMessage()).getString(), contentX, cy, 0xFFFF4444);
        }

        int maxScrollY = Math.max(0, DockablePanel.CREATIVE_TOOL_CONTENT_HEIGHT - viewportHeight);
        int maxScrollX = Math.max(0, DockablePanel.CREATIVE_TOOL_CONTENT_WIDTH - viewportWidth);
        ViewportRenderer.renderVerticalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeToolScrollY, maxScrollY);
        ViewportRenderer.renderHorizontalScrollbar(context, panel.x, panel.y, panel.width, panel.height, scrollManager.creativeToolScrollX, maxScrollX);
    }

    private static String boolStr(boolean val) {
        return val ? Text.translatable("gui.status.on").getString() : Text.translatable("gui.status.off").getString();
    }
}