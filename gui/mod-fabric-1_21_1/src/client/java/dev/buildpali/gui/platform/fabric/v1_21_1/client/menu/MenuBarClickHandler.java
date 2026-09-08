package dev.buildpali.gui.platform.fabric.v1_21_1.client.menu;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;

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
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";

    public static String[] getMenuTitles() {
        return new String[]{
            Text.translatable("gui.menu.tools").getString(),
            Text.translatable("gui.menu.creative").getString(),
            Text.translatable("gui.menu.window").getString(),
            Text.translatable("gui.menu.settings").getString()
        };
    }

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
        String[] menus = getMenuTitles();
        // 메뉴 바 클릭
        for (int i = 0; i < menus.length; i++) {
            int mx = MENU_X + (i * MENU_SPACING);
            int textWidth = textRenderer.getWidth(menus[i]);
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
            boolean inMenuBar = mouseX >= MENU_X && mouseX < MENU_X + (MENU_SPACING * menus.length) &&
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
                ? new String[]{
                    Text.translatable("gui.menu.item.property_editor").getString(),
                    Text.translatable("gui.menu.item.nbt_editor").getString(),
                    Text.translatable("gui.menu.item.recipe_viewer").getString(),
                    Text.translatable("gui.menu.item.entity_manager").getString(),
                    Text.translatable("gui.menu.item.monitoring").getString()
                }
                : new String[]{
                    Text.translatable("gui.menu.item.property_editor").getString(),
                    Text.translatable("gui.menu.item.nbt_editor").getString(),
                    Text.translatable("gui.menu.item.recipe_viewer").getString(),
                    Text.translatable("gui.menu.item.entity_manager").getString()
                };
            case 1 -> new String[]{
                Text.translatable("gui.menu.item.block_history").getString(),
                Text.translatable("gui.menu.item.state_inspector").getString(),
                Text.translatable("gui.menu.item.viewport_3d").getString(),
                Text.translatable("gui.menu.item.gradient_builder").getString(),
                Text.translatable("gui.menu.item.palette_manager").getString(),
                Text.translatable("gui.menu.item.color_filter").getString(),
                Text.translatable("gui.menu.item.custom_collection").getString(),
                Text.translatable("gui.menu.item.property_filter").getString()
            };
            case 2 -> new String[]{
                Text.translatable("gui.menu.item.inventory").getString(),
                Text.translatable("gui.menu.item.creative").getString(),
                Text.translatable("gui.menu.item.functional_blocks").getString()
            };
            case 3 -> new String[]{
                Text.translatable("gui.menu.item.gui_settings").getString(),
                Text.translatable("gui.menu.item.key_bindings").getString(),
                Text.translatable("gui.menu.item.theme").getString()
            };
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
