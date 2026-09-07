package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.DockablePanel;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.GuiStateManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.tab.TabManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 인벤토리 드래그 분배 핸들러 (InventoryDragSplitHandler)
 * 책임: 마우스 좌클릭(균등 분배) / 우클릭(1개씩 분배) 드래그 시 슬롯 간 실시간 분배 계산 및 취소 복원 전담
 */
public final class InventoryDragSplitHandler {

    private final MinecraftClient client;
    private final GuiStateManager stateManager;

    public InventoryDragSplitHandler(MinecraftClient client, GuiStateManager stateManager) {
        this.client = client;
        this.stateManager = stateManager;
    }

    public boolean handleInventoryDragSplit(double mouseX, double mouseY, int button,
                                            List<TabManager> tabManagers) {
        if (button != 0 && button != 1) {
            return false;
        }

        if (stateManager.dragState.isEmpty()) {
            return false;
        }

        // 드래그 시작 전: 슬롯을 찾아야 함
        if (stateManager.dragStartSlotForSplit == -1) {
            int slot = getInventorySlotUnderMouse(mouseX, mouseY, tabManagers);
            if (slot == -1 || slot == 41) {
                return false; // 드래그 시작할 슬롯이 없으면 종료
            }

            // 드래그 시작
            stateManager.dragStartSlotForSplit = slot;
            stateManager.dragEndSlotForPreview = slot;
            stateManager.dragButton = button; // 버튼 저장 (0=좌클릭, 1=우클릭)
            stateManager.dragBackupStack = stateManager.dragState.getStack().copy();
            stateManager.dragOriginalSlots.clear();
            if (client != null && client.player != null) {
                stateManager.dragOriginalSlots.put(slot, client.player.getInventory().getStack(slot).copy());
            }
            return true;
        }

        // 드래그 중: 계속 진행
        if (client != null && client.player != null) {
            int slot = getInventorySlotUnderMouse(mouseX, mouseY, tabManagers);

            // 슬롯이 유효하면 (범위 내)
            if (slot != -1 && slot != 41) {
                // 새로운 슬롯을 방문한 경우
                if (slot != stateManager.dragEndSlotForPreview) {
                    stateManager.dragEndSlotForPreview = slot;

                    // 이미 방문하지 않은 슬롯이면 기록
                    if (!stateManager.dragOriginalSlots.containsKey(slot)) {
                        stateManager.dragOriginalSlots.put(slot, client.player.getInventory().getStack(slot).copy());
                    }
                }
            }

            // 실시간 분배: 현재까지 방문한 슬롯들에 아이템 분배
            applyDragSplitRealtime();
            return true;
        }

        return false;
    }

