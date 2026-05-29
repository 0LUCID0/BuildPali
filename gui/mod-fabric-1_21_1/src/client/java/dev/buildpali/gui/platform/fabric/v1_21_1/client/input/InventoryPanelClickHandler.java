package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.ItemPropertiesPanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.PanelContentRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

/**
 * 인벤토리 패널 클릭 핸들러
 * 책임: 인벤토리 슬롯 및 휠 클릭 처리
 */
public class InventoryPanelClickHandler {

    /**
     * 인벤토리 슬롯 클릭 처리
     */
    public static boolean handleInventorySlotClicks(double mouseX, double mouseY, boolean isRightClick,
                                                   TabManager[] managers,
                                                   MinecraftClient client,
                                                   GuiStateManager stateManager,
                                                   Runnable lockMouseCallback,
                                                   FocusSetter focusSetter) {
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY &&
                    client != null && client.player != null) {

                    // 손바꾸기 버튼 클릭 처리
                    int offhandButtonX = panel.x + 5 - 63;
                    int offhandButtonY = panel.y + 5 + 179 + 10;
                    if (PanelContentRenderer.handleHandSwapButtonClick(mouseX, mouseY, offhandButtonX, offhandButtonY)) {
                        focusSetter.setAllFocused(false);
                        manager.setFocused(true);
                        return true;
                    }

                    int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
                    if (clickedSlot != -1) {
                        focusSetter.setAllFocused(false);
                        manager.setFocused(true);

                        // Ctrl+클릭: 포커싱 + 속성 패널 열기/업데이트
                        if (net.minecraft.client.gui.screen.Screen.hasControlDown()) {
                            InventoryClickHandler.setFocusedSlot(clickedSlot);

                            // ========== ItemPropertiesPanel 열기 (도구 방식: 도킹 패널에 맞춤) ==========
                            if (clickedSlot != 41) {
                                ItemStack clickedItem = client.player.getInventory().getStack(clickedSlot);

                                // 속성 패널(PROPERTIES) 찾기
                                DockablePanel propertiesPanel = findPropertiesPanel(managers);
                                if (propertiesPanel != null) {
                                    // 도킹 패널 위치/크기에 맞춤 (도구 방식)
                                    ItemPropertiesPanel.showWithSize(
                                        propertiesPanel.x, propertiesPanel.y,
                                        propertiesPanel.width, propertiesPanel.height,
                                        clickedItem, clickedSlot);
                                } else {
                                    // 속성 패널을 찾지 못하면 화면 중앙에 표시 (폴백)
                                    int panelX = (client.currentScreen.width - 400) / 2;
                                    int panelY = (client.currentScreen.height - 600) / 2;
                                    ItemPropertiesPanel.show(panelX, panelY, clickedItem, clickedSlot);
                                }
                            }
                            return true;
                        }

                        // Shift 클릭 시 빠른 이동 (마인크래프트 표준)
                        if (net.minecraft.client.gui.screen.Screen.hasShiftDown()) {
                            return handleShiftClick(clickedSlot, client, stateManager);
                        }

                        // 일반 클릭: 아이템 들기/놓기 + 더블클릭 모으기
                        // MouseClickHandler로 위임하여 처리
                        return MouseClickHandler.handleInventorySlotClick(panel, mouseX, mouseY, isRightClick,
                            client, stateManager, lockMouseCallback);
                    } else if (panel.isMouseOver(mouseX, mouseY)) {
                        // 패널의 빈 공간 클릭 시 포커싱 해제
                        InventoryClickHandler.clearFocus();
                        focusSetter.setAllFocused(false);
                        manager.setFocused(true);
                    }
                }
            }
        }
        return false;
    }

    /**
     * Shift+클릭 빠른 이동 처리
     *
     * 마인크래프트 표준 동작:
     * - 핫바(0-8) 클릭 → 방어구면 장착, 아니면 인벤토리로 이동
     * - 인벤토리(9-35) 클릭 → 방어구면 장착, 아니면 핫바로 이동
     * - 방어구 슬롯(36-39) 클릭 → 인벤토리로 이동
     * - 오프핸드(40) 클릭 → 인벤토리로 이동
     */
    private static boolean handleShiftClick(int clickedSlot, MinecraftClient client, GuiStateManager stateManager) {
        if (client == null || client.player == null) return false;

        ItemStack clickedStack = client.player.getInventory().getStack(clickedSlot);
        if (clickedStack.isEmpty()) return false;

        // 방어구 슬롯 (36-39) 또는 오프핸드(40) → 인벤토리로 이동
        if (clickedSlot >= 36 && clickedSlot <= 40) {
            return moveItemToInventory(clickedSlot, clickedStack, client);
        }

        // 핫바(0-8) 또는 인벤토리(9-35) → 방어구면 장착 시도
        if (clickedSlot >= 0 && clickedSlot < 36) {
            // 방어구 아이템인지 확인하고 장착 시도
            if (clickedStack.getItem() instanceof net.minecraft.item.ArmorItem) {
                if (equipArmor(clickedSlot, clickedStack, client)) {
                    return true;
                }
            }

            // 방어구가 아니거나 장착 실패 시 기본 이동
            if (clickedSlot >= 0 && clickedSlot < 9) {
                // 핫바 → 인벤토리
                return moveItemToInventory(clickedSlot, clickedStack, client);
            } else {
                // 인벤토리 → 핫바
                return moveItemToHotbar(clickedSlot, clickedStack, client);
            }
        }

        return false;
    }

    /**
     * 방어구 빠른 장착
     */
    private static boolean equipArmor(int sourceSlot, ItemStack armorStack, MinecraftClient client) {
        if (!(armorStack.getItem() instanceof net.minecraft.item.ArmorItem armorItem)) {
            return false;
        }

        // 방어구 타입에 따라 슬롯 결정
        int armorSlot = switch (armorItem.getType()) {
            case HELMET -> 39;      // 머리
            case CHESTPLATE -> 38;  // 가슴
            case LEGGINGS -> 37;    // 다리
            case BOOTS -> 36;       // 발
            default -> -1;
        };

        if (armorSlot == -1) return false;

        ItemStack currentArmor = client.player.getInventory().getStack(armorSlot);

        // 방어구 슬롯이 비어있으면 장착
        if (currentArmor.isEmpty()) {
            client.player.getInventory().setStack(armorSlot, armorStack.copy());
            client.player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
            return true;
        }
        // 이미 장착된 방어구가 있으면 교체
        else {
            ItemStack temp = currentArmor.copy();
            client.player.getInventory().setStack(armorSlot, armorStack.copy());
            client.player.getInventory().setStack(sourceSlot, temp);
            return true;
        }
    }

    /**
     * 아이템을 인벤토리로 이동
     */
    private static boolean moveItemToInventory(int sourceSlot, ItemStack sourceStack, MinecraftClient client) {
        // 인벤토리 슬롯 (9-35) 스캔하여 빈 슬롯 찾기
        for (int targetSlot = 9; targetSlot < 36; targetSlot++) {
            ItemStack targetStack = client.player.getInventory().getStack(targetSlot);

            // 빈 슬롯 발견 → 전체 이동
            if (targetStack.isEmpty()) {
                client.player.getInventory().setStack(targetSlot, sourceStack.copy());
                client.player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                return true;
            }
            // 같은 아이템 → 스택 합치기
            else if (ItemStack.areItemsAndComponentsEqual(targetStack, sourceStack)) {
                int space = targetStack.getMaxCount() - targetStack.getCount();
                if (space > 0) {
                    int toMove = Math.min(space, sourceStack.getCount());
                    targetStack.increment(toMove);
                    sourceStack.decrement(toMove);
                    client.player.getInventory().setStack(targetSlot, targetStack);
                    if (sourceStack.isEmpty()) {
                        client.player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                    } else {
                        client.player.getInventory().setStack(sourceSlot, sourceStack);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 아이템을 핫바로 이동
     */
    private static boolean moveItemToHotbar(int sourceSlot, ItemStack sourceStack, MinecraftClient client) {
        // 핫바 슬롯 (0-8) 스캔하여 빈 슬롯 찾기
        for (int targetSlot = 0; targetSlot < 9; targetSlot++) {
            ItemStack targetStack = client.player.getInventory().getStack(targetSlot);

            // 빈 슬롯 발견 → 전체 이동
            if (targetStack.isEmpty()) {
                client.player.getInventory().setStack(targetSlot, sourceStack.copy());
                client.player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                return true;
            }
            // 같은 아이템 → 스택 합치기
            else if (ItemStack.areItemsAndComponentsEqual(targetStack, sourceStack)) {
                int space = targetStack.getMaxCount() - targetStack.getCount();
                if (space > 0) {
                    int toMove = Math.min(space, sourceStack.getCount());
                    targetStack.increment(toMove);
                    sourceStack.decrement(toMove);
                    client.player.getInventory().setStack(targetSlot, targetStack);
                    if (sourceStack.isEmpty()) {
                        client.player.getInventory().setStack(sourceSlot, ItemStack.EMPTY);
                    } else {
                        client.player.getInventory().setStack(sourceSlot, sourceStack);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 인벤토리 휠클릭 처리
     */
    public static boolean handleInventoryWheelClick(double mouseX, double mouseY,
                                                   TabManager[] managers,
                                                   MinecraftClient client,
                                                   GuiStateManager stateManager) {
        for (TabManager manager : managers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY &&
                    client != null && client.player != null) {
                    int clickedSlot = panel.getClickedSlot(mouseX, mouseY);
                    if (clickedSlot != -1 && clickedSlot != 41) {
                        ItemStack slotStack = client.player.getInventory().getStack(clickedSlot);
                        if (!slotStack.isEmpty()) {
                            ItemStack pickedUp = slotStack.copy();
                            pickedUp.setCount(pickedUp.getMaxCount());
                            stateManager.dragState.set(pickedUp);
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    /**
     * 속성 패널(PROPERTIES 타입) 찾기
     */
    private static DockablePanel findPropertiesPanel(TabManager[] managers) {
        for (TabManager manager : managers) {
            if (manager != null) {
                for (TabManager.Tab tab : manager.getTabs()) {
                    if (tab.panel != null && tab.panel.panelType == DockablePanel.PanelType.PROPERTIES) {
                        return tab.panel;
                    }
                }
            }
        }
        return null;
    }

    @FunctionalInterface
    public interface FocusSetter {
        void setAllFocused(boolean focused);
    }
}





