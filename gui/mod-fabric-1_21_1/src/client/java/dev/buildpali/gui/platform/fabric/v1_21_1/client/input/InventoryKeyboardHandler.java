package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * 인벤토리 및 핫바 키보드/단축키 핸들러 (InventoryKeyboardHandler)
 * 책임: 핫바 슬롯 선택, 슬롯 스왑, Ctrl+X/C/V 클립보드 스택, Q키 아이템 드롭 조작 전담
 */
public final class InventoryKeyboardHandler {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;

    public InventoryKeyboardHandler(MinecraftClient client, GuiStateManager stateManager) {
        this.client = client;
        this.stateManager = stateManager;
    }

    /**
     * 핫바 및 슬롯 관련 키 입력 처리
     */
    public boolean handleInventoryKeyPress(int keyCode, int scanCode, int modifiers) {
        if (client == null || client.player == null) return false;

        // 1. Ctrl+X, C, V 단축키 (포커싱된 슬롯 대상)
        if (Screen.hasControlDown()) {
            int focusedSlot = InventoryClickHandler.getFocusedSlot();

            if (focusedSlot >= 0) {
                ItemStack slotStack = client.player.getInventory().getStack(focusedSlot);

                // Ctrl+X: 잘라내기
                if (keyCode == GLFW.GLFW_KEY_X) {
                    if (!slotStack.isEmpty()) {
                        stateManager.dragState.set(slotStack.copy());
                        client.player.getInventory().setStack(focusedSlot, ItemStack.EMPTY);
                    }
                    return true;
                }

                // Ctrl+C: 복사
                if (keyCode == GLFW.GLFW_KEY_C) {
                    if (!slotStack.isEmpty()) {
                        ItemStack copied = slotStack.copy();
                        copied.setCount(copied.getMaxCount());
                        stateManager.dragState.set(copied);
                    }
                    return true;
                }

                // Ctrl+V: 붙여넣기
                if (keyCode == GLFW.GLFW_KEY_V) {
                    if (!stateManager.dragState.isEmpty()) {
                        ItemStack toPaste = stateManager.dragState.getStack().copy();
                        client.player.getInventory().setStack(focusedSlot, toPaste);
                    }
                    return true;
                }
            }
        }

        // 2. Q 키: 아이템 버리기 (포커싱 기준)
        if (keyCode == GLFW.GLFW_KEY_Q) {
            int focusedSlot = InventoryClickHandler.getFocusedSlot();
            int targetSlot = focusedSlot >= 0
                ? focusedSlot
                : client.player.getInventory().selectedSlot;

            ItemStack targetStack = client.player.getInventory().getStack(targetSlot);

            if (!targetStack.isEmpty()) {
                boolean dropAll = Screen.hasControlDown();

                if (dropAll) {
                    client.player.dropItem(targetStack, true);
                    client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                } else {
                    ItemStack toDrop = targetStack.copy();
                    toDrop.setCount(1);
                    client.player.dropItem(toDrop, true);
                    targetStack.decrement(1);
                    if (targetStack.isEmpty()) {
                        client.player.getInventory().setStack(targetSlot, ItemStack.EMPTY);
                    }
                }
                return true;
            }
        }

        // 3. 핫바 슬롯 선택 및 스왑 (1-9 키 / Keypad 1-9)
        int hotbarSlot = -1;
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            hotbarSlot = keyCode - GLFW.GLFW_KEY_1; // 0-8
        } else if (keyCode >= GLFW.GLFW_KEY_KP_1 && keyCode <= GLFW.GLFW_KEY_KP_9) {
            hotbarSlot = keyCode - GLFW.GLFW_KEY_KP_1; // 0-8
        } else if (keyCode >= 97 && keyCode <= 105) {
            hotbarSlot = keyCode - 97; // 0-8 (legacy fallback)
        }

        if (hotbarSlot >= 0 && hotbarSlot <= 8) {
            int focusedSlot = InventoryClickHandler.getFocusedSlot();
            if (focusedSlot >= 0) {
                swapInventoryWithHotbar(focusedSlot, hotbarSlot);
                if (focusedSlot < 0 || focusedSlot > 8) {
                    client.player.getInventory().selectedSlot = hotbarSlot;
                }
                return true;
            } else {
                client.player.getInventory().selectedSlot = hotbarSlot;
                return true;
            }
        }

        return false;
    }

    /**
     * 인벤토리 슬롯과 핫바 슬롯 스왑
     */
    public void swapInventoryWithHotbar(int inventorySlot, int hotbarSlot) {
        if (client == null || client.player == null) return;

        ItemStack inventoryStack = client.player.getInventory().getStack(inventorySlot);
        ItemStack hotbarStack = client.player.getInventory().getStack(hotbarSlot);

        ItemStack temp = inventoryStack.copy();
        client.player.getInventory().setStack(inventorySlot, hotbarStack.copy());
        client.player.getInventory().setStack(hotbarSlot, temp);

        client.player.getInventory().selectedSlot = hotbarSlot;
        InventoryClickHandler.clearFocus();
    }

    /**
     * 핫바 슬롯 클릭 처리 (활성 슬롯 선택)
     */
    public boolean handleHotbarSlotClick(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (client == null || client.player == null || tabManagers == null) return false;

        if (InventoryClickHandler.getFocusedSlot() >= 0) {
            return false;
        }

        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    int inventoryStartX = panel.x + 10;
                    int SLOT_SIZE = 18;
                    int hotbarY = panel.y + 98 + 12;

                    for (int i = 0; i < 9; i++) {
                        int slotX = inventoryStartX + (i * (SLOT_SIZE + 4));
                        if (mouseX >= slotX && mouseX < slotX + SLOT_SIZE &&
                            mouseY >= hotbarY && mouseY < hotbarY + SLOT_SIZE) {
                            client.player.getInventory().selectedSlot = i;
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }
}
