package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메뉴 바 및 드롭다운 메뉴 처리
 */
public class MenuHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-menu-handler");

    private final GuiStateManager guiStateManager;

    public MenuHandler(GuiStateManager guiStateManager) {
        this.guiStateManager = guiStateManager;
    }

    /**
     * 메뉴 바 렌더링 (Axiom 스타일)
     */
    public void renderMenuBar(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer) {
        int menuX = 10;
        int menuY = 10;
        int menuSpacing = 80;

        // 메뉴바 배경
        int barHeight = 44; // UIThemeManager.Height.MENU_BAR
        int bgColor = UIThemeManager.getColor("background");
        int borderColor = UIThemeManager.getColor("border");

        context.fill(0, 0, 800, barHeight, bgColor);
        context.fill(0, barHeight - 1, 800, barHeight, borderColor);

        String[] menus = {"도구", "창", "설정"};

        for (int i = 0; i < menus.length; i++) {
            int mx = menuX + (i * menuSpacing);
            int textWidth = textRenderer.getWidth(menus[i]);
            int itemWidth = textWidth + 16;
            int itemHeight = 32;
            int itemY = (barHeight - itemHeight) / 2;

            boolean isHovered = mouseX >= mx && mouseX < mx + itemWidth &&
                              mouseY >= itemY && mouseY < itemY + itemHeight;
            boolean isActive = guiStateManager.openedMenuIndex == i;

            // 메뉴 아이템 배경
            if (isHovered || isActive) {
                int hoverColor = isActive ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("surface_variant");
                context.fill(mx, itemY, mx + itemWidth, itemY + itemHeight, hoverColor);
            }

            // 활성 메뉴 하단 강조선
            if (isActive) {
                context.fill(mx, itemY + itemHeight - 3, mx + itemWidth, itemY + itemHeight, UIThemeManager.getColor("primary"));
            }

            int textColor = (isHovered || isActive) ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("text_primary");
            int textX = mx + 8;
            int textY = itemY + (itemHeight - 8) / 2;
            context.drawTextWithShadow(textRenderer, menus[i], textX, textY, textColor);
        }

        // 드롭다운 메뉴 렌더링
        if (guiStateManager.openedMenuIndex != -1) {
            renderDropdownMenu(context, menuX + (guiStateManager.openedMenuIndex * menuSpacing), menuY + barHeight,
                             guiStateManager.openedMenuIndex, mouseX, mouseY, textRenderer);
        }
    }

    /**
     * 드롭다운 메뉴 렌더링 (Axiom 스타일 + 애니메이션)
     */
    private void renderDropdownMenu(DrawContext context, int x, int y, int menuIndex,
                                   double mouseX, double mouseY, TextRenderer textRenderer) {
        int menuWidth = 160;
        int itemHeight = 32; // UIThemeManager.Height.BUTTON
        int itemPaddingY = 4;

        String[] menuItems = getMenuItems(menuIndex);
        int menuHeight = menuItems.length * itemHeight + (itemPaddingY * 2);

        // 메뉴 오픈 애니메이션 시작 (첫 번째 렌더링)
        String menuAnimationKey = "menu_" + menuIndex;
        if (!RenderingModule.isAnimating(menuAnimationKey) && guiStateManager.openedMenuIndex == menuIndex) {
            UIAnimationManager.startFadeIn(menuAnimationKey, UIThemeManager.Animation.FADE_FAST);
        }

        // 페이드 값 계산
        float fadeAlpha = RenderingModule.getAnimationFade(menuAnimationKey);
        int alphaByte = (int) (fadeAlpha * 255);

        // 메뉴 배경
        int bgColor = UIThemeManager.getColor("surface");
        int borderColor = UIThemeManager.getColor("border");
        int bgColorWithAlpha = (alphaByte << 24) | (bgColor & 0xFFFFFF);

        context.fill(x, y, x + menuWidth, y + menuHeight, bgColorWithAlpha);

        // 메뉴 테두리
        context.fill(x - 1, y - 1, x + menuWidth + 1, y, borderColor);
        context.fill(x - 1, y + menuHeight, x + menuWidth + 1, y + menuHeight + 1, borderColor);
        context.fill(x - 1, y, x, y + menuHeight, borderColor);
        context.fill(x + menuWidth, y, x + menuWidth + 1, y + menuHeight, borderColor);

        // 메뉴 아이템
        for (int i = 0; i < menuItems.length; i++) {
            int itemY = y + itemPaddingY + (i * itemHeight);
            boolean isHovered = mouseX >= x && mouseX < x + menuWidth &&
                              mouseY >= itemY && mouseY < itemY + itemHeight;

            if (isHovered) {
                int hoverColor = UIThemeManager.getColor("surface_variant");
                context.fill(x + 2, itemY, x + menuWidth - 2, itemY + itemHeight, hoverColor);
            }

            int textColor = isHovered ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("text_primary");
            int textX = x + 12;
            int textY = itemY + (itemHeight - 8) / 2;
            context.drawTextWithShadow(textRenderer, menuItems[i], textX, textY, textColor);
        }
    }

    /**
     * 메뉴 인덱스에 따른 메뉴 아이템 반환
     */
    private String[] getMenuItems(int menuIndex) {
        return switch (menuIndex) {
            case 0 -> new String[]{"속성 편집기", "NBT 편집기", "레시피 뷰어", "엔티티 관리"};
            case 1 -> new String[]{"인벤토리", "크리에이티브", "기능 블록"};
            case 2 -> new String[]{
                "GUI 설정",
                "키 바인딩",
                UIThemeManager.getThemeToggleIcon() + " " + UIThemeManager.getThemeName()
            };
            default -> new String[0];
        };
    }

    /**
     * 메뉴 클릭 처리
     */
    public int getMenuBarClickedIndex(double mouseX, double mouseY) {
        int menuX = 10;
        int menuY = 10;
        int menuSpacing = 80;
        String[] menus = {"도구", "창", "설정"};

        for (int i = 0; i < menus.length; i++) {
            int mx = menuX + (i * menuSpacing);
            int textWidth = 50; // 대략적인 텍스트 너비
            if (mouseX >= mx && mouseX < mx + textWidth + 10 &&
                mouseY >= menuY && mouseY < menuY + 20) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 드롭다운 메뉴 아이템 클릭 처리
     */
    public int getDropdownMenuClickedItem(double mouseX, double mouseY, int menuIndex) {
        if (guiStateManager.openedMenuIndex == -1) {
            return -1;
        }

        int menuX = 10 + (guiStateManager.openedMenuIndex * 80);
        int menuY = 30;
        int menuWidth = 150;
        int itemHeight = 20;

        String[] menuItems = getMenuItems(menuIndex);
        int menuHeight = menuItems.length * itemHeight + 4;

        // 메뉴 범위 확인
        if (mouseX < menuX || mouseX >= menuX + menuWidth ||
            mouseY < menuY || mouseY >= menuY + menuHeight) {
            return -1;
        }

        // 아이템 확인
        for (int i = 0; i < menuItems.length; i++) {
            int itemY = menuY + 2 + (i * itemHeight);
            if (mouseY >= itemY && mouseY < itemY + itemHeight) {
                return i;
            }
        }

        return -1;
    }

    /**
     * 메뉴 토글
     */
    public void toggleMenu(int menuIndex) {
        guiStateManager.openedMenuIndex = (guiStateManager.openedMenuIndex == menuIndex) ? -1 : menuIndex;
    }

    /**
     * 메뉴 닫기
     */
    public void closeMenu() {
        guiStateManager.openedMenuIndex = -1;
    }
}

