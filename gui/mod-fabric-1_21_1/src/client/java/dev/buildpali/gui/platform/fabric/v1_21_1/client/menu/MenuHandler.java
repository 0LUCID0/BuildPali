package dev.buildpali.gui.platform.fabric.v1_21_1.client.menu;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.RenderingModule;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIAnimationManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UIThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 메뉴 바 및 드롭다운 메뉴 처리
 */
public class MenuHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-menu-handler");
    private static final String DEV_MONITORING_PROPERTY = "buildpali.gui.debugConsole";

    private final GuiStateManager guiStateManager;
    private int lastOpenedMenuIndex = -1;
    private boolean fadeInCompletedForCurrentMenu = false;

    public MenuHandler(GuiStateManager guiStateManager) {
        this.guiStateManager = guiStateManager;
    }

    /**
     * 메뉴 바 렌더링 (Axiom 스타일)
     */
    public void renderMenuBar(DrawContext context, int mouseX, int mouseY, TextRenderer textRenderer, int screenWidth) {
        int menuX = 10;
        int menuY = 5;  // 상단에 여백
        int menuSpacing = 80;

        // 메뉴바 높이
        int barHeight = 44; // UIThemeManager.Height.MENU_BAR

        // toolbar 배경은 BuildPaliOwoMainScreen에서 이미 렌더링하므로 여기서는 스킵

        String[] menus = MenuBarClickHandler.getMenuTitles();

        for (int i = 0; i < menus.length; i++) {
            int mx = menuX + (i * menuSpacing);
            int textWidth = textRenderer.getWidth(menus[i]);
            int itemWidth = textWidth + 16;
            int itemHeight = 28;
            int itemY = menuY;

            boolean isHovered = mouseX >= mx && mouseX < mx + itemWidth &&
                              mouseY >= itemY && mouseY < itemY + itemHeight;
            boolean isActive = guiStateManager.openedMenuIndex == i;

            if (guiStateManager.openedMenuIndex != -1 && isHovered && !isActive) {
                guiStateManager.openedMenuIndex = i;
                lastOpenedMenuIndex = -1;
                fadeInCompletedForCurrentMenu = false;
            }

            // 활성 메뉴 하단 강조선만 표시 (배경색 제거)
            if (isActive) {
                context.fill(mx, itemY + itemHeight + 2, mx + itemWidth, itemY + itemHeight + 4, UIThemeManager.getColor("primary"));
            }

            // 호버 시 텍스트 색상 변경
            int textColor = (isHovered || isActive) ? UIThemeManager.getColor("primary") : UIThemeManager.getColor("text_primary");
            int textX = mx + 8;
            int textY = itemY + (itemHeight - 8) / 2;
            context.drawTextWithShadow(textRenderer, menus[i], textX, textY, textColor);
        }

        // 드롭다운 메뉴 렌더링
        if (guiStateManager.openedMenuIndex != -1) {
            if (lastOpenedMenuIndex != guiStateManager.openedMenuIndex) {
                lastOpenedMenuIndex = guiStateManager.openedMenuIndex;
                fadeInCompletedForCurrentMenu = false;
                String menuAnimationKey = "menu_" + guiStateManager.openedMenuIndex;
                UIAnimationManager.startFadeIn(menuAnimationKey, UIThemeManager.Animation.FADE_FAST);
            }
            renderDropdownMenu(context, menuX + (guiStateManager.openedMenuIndex * menuSpacing), menuY + barHeight,
                             guiStateManager.openedMenuIndex, mouseX, mouseY, textRenderer);
        } else {
            lastOpenedMenuIndex = -1;
            fadeInCompletedForCurrentMenu = false;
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

        String menuAnimationKey = "menu_" + menuIndex;

        // 페이드 값 계산
        float fadeAlpha = fadeInCompletedForCurrentMenu ? 1.0f : RenderingModule.getAnimationFade(menuAnimationKey);
        if (!fadeInCompletedForCurrentMenu && !RenderingModule.isAnimating(menuAnimationKey) && fadeAlpha >= 1.0f) {
            fadeInCompletedForCurrentMenu = true;
        }
        int alphaByte = (int) (fadeAlpha * 255);

        // ========== 1단계: 메뉴 영역을 완전 불투명 배경으로 먼저 채움 (패널 텍스트 완전 차단) ==========
        int bgColor = UIThemeManager.getColor("surface");
        int borderColor = UIThemeManager.getColor("border");

        // 배경색을 완전 불투명하게 설정 (알파 = 255)
        int opaqueBgColor = 0xFF000000 | (bgColor & 0x00FFFFFF);

        // 메뉴 영역 전체를 불투명 배경으로 채움 (패널 텍스트가 이 위로 올라올 수 없음)
        context.fill(x, y, x + menuWidth, y + menuHeight, opaqueBgColor);

        // ========== 2단계: 페이드 효과용 반투명 오버레이 (선택사항) ==========
        if (fadeAlpha < 1.0f) {
            int overlayAlpha = (int) ((1.0f - fadeAlpha) * 100);
            int fadeOverlay = (overlayAlpha << 24);
            context.fill(x, y, x + menuWidth, y + menuHeight, fadeOverlay);
        }

        // 메뉴 테두리 (간단한 선만)
        context.fill(x, y - 1, x + menuWidth, y, borderColor);           // 위
        context.fill(x, y + menuHeight, x + menuWidth, y + menuHeight + 1, borderColor); // 아래
        context.fill(x - 1, y, x, y + menuHeight, borderColor);         // 왼쪽
        context.fill(x + menuWidth, y, x + menuWidth + 1, y + menuHeight, borderColor); // 오른쪽

        // 메뉴 아이템
        for (int i = 0; i < menuItems.length; i++) {
            int itemY = y + itemPaddingY + (i * itemHeight);
            boolean isHovered = mouseX >= x && mouseX < x + menuWidth &&
                              mouseY >= itemY && mouseY < itemY + itemHeight;

            if (isHovered) {
                int hoverColor = UIThemeManager.getColor("surface_variant");
                context.fill(x + 1, itemY, x + menuWidth - 1, itemY + itemHeight, hoverColor);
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
                UIThemeManager.getThemeToggleIcon() + " " + UIThemeManager.getThemeName()
            };
            default -> new String[0];
        };
    }

    private boolean isDebugConsoleEnabled() {
        return Boolean.getBoolean(DEV_MONITORING_PROPERTY);
    }

    /**
     * 메뉴 클릭 처리
     */
    public int getMenuBarClickedIndex(double mouseX, double mouseY) {
        int menuX = 10;
        int menuY = 0;
        int menuSpacing = 80;
        String[] menus = MenuBarClickHandler.getMenuTitles();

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
        int menuY = 44; // 메뉴바 높이 바로 아래
        int menuWidth = 160;
        int itemHeight = 32; // renderDropdownMenu와 동일
        int itemPaddingY = 4;

        String[] menuItems = getMenuItems(menuIndex);
        int menuHeight = menuItems.length * itemHeight + (itemPaddingY * 2);

        // 메뉴 범위 확인
        if (mouseX < menuX || mouseX >= menuX + menuWidth ||
            mouseY < menuY || mouseY >= menuY + menuHeight) {
            return -1;
        }

        // 아이템 확인
        for (int i = 0; i < menuItems.length; i++) {
            int itemY = menuY + itemPaddingY + (i * itemHeight);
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
