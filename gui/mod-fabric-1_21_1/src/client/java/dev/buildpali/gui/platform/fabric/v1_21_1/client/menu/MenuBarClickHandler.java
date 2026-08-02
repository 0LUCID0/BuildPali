package dev.buildpali.gui.platform.fabric.v1_21_1.client.menu;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.client.font.TextRenderer;

/**
 * 메뉴 바 클릭 핸들러
 * 책임: 상단 메뉴 바 클릭 처리
 */
public class MenuBarClickHandler {

    private static final int MENU_X = 10;
    private static final int MENU_Y = 5;
    private static final int MENU_SPACING = 80;
    private static final int BAR_HEIGHT = 44;
    private static final int ITEM_HEIGHT = 28;
    private static final String[] MENUS = {"도구", "크리에이티브", "창", "설정"};
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";

    /**
     * 메뉴 바 클릭 처리
     *
     * @param mouseX 마우스 X 좌표
     * @param mouseY 마우스 Y 좌표
     * @param textRenderer 텍스트 렌더러
     * @param stateManager GUI 상태 관리자
     * @param onMenuItemClick 메뉴 아이템 클릭 콜백
     * @return 클릭이 처리되었는지 여부
     */
    public static boolean handleMenuClick(double mouseX, double mouseY,
                                         TextRenderer textRenderer,
                                         GuiStateManager stateManager,
                                         MenuItemClickHandler onMenuItemClick) {
        // 메뉴 바 클릭
        for (int i = 0; i < MENUS.length; i++) {
            int mx = MENU_X + (i * MENU_SPACING);
            int textWidth = textRenderer.getWidth(MENUS[i]);
            int itemWidth = textWidth + 16;
            int itemY = MENU_Y;
            if (mouseX >= mx && mouseX < mx + itemWidth && mouseY >= itemY && mouseY < itemY + ITEM_HEIGHT) {
                stateManager.openedMenuIndex = (stateManager.openedMenuIndex == i) ? -1 : i;
                return true;
            }
        }

        // 드롭다운 메뉴 클릭
        if (stateManager.openedMenuIndex != -1) {
            int dropdownX = MENU_X + (stateManager.openedMenuIndex * MENU_SPACING);
            int dropdownY = BAR_HEIGHT;
            int menuWidth = 160;
            int itemPaddingY = 4;
            String[] menuItems = getMenuItems(stateManager.openedMenuIndex);
            int menuHeight = menuItems.length * 32 + (itemPaddingY * 2);

            for (int i = 0; i < menuItems.length; i++) {
                int itemY = dropdownY + itemPaddingY + (i * 32);
                if (mouseX >= dropdownX && mouseX < dropdownX + menuWidth &&
                    mouseY >= itemY && mouseY < itemY + 32) {
                    onMenuItemClick.onClick(stateManager.openedMenuIndex, i);
                    stateManager.openedMenuIndex = -1;
                    return true;
                }
            }

            boolean inDropdown = mouseX >= dropdownX && mouseX < dropdownX + menuWidth &&
                mouseY >= dropdownY && mouseY < dropdownY + menuHeight;
            boolean inMenuBar = mouseX >= MENU_X && mouseX < MENU_X + (MENU_SPACING * MENUS.length) &&
                mouseY >= MENU_Y && mouseY < MENU_Y + BAR_HEIGHT;
            if (!inDropdown && !inMenuBar) {
                stateManager.openedMenuIndex = -1;
            }
        }
        return false;
    }

    private static String[] getMenuItems(int menuIndex) {
        return switch (menuIndex) {
            case 0 -> isDebugConsoleEnabled()
                ? new String[]{"속성 편집기", "NBT 편집기", "레시피 뷰어", "엔티티 관리", "모니터링"}
                : new String[]{"속성 편집기", "NBT 편집기", "레시피 뷰어", "엔티티 관리"};
            case 1 -> new String[]{"블록 히스토리", "블록 상태 검사기", "3D 뷰포트", "그라디언트 빌더", "팔레트 관리", "색상 필터", "커스텀 컬렉션", "속성 필터"};
            case 2 -> new String[]{"인벤토리", "크리에이티브", "기능 블록"};
            case 3 -> new String[]{"GUI 설정", "키 바인딩", "테마"};
            default -> new String[0];
        };
    }

    private static boolean isDebugConsoleEnabled() {
        return Boolean.getBoolean(DEV_MONITORING_PROPERTY);
    }

    @FunctionalInterface
    public interface MenuItemClickHandler {
        void onClick(int menuIndex, int itemIndex);
    }
}
