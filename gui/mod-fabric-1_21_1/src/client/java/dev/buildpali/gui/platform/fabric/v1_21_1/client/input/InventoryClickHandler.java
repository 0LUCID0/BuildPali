package dev.buildpali.gui.platform.fabric.v1_21_1.client.input;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory.InventoryCollectHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory.InventoryQuickMoveHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.inventory.InventorySlotClipboard;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리 클릭 디스패처 - 통합 인벤토리 시스템 상호작용
 * 단일 책임 원칙(SRP)에 따라 세부 알고리즘을 독립 서브모듈로 위임하고,
 * 마우스 슬롯 클릭 이벤트 분배 및 포커스 상태 관리를 전담합니다.
 *
 * 슬롯 매핑:
 * - 0-8: 핫바
 * - 9-35: 인벤토리
 * - 36: 발 (마네킹)
 * - 37: 다리 (마네킹)
 * - 38: 가슴 (마네킹)
 * - 39: 머리 (마네킹)
 * - 40: 왼손
 * - 41: 삭제칸 (가상 슬롯)
 */
@Environment(EnvType.CLIENT)
public class InventoryClickHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory");

    // 포커싱된 슬롯
    private static int focusedSlot = -1;

    public static int getFocusedSlot() {
        return focusedSlot;
    }

    public static void setFocusedSlot(int slot) {
        focusedSlot = slot;
        LOGGER.debug("Focused slot: {}", slot);
    }

    public static void clearFocus() {
        focusedSlot = -1;
    }

    // ========== Clipboard Delegation ==========

    public static void cutItem(PlayerEntity player, int slotIndex) {
        InventorySlotClipboard.cutItem(player, slotIndex);
    }

    public static void copyItem(PlayerEntity player, int slotIndex) {
        InventorySlotClipboard.copyItem(player, slotIndex);
    }

    public static void pasteItem(PlayerEntity player, int slotIndex) {
        InventorySlotClipboard.pasteItem(player, slotIndex);
    }

    public static void duplicateItem(PlayerEntity player, int slotIndex) {
        InventorySlotClipboard.duplicateItem(player, slotIndex);
    }

    public static void deleteItem(PlayerEntity player, int slotIndex) {
        InventorySlotClipboard.deleteItem(player, slotIndex);
    }

    public static ItemStack getClipboard() {
        return InventorySlotClipboard.getClipboard();
    }

    // ========== Quick Move Delegation ==========

    public static void handleQuickMove(PlayerEntity player, int slotIndex) {
        InventoryQuickMoveHandler.handleQuickMove(player, slotIndex);
    }

    // ========== Collect & Consolidate Delegation ==========

    public static void handleCollectItems(PlayerEntity player, int slotIndex) {
        InventoryCollectHandler.handleCollectItems(player, slotIndex);
    }

    public static void handleCollectItemsFromCursorExcept(PlayerEntity player, ItemStack cursorItem, int excludeSlot) {
        InventoryCollectHandler.handleCollectItemsFromCursorExcept(player, cursorItem, excludeSlot);
    }

    public static void consolidateSameItems(PlayerEntity player, ItemStack referenceItem, int prioritySlot) {
        InventoryCollectHandler.consolidateSameItems(player, referenceItem, prioritySlot);
    }

    @Deprecated
    public static void handleCollectItemsFromCursor(PlayerEntity player, ItemStack cursorItem) {
        InventoryCollectHandler.handleCollectItemsFromCursor(player, cursorItem);
    }

    // ========== Slot Click Handling ==========

    /**
     * 인벤토리 슬롯 클릭 처리
     */
    public static void handleSlotClick(PlayerEntity player, int slotIndex, boolean isRightClick,
                                      ItemStack draggedStack, DraggedItemState dragState) {
        // 삭제 칸 클릭 (슬롯 인덱스 41)
        if (slotIndex == 41) {
            if (!dragState.isEmpty()) {
                ItemStack itemToDelete = dragState.getStack();
                LOGGER.debug("Deleted dragged item: {} x{}", itemToDelete.getItem(), itemToDelete.getCount());
                dragState.clear();
            }
            return;
        }

        ItemStack slotStack = player.getInventory().getStack(slotIndex);

        if (isRightClick) {
            handleRightClick(player, slotIndex, slotStack, draggedStack, dragState);
        } else {
            handleLeftClick(player, slotIndex, slotStack, draggedStack, dragState);
        }
    }

    private static void handleRightClick(PlayerEntity player, int slotIndex, ItemStack slotStack,
                                        ItemStack draggedStack, DraggedItemState dragState) {
        if (draggedStack.isEmpty()) {
            // 드래그 중이 아니면 절반 집기
            if (!slotStack.isEmpty()) {
                int count = slotStack.getCount();
                int halfCount = (count + 1) / 2;
                dragState.set(slotStack.split(halfCount));
                LOGGER.debug("Picked up half stack: {} x{}", dragState.getStack().getItem(), dragState.getStack().getCount());
            }
        } else {
            // 드래그 중이면 하나씩 놓기
            if (slotStack.isEmpty() || ItemStack.areItemsAndComponentsEqual(slotStack, draggedStack)) {
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(slotIndex, draggedStack.split(1));
                } else if (slotStack.getCount() < slotStack.getMaxCount()) {
                    slotStack.increment(1);
                    draggedStack.decrement(1);
                }
                if (draggedStack.isEmpty()) {
                    dragState.clear();
                    LOGGER.debug("Finished placing items one by one");
                }
            }
        }
    }

    private static void handleLeftClick(PlayerEntity player, int slotIndex, ItemStack slotStack,
                                        ItemStack draggedStack, DraggedItemState dragState) {
        if (draggedStack.isEmpty()) {
            // 드래그 중이 아니면 슬롯 아이템 집기
            if (!slotStack.isEmpty()) {
                dragState.set(slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                LOGGER.debug("Picked up item: {} x{}", dragState.getStack().getItem(), dragState.getStack().getCount());
            }
        } else {
            // 드래그 중이면 슬롯에 놓기
            if (slotStack.isEmpty()) {
                // 빈 슬롯에 놓기
                player.getInventory().setStack(slotIndex, draggedStack.copy());
                dragState.clear();
                LOGGER.debug("Placed item in empty slot");
            } else if (ItemStack.areItemsAndComponentsEqual(slotStack, draggedStack)) {
                // 같은 아이템이면 스택 합치기
                int spaceLeft = slotStack.getMaxCount() - slotStack.getCount();
                int toMove = Math.min(spaceLeft, draggedStack.getCount());
                slotStack.increment(toMove);
                draggedStack.decrement(toMove);
                if (draggedStack.isEmpty()) {
                    dragState.clear();
                }
                LOGGER.debug("Combined stacks, {} remaining", draggedStack.getCount());
            } else {
                // 다른 아이템이면 교환
                ItemStack temp = slotStack.copy();
                player.getInventory().setStack(slotIndex, draggedStack.copy());
                dragState.set(temp);
                LOGGER.debug("Swapped items");
            }
        }
    }

    /**
     * 드래그된 아이템 상태를 관리하는 헬퍼 클래스
     */
    public static class DraggedItemState {
        private ItemStack stack = ItemStack.EMPTY;

        public ItemStack getStack() {
            return stack;
        }

        public void set(ItemStack newStack) {
            this.stack = newStack;
        }

        public void clear() {
            this.stack = ItemStack.EMPTY;
        }

        public boolean isEmpty() {
            return stack.isEmpty();
        }
    }
}
