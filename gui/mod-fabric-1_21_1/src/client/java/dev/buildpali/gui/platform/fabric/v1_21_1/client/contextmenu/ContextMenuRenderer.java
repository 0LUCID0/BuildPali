package dev.buildpali.gui.platform.fabric.v1_21_1.client.contextmenu;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;

/**
 * 컨텍스트 메뉴 렌더러
 * Ctrl+우클릭으로 표시되는 메뉴
 */
@Environment(EnvType.CLIENT)
public class ContextMenuRenderer {
    private static final int MENU_WIDTH = 120;
    private static final int MENU_ITEM_HEIGHT = 20;
    private static final String[] MENU_ITEM_KEYS = {"gui.context_menu.cut", "gui.context_menu.copy", "gui.context_menu.paste", "gui.context_menu.duplicate", "gui.context_menu.drop", "gui.context_menu.remove", "gui.context_menu.properties"};

    private static boolean isVisible = false;
    private static int menuX = 0;
    private static int menuY = 0;
    private static int targetSlot = -1;
    private static long ignoreClicksUntilMs = 0L;

    public static void show(int x, int y, int slot) {
        isVisible = true;
        menuX = x;
        menuY = y;
        targetSlot = slot;
        // 같은 입력 프레임에서 즉시 닫히는 현상 방지
        ignoreClicksUntilMs = System.currentTimeMillis() + 150L;
    }

    public static void hide() {
        isVisible = false;
        targetSlot = -1;
        ignoreClicksUntilMs = 0L;
    }

    public static boolean isVisible() {
        return isVisible;
    }

    public static boolean shouldIgnoreClick() {
        return isVisible && System.currentTimeMillis() < ignoreClicksUntilMs;
    }

    public static int getTargetSlot() {
        return targetSlot;
    }

    public static void render(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        if (!isVisible) return;

        int menuHeight = MENU_ITEM_KEYS.length * MENU_ITEM_HEIGHT;

        int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);
        int bgCol = EditorStyle.get(EditorStyle.Token.POPUP_BG);
        int hoverBg = EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED);
        int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
        int accentCol = EditorStyle.get(EditorStyle.Token.ACCENT);

        // 메뉴 배경
        context.fill(menuX, menuY, menuX + MENU_WIDTH, menuY + menuHeight, borderCol);
        context.fill(menuX + 1, menuY + 1, menuX + MENU_WIDTH - 1, menuY + menuHeight - 1, bgCol);

        // 메뉴 아이템
        for (int i = 0; i < MENU_ITEM_KEYS.length; i++) {
            int itemY = menuY + (i * MENU_ITEM_HEIGHT);
            boolean isHovered = mouseX >= menuX && mouseX < menuX + MENU_WIDTH &&
                              mouseY >= itemY && mouseY < itemY + MENU_ITEM_HEIGHT;

            // 호버 시 배경
            if (isHovered) {
                context.fill(menuX + 2, itemY + 2, menuX + MENU_WIDTH - 2, itemY + MENU_ITEM_HEIGHT - 2, hoverBg);
            }

            // 텍스트
            context.drawTextWithShadow(textRenderer, Text.translatable(MENU_ITEM_KEYS[i]).getString(),
                menuX + 10, itemY + 6, isHovered ? accentCol : textCol);
        }
    }

    /**
     * 메뉴 아이템 클릭 확인
     * @return 클릭된 메뉴 인덱스 또는 -1
     *   0 = 잘라내기
     *   1 = 복사
     *   2 = 붙여넣기
     *   3 = 복제
     *   4 = 버리기 (땅에 버림)
     *   5 = 제거 (삭제)
     *   6 = 속성 (속성 패널 열기)
     */
    public static int getClickedMenuItem(double mouseX, double mouseY) {
        if (!isVisible) return -1;

        if (mouseX < menuX || mouseX >= menuX + MENU_WIDTH) return -1;

        int menuHeight = MENU_ITEM_KEYS.length * MENU_ITEM_HEIGHT;
        if (mouseY < menuY || mouseY >= menuY + menuHeight) return -1;

        int relativeY = (int)(mouseY - menuY);
        return relativeY / MENU_ITEM_HEIGHT;
    }
}
