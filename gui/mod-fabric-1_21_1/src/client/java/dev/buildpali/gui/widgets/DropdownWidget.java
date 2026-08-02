package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * 드롭다운 위젯 — 선택된 값은 텍스트필드 스타일로 표시,
 * 펼쳐진 리스트는 인벤토리 스타일 호버 강조.
 */
public class DropdownWidget implements GuiWidget {
    private final int x, y, width, height;
    private final String[] options;
    private int selectedIndex = 0;
    private boolean expanded = false;
    private final String defaultLabel;

    public DropdownWidget(int x, int y, int width, int height, String defaultLabel, String[] options) {
        this.x = x; this.y = y; this.width = width; this.height = height;
        this.defaultLabel = defaultLabel; this.options = options;
    }

    public String getSelectedValue() {
        return (selectedIndex >= 0 && selectedIndex < options.length) ? options[selectedIndex] : defaultLabel;
    }
    public int getSelectedIndex() { return selectedIndex; }
    public void setSelectedIndex(int i) { selectedIndex = Math.clamp(i, 0, options.length - 1); }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean mainHovered = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;

        // 개선: 테두리 색상 (호버/확장 시 파란색)
        int border = UIThemeManager.getColor("border");
        int accent = UIThemeManager.getColor("primary");
        int surface = UIThemeManager.getColor("surface");
        int surfaceVariant = UIThemeManager.getColor("surface_variant");
        int textPrimary = UIThemeManager.getColor("text_primary");
        int textSecondary = UIThemeManager.getColor("text_secondary");
        if (mainHovered || expanded) {
            context.fill(x - 1, y - 1, x + width + 1, y + height + 1, accent);
        } else {
            context.fill(x - 1, y - 1, x + width + 1, y + height + 1, border);
        }
        
        // 배경 색상 (더 어두운 톤)
        context.fill(x, y, x + width, y + height, surface);
        
        // 호버 할 때 배경 강조
        if (mainHovered || expanded) {
            context.fill(x + 1, y + 1, x + width - 1, y + height - 1, surfaceVariant);
        }

        // 선택된 텍스트 (더 밝은 색상)
        String display = selectedIndex < options.length ? options[selectedIndex] : defaultLabel;
        var tr = MinecraftClient.getInstance().textRenderer;
        context.drawText(tr, Text.literal(display), x + 5, y + (height - 8) / 2, textPrimary, true);

        // 화살표 아이콘 (더 개선된 심볼)
        String arrowIcon = expanded ? "△" : "▽";
        context.drawText(tr, Text.literal(arrowIcon),
                x + width - 13, y + (height - 8) / 2, textSecondary, true);

        // 펼쳐진 리스트
        if (expanded) {
            int listY = y + height;
            int listHeight = options.length * height;
            
            // 리스트 배경 그림자 (강화)
            context.fill(x + 2, listY + 2, x + width + 2, listY + listHeight + 2, 0x40000000);
            
            // 리스트 배경
            context.fill(x, listY, x + width, listY + listHeight, surface);
            
            // 테두리 (개선)
            context.fill(x - 1, listY - 1, x + width + 1, listY + listHeight + 1, border);

            for (int i = 0; i < options.length; i++) {
                int itemY = listY + i * height;
                boolean itemHovered = mouseX >= x && mouseX < x + width
                        && mouseY >= itemY && mouseY < itemY + height;

                // 개선: 선택 및 호버 색상 강화
                int bg = (i == selectedIndex) ? accent
                       : itemHovered ? UIThemeManager.getLightenColor(surfaceVariant, 0.08f)
                       : surface;

                context.fill(x + 1, itemY + 1, x + width - 1, itemY + height - 1, bg);

                // 체크 마크 (선택된 항목)
                if (i == selectedIndex) {
                    context.drawText(tr, Text.translatable("gui.button.confirm"), x + 5, itemY + (height - 8) / 2, textPrimary, false);
                }
                
                // 항목 텍스트
                context.drawText(tr, Text.literal(options[i]),
                        x + 20, itemY + (height - 8) / 2, textPrimary, false);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;

        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            expanded = !expanded;
            return true;
        }

        if (expanded) {
            int listY = y + height;
            int hoveredIdx = (int)((mouseY - listY) / height);
            if (hoveredIdx >= 0 && hoveredIdx < options.length
                    && mouseX >= x && mouseX < x + width) {
                selectedIndex = hoveredIdx;
                expanded = false;
                return true;
            }
            // 리스트 밖 클릭 시 닫기
            expanded = false;
        }
        return false;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) { return false; }
    @Override public boolean keyPressed(int k, int s, int m) { return false; }
    @Override public boolean isActive() { return expanded; }
}
