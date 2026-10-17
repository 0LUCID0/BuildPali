package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.creative.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.inventory.PlayerInventoryRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;

/**
 * 패널 콘텐츠 렌더러 - 퍼사드 패턴
 *
 * 단일 책임 원칙(SRP)을 준수하여 리팩토링됨:
 * - 크리에이티브 검색 입력 및 플레이어 인벤토리 손 교체 인터랙션 위임
 */
@Environment(EnvType.CLIENT)
public class PanelContentRenderer {

    private static final CreativeCategoryManager categoryManager = new CreativeCategoryManager();
    private static final CreativeSearchManager searchManager = new CreativeSearchManager(categoryManager);
    private static final CreativeInventoryHandler creativeHandler =
        new CreativeInventoryHandler(categoryManager, searchManager, new EnhancedFeaturePanelManager());

    private static final PlayerInventoryRenderer playerInventoryRenderer = new PlayerInventoryRenderer();

    public static void setStateManager(GuiStateManager stateManager) {
        playerInventoryRenderer.setStateManager(stateManager);
    }

    public static void handleCreativeSearchInput(String character) {
        if (character.equals("\b")) {
            creativeHandler.handleBackspace();
        } else if (character.length() == 1 && Character.isLetterOrDigit(character.charAt(0))) {
            creativeHandler.handleSearchInput(character.toLowerCase());
        }
    }

    public static void clearCreativeSearch() {
        creativeHandler.clearSearch();
    }

    public static boolean handleHandSwapButtonClick(double mouseX, double mouseY,
                                                   int offhandSlotX, int offhandSlotY) {
        return playerInventoryRenderer.handleHandSwapButtonClick(mouseX, mouseY,
            offhandSlotX, offhandSlotY);
    }

    public static boolean isCreativeSearchActive() {
        return searchManager.isSearching();
    }
}
