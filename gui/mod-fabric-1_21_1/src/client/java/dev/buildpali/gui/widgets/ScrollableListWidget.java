package dev.buildpali.gui.widgets;

import dev.buildpali.gui.GuiWidget;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import java.util.ArrayList;
import java.util.List;

/**
 * 스크롤 가능한 리스트 위젯 — 인벤토리 스타일 배경 + 선택/호버 하이라이트.
 */
public class ScrollableListWidget implements GuiWidget {
    private final int x, y, width, height;
    private final List<String> items = new ArrayList<>();
    private int selectedIndex = -1;
    private int scrollOffset = 0;
    private static final int ITEM_HEIGHT = 18;

    // 색상 상수
    private static final int COLOR_BG         = 0xFF1A1A1A; // 배경
    private static final int COLOR_BG_ALT      = 0xFF222222; // 번갈아 배경
    private static final int COLOR_SELECTED    = 0xFF0D6EFD; // 선택 (파란색)
    private static final int COLOR_HOVER       = 0xFF2A2A2A; // 호버
    private static final int COLOR_BORDER      = 0xFF555555; // 테두리
    private static final int COLOR_BORDER_TOP  = 0xFF777777; // 위 테두리 (밝게)
    private static final int COLOR_SCROLLBAR   = 0xFF555555;
    private static final int COLOR_SCROLLTHUMB = 0xFFAAAAAA;

    public ScrollableListWidget(int x, int y, int width, int height) {
        this.x = x; this.y = y; this.width = width; this.height = height;
    }

    public void addItem(String item) { items.add(item); }
    public void removeItem(int index) { if (index >= 0 && index < items.size()) items.remove(index); }
    public void clear() { items.clear(); selectedIndex = -1; scrollOffset = 0; }
    public String getSelectedItem() { return (selectedIndex >= 0 && selectedIndex < items.size()) ? items.get(selectedIndex) : null; }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int listW = width - 8; // 오른쪽에 스크롤바 공간

        // 전체 배경
        context.fill(x, y, x + listW, y + height, COLOR_BG);

        // 테두리 (위쪽 밝게)
        context.fill(x, y, x + listW, y + 1, COLOR_BORDER_TOP);
        context.fill(x, y + height - 1, x + listW, y + height, COLOR_BORDER);
        context.fill(x, y, x + 1, y + height, COLOR_BORDER_TOP);
        context.fill(x + listW - 1, y, x + listW, y + height, COLOR_BORDER);

        // 아이템 렌더링 (클리핑)
        context.enableScissor(x + 1, y + 1, x + listW - 1, y + height - 1);
        int maxVisible = height / ITEM_HEIGHT;
        int end = Math.min(scrollOffset + maxVisible, items.size());

        for (int i = scrollOffset; i < end; i++) {
            int relIndex  = i - scrollOffset;
            int itemY = y + relIndex * ITEM_HEIGHT;
            boolean hovered = mouseX >= x && mouseX < x + listW
                    && mouseY >= itemY && mouseY < itemY + ITEM_HEIGHT;

            // 배경 (선택 > 호버 > 줄무늬)
            int bg = (i == selectedIndex) ? COLOR_SELECTED
                   : hovered             ? COLOR_HOVER
                   : (i % 2 == 0)        ? COLOR_BG
                                         : COLOR_BG_ALT;
            context.fill(x + 1, itemY, x + listW - 1, itemY + ITEM_HEIGHT, bg);

            // 텍스트
            String item = items.get(i);
            var tr = MinecraftClient.getInstance().textRenderer;
            int maxChars = (listW - 12) / tr.getWidth("M");
            String display = item.length() > maxChars ? item.substring(0, maxChars - 1) + "…" : item;
            int txtColor = (i == selectedIndex) ? 0xFFFFFFFF : 0xFFCCCCCC;
            context.drawText(tr, Text.literal(display), x + 5, itemY + (ITEM_HEIGHT - 8) / 2, txtColor, false);
        }
        context.disableScissor();

        // 스크롤바
        int sbX = x + listW;
        context.fill(sbX, y, sbX + 8, y + height, 0xFF2A2A2A); // 트랙
        if (items.size() > maxVisible) {
            float thumbRatio = (float) maxVisible / items.size();
            int thumbH = Math.max(15, (int)(height * thumbRatio));
            float scrollRatio = items.size() > maxVisible
                    ? (float) scrollOffset / (items.size() - maxVisible) : 0f;
            int thumbY = y + (int)((height - thumbH) * scrollRatio);
            context.fill(sbX + 1, thumbY, sbX + 7, thumbY + thumbH, COLOR_SCROLLTHUMB);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        int listW = width - 8;
        if (mouseX >= x && mouseX < x + listW && mouseY >= y && mouseY < y + height) {
            int clicked = (int)(mouseY - y) / ITEM_HEIGHT + scrollOffset;
            if (clicked >= 0 && clicked < items.size()) { selectedIndex = clicked; return true; }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height) {
            int maxVisible = height / ITEM_HEIGHT;
            scrollOffset -= (int) vertical;
            scrollOffset = Math.max(0, Math.min(scrollOffset, Math.max(0, items.size() - maxVisible)));
            return true;
        }
        return false;
    }

    @Override public boolean keyPressed(int k, int s, int m) { return false; }
    @Override public boolean isActive() { return false; }
}