    /**
     * 드래그 중 실시간으로 아이템 분배
     * 마인크래프트 표준:
     * - 좌클릭 드래그 (button 0): 아이템을 슬롯들에 균등하게 분배
     * - 우클릭 드래그 (button 1): 각 슬롯에 1개씩 배치
     */
    public void applyDragSplitRealtime() {
        if (client == null || client.player == null) return;
        if (stateManager.dragBackupStack.isEmpty()) return;

        List<Integer> collectedSlots = new ArrayList<>(stateManager.dragOriginalSlots.keySet());
        if (collectedSlots.isEmpty()) return;

        int totalItems = stateManager.dragBackupStack.getCount();
        int maxStackSize = stateManager.dragBackupStack.getMaxCount();

        // 우클릭 드래그 (button == 1): 각 슬롯에 1개씩
        if (stateManager.dragButton == 1) {
            int placedCount = 0;
            Set<Integer> visitedSlots = new HashSet<>();

            for (int slot : collectedSlots) {
                if (placedCount >= totalItems) break;
                if (visitedSlots.contains(slot)) {
                    continue;
                }
                visitedSlots.add(slot);

                ItemStack original = stateManager.dragOriginalSlots.get(slot);
                if (original == null) continue;

                // 원본 상태에서 계산: original + 1개
                if (original.isEmpty()) {
                    ItemStack placed = stateManager.dragBackupStack.copy();
                    placed.setCount(1);
                    client.player.getInventory().setStack(slot, placed);
                    placedCount++;
                } else if (ItemStack.areItemsAndComponentsEqual(original, stateManager.dragBackupStack)) {
                    int newCount = Math.min(original.getCount() + 1, original.getMaxCount());
                    if (newCount > original.getCount()) {
                        ItemStack newStack = stateManager.dragBackupStack.copy();
                        newStack.setCount(newCount);
                        client.player.getInventory().setStack(slot, newStack);
                        placedCount++;
                    } else {
                        client.player.getInventory().setStack(slot, original.copy());
                    }
                } else {
                    client.player.getInventory().setStack(slot, original.copy());
                }
            }

            int remaining = totalItems - placedCount;
            if (remaining > 0) {
                ItemStack drag = stateManager.dragBackupStack.copy();
                drag.setCount(remaining);
                stateManager.dragState.set(drag);
            } else {
                stateManager.dragState.clear();
            }
            return;
        }

        // 좌클릭 드래그 (button == 0): 동적 균등 분배
        int slotCount = collectedSlots.size();
        int itemsPerSlot = totalItems / slotCount;
        int remainingItems = totalItems % slotCount;

        int totalPlaced = 0;
        Set<Integer> visitedSlots = new HashSet<>();

        for (int i = 0; i < collectedSlots.size(); i++) {
            int slot = collectedSlots.get(i);

            if (visitedSlots.contains(slot)) {
                continue;
            }
            visitedSlots.add(slot);

            ItemStack original = stateManager.dragOriginalSlots.get(slot);
            if (original == null) continue;

            int itemsToPlace = itemsPerSlot + (i == collectedSlots.size() - 1 ? remainingItems : 0);

            if (original.isEmpty()) {
                int actualCount = Math.min(itemsToPlace, maxStackSize);
                if (actualCount > 0) {
                    ItemStack placed = stateManager.dragBackupStack.copy();
                    placed.setCount(actualCount);
                    client.player.getInventory().setStack(slot, placed);
                    totalPlaced += actualCount;
                }
            } else if (ItemStack.areItemsAndComponentsEqual(original, stateManager.dragBackupStack)) {
                int newCount = original.getCount() + itemsToPlace;
                int cappedCount = Math.min(newCount, maxStackSize);
                int actualPlaced = cappedCount - original.getCount();

                ItemStack newStack = stateManager.dragBackupStack.copy();
                newStack.setCount(cappedCount);
                client.player.getInventory().setStack(slot, newStack);
                totalPlaced += actualPlaced;
            }
        }

        int cursorRemaining = totalItems - totalPlaced;
        if (cursorRemaining > 0) {
            ItemStack drag = stateManager.dragBackupStack.copy();
            drag.setCount(cursorRemaining);
            stateManager.dragState.set(drag);
        } else {
            stateManager.dragState.clear();
        }
    }

    public void applyDragSplit() {
        stateManager.resetDragState();
    }

    /**
     * 드래그 분배 취소 (ESC 키 또는 우클릭)
     */
    public void cancelDragSplit() {
        if (stateManager.dragStartSlotForSplit != -1 && client != null && client.player != null) {
            for (Map.Entry<Integer, ItemStack> entry : stateManager.dragOriginalSlots.entrySet()) {
                client.player.getInventory().setStack(entry.getKey(), entry.getValue().copy());
            }
            stateManager.dragState.set(stateManager.dragBackupStack.copy());
            resetDragState();
        }
    }

    public void resetDragState() {
        stateManager.dragStartSlotForSplit = -1;
        stateManager.dragEndSlotForPreview = -1;
        stateManager.dragButton = -1;
        stateManager.dragBackupStack = ItemStack.EMPTY;
        stateManager.dragOriginalSlots.clear();
    }

    public int getInventorySlotUnderMouse(double mouseX, double mouseY, List<TabManager> tabManagers) {
        if (tabManagers == null) return -1;
        for (TabManager manager : tabManagers) {
            if (manager != null) {
                DockablePanel panel = manager.getActivePanel();
                if (panel != null && panel.panelType == DockablePanel.PanelType.INVENTORY) {
                    int slot = panel.getClickedSlot(mouseX, mouseY);
                    if (slot != -1) {
                        return slot;
                    }
                }
            }
        }
        return -1;
    }
}
