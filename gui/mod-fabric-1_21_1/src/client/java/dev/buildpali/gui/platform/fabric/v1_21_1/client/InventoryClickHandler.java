package dev.buildpali.gui.platform.fabric.v1_21_1.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ArmorItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 인벤토리 클릭 핸들러 - 통합 인벤토리 시스템 상호작용
 *
 * ============================================================
 * 중요: 인벤토리 + 마네킹 통합 처리
 * ============================================================
 *
 * 이 핸들러는 인벤토리와 마네킹의 모든 슬롯 클릭을 처리합니다.
 * 마네킹의 방어구 슬롯도 인벤토리의 일부이므로 동일하게 처리됩니다.
 *
 * 슬롯 매핑:
 * - 0-8: 핫바
 * - 9-35: 인벤토리
 * - 36: 발 (마네킹 표시)
 * - 37: 다리 (마네킹 표시)
 * - 38: 가슴 (마네킹 표시)
 * - 39: 머리 (마네킹 표시)
 * - 40: 왼손
 * - 41: 삭제칸 (가상 슬롯)
 *
 * 기능:
 * - handleSlotClick(): 모든 슬롯 클릭 (인벤토리 + 마네킹)
 * - handleQuickMove(): Shift+클릭 빠른 이동
 * - copyItem(), pasteItem(), cutItem(): 클립보드 기능
 * - handleCollectItems(): 더블클릭 아이템 모으기
 *
 * 데이터 소스:
 * - player.getInventory() (단일 진실 공급원)
 * - 마네킹 클릭 = 방어구 슬롯(36-39) 클릭
 * - 인벤토리 2D 그리드 = 모든 슬롯(0-40)
 */
@Environment(EnvType.CLIENT)
public class InventoryClickHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-inventory");

    // 포커싱된 슬롯
    private static int focusedSlot = -1;
    private static ItemStack clipboard = ItemStack.EMPTY;

    public static int getFocusedSlot() {
        return focusedSlot;
    }

    public static void setFocusedSlot(int slot) {
        focusedSlot = slot;
        LOGGER.info("Focused slot: {}", slot);
    }

    public static void clearFocus() {
        focusedSlot = -1;
    }

    /**
     * 컨텍스트 메뉴 액션
     */
    public static void cutItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            clipboard = slotStack.copy();
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.info("Cut item: {} x{}", clipboard.getItem(), clipboard.getCount());
        }
    }

    public static void copyItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            clipboard = slotStack.copy();
            LOGGER.info("Copied item: {} x{}", clipboard.getItem(), clipboard.getCount());
        }
    }

    public static void pasteItem(PlayerEntity player, int slotIndex) {
        if (clipboard.isEmpty()) return;

        ItemStack targetStack = player.getInventory().getStack(slotIndex);
        if (targetStack.isEmpty() || ItemStack.areItemsAndComponentsEqual(targetStack, clipboard)) {
            if (targetStack.isEmpty()) {
                player.getInventory().setStack(slotIndex, clipboard.copy());
                LOGGER.info("Pasted item: {} x{}", clipboard.getItem(), clipboard.getCount());
            } else {
                int spaceLeft = targetStack.getMaxCount() - targetStack.getCount();
                int toPaste = Math.min(spaceLeft, clipboard.getCount());
                targetStack.increment(toPaste);
                LOGGER.info("Added {} items from clipboard", toPaste);
            }
        }
    }

    public static void duplicateItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (slotStack.isEmpty()) return;

        // 빈 슬롯 찾아서 복제
        for (int i = 0; i < 41; i++) {
            if (i == slotIndex) continue;
            ItemStack targetSlot = player.getInventory().getStack(i);
            if (targetSlot.isEmpty()) {
                ItemStack duplicated = slotStack.copy();
                player.getInventory().setStack(i, duplicated);
                LOGGER.info("Duplicated item to slot {}: {} x{}", i, duplicated.getItem(), duplicated.getCount());
                return;
            }
        }
    }

    public static void deleteItem(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (!slotStack.isEmpty()) {
            LOGGER.info("Deleted item: {} x{}", slotStack.getItem(), slotStack.getCount());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
        }
    }

    public static ItemStack getClipboard() {
        return clipboard;
    }

    /**
     * 방어구 타입별 슬롯 매핑
     * 슬롯 36: 부팅 (FEET)
     * 슬롯 37: 레그 (LEGS)
     * 슬롯 38: 체스트 (CHEST)
     * 슬롯 39: 헬멧 (HEAD)
     * 슬롯 40: 왼손 (OFF_HAND)
     */
    private static int getArmorSlotForItem(ItemStack itemStack) {
        if (!(itemStack.getItem() instanceof ArmorItem)) {
            return -1;
        }

        ArmorItem armorItem = (ArmorItem) itemStack.getItem();
        switch (armorItem.getSlotType()) {
            case HEAD:
                return 39; // 헬멧
            case CHEST:
                return 38; // 체스트
            case LEGS:
                return 37; // 레그
            case FEET:
                return 36; // 부팅
            default:
                return -1;
        }
    }

    /**
     * Shift+클릭으로 빠른이동
     * 우선순위: 1. 방어구 입기 → 2. 빈 슬롯/병합 (슬롯 번호순)
     */
    public static void handleQuickMove(PlayerEntity player, int slotIndex) {
        ItemStack slotStack = player.getInventory().getStack(slotIndex);
        if (slotStack.isEmpty()) return;

        // 방어구는 최우선으로 입기 시도
        if (slotStack.getItem() instanceof ArmorItem) {
            if (moveToArmorSlots(player, slotIndex, slotStack)) {
                LOGGER.info("Quick moved armor to armor slot");
                return;
            }
        }

        // 방어구 입기 실패하면 다른 처리
        if (slotIndex < 9) {
            // 핫바 → 인벤토리로 이동
            if (!moveToInventoryWithMerge(player, slotIndex, slotStack)) {
                // 실패하면 왼손으로
                moveToOffhandSlot(player, slotIndex, slotStack);
            }
            LOGGER.info("Quick moved item from hotbar");
        } else if (slotIndex < 36) {
            // 인벤토리 → 핫바로 이동
            if (!moveToHotbarWithMerge(player, slotIndex, slotStack)) {
                // 실패하면 왼손으로
                moveToOffhandSlot(player, slotIndex, slotStack);
            }
            LOGGER.info("Quick moved item from inventory");
        } else {
            // 방어구 (슬롯 36-39) & 왼손 (슬롯 40) → 인벤토리로
            if (slotIndex >= 36 && slotIndex < 40) {
                // 방어구 슬롯 - 방어구만 인벤토리로 이동 가능
                if (slotStack.getItem() instanceof ArmorItem) {
                    moveToInventory(player, slotIndex, slotStack);
                    LOGGER.info("Quick moved armor to inventory");
                } else {
                    LOGGER.info("Cannot move non-armor item from armor slot {}", slotIndex);
                }
            } else if (slotIndex == 40) {
                // 왼손 슬롯 - 모든 아이템 인벤토리로 이동 가능
                moveToInventory(player, slotIndex, slotStack);
                LOGGER.info("Quick moved offhand item to inventory");
            }
        }
    }

    private static boolean moveToInventoryWithMerge(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        // 우선: 같은 아이템과 병합
        int remaining = slotStack.getCount();
        for (int i = 9; i < 36 && remaining > 0; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(invSlot, slotStack)) {
                int spaceLeft = invSlot.getMaxCount() - invSlot.getCount();
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, remaining);
                    invSlot.increment(toMove);
                    remaining -= toMove;
                }
            }
        }

        // 나중: 빈 슬롯에 아이템 배치
        for (int i = 9; i < 36 && remaining > 0; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (invSlot.isEmpty()) {
                int toMove = Math.min(remaining, slotStack.getMaxCount());
                ItemStack moved = slotStack.copy();
                moved.setCount(toMove);
                player.getInventory().setStack(i, moved);
                remaining -= toMove;
            }
        }

        // 모두 배치되었으면 원본 슬롯 비우기
        if (remaining == 0) {
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            return true;
        }

        // 남은 아이템 업데이트
        slotStack.setCount(remaining);
        return false;
    }

    private static boolean moveToHotbarWithMerge(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        // 우선: 같은 아이템과 병합
        int remaining = slotStack.getCount();
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack hotbarSlot = player.getInventory().getStack(i);
            if (ItemStack.areItemsAndComponentsEqual(hotbarSlot, slotStack)) {
                int spaceLeft = hotbarSlot.getMaxCount() - hotbarSlot.getCount();
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, remaining);
                    hotbarSlot.increment(toMove);
                    remaining -= toMove;
                }
            }
        }

        // 나중: 빈 슬롯에 아이템 배치
        for (int i = 0; i < 9 && remaining > 0; i++) {
            ItemStack hotbarSlot = player.getInventory().getStack(i);
            if (hotbarSlot.isEmpty()) {
                int toMove = Math.min(remaining, slotStack.getMaxCount());
                ItemStack moved = slotStack.copy();
                moved.setCount(toMove);
                player.getInventory().setStack(i, moved);
                remaining -= toMove;
            }
        }

        // 모두 배치되었으면 원본 슬롯 비우기
        if (remaining == 0) {
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            return true;
        }

        // 남은 아이템 업데이트
        slotStack.setCount(remaining);
        return false;
    }

    private static boolean moveToArmorSlots(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        // 방어구 타입 확인
        if (!(slotStack.getItem() instanceof ArmorItem)) {
            return false;
        }

        int armorSlot = getArmorSlotForItem(slotStack);
        if (armorSlot == -1) {
            return false;
        }

        // 해당 방어구 슬롯 확인
        ItemStack targetSlot = player.getInventory().getStack(armorSlot);

        // 같은 방어구가 이미 입혀있으면 벗어내기
        if (!targetSlot.isEmpty() && ItemStack.areItemsAndComponentsEqual(targetSlot, slotStack)) {
            // 현재 슬롯에 빈 공간이 있으면 교환
            if (slotStack.getCount() < slotStack.getMaxCount()) {
                ItemStack temp = targetSlot.copy();
                player.getInventory().setStack(armorSlot, slotStack.copy());
                player.getInventory().setStack(slotIndex, temp);
                LOGGER.info("Swapped {} in armor slot {}", slotStack.getItem(), armorSlot);
                return true;
            } else {
                // 현재 슬롯이 풀차있으면 인벤토리로 이동 시도
                moveToInventory(player, armorSlot, targetSlot);
                player.getInventory().setStack(armorSlot, slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                LOGGER.info("Unequipped {} from armor slot {}", targetSlot.getItem(), armorSlot);
                return true;
            }
        }

        // 슬롯이 비어있으면 입기
        if (targetSlot.isEmpty()) {
            player.getInventory().setStack(armorSlot, slotStack.copy());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.info("Equipped {} to armor slot {}", slotStack.getItem(), armorSlot);
            return true;
        } else {
            // 다른 종류의 방어구가 입혀있으면 교환
            ItemStack temp = targetSlot.copy();
            player.getInventory().setStack(armorSlot, slotStack.copy());
            player.getInventory().setStack(slotIndex, temp);
            LOGGER.info("Swapped {} in armor slot {}", slotStack.getItem(), armorSlot);
            return true;
        }
    }

    private static void moveToOffhandSlot(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        ItemStack offhandSlot = player.getInventory().getStack(40);
        if (offhandSlot.isEmpty()) {
            player.getInventory().setStack(40, slotStack.copy());
            player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
            LOGGER.info("Moved {} to offhand slot", slotStack.getItem());
        } else if (ItemStack.areItemsAndComponentsEqual(offhandSlot, slotStack)) {
            int spaceLeft = offhandSlot.getMaxCount() - offhandSlot.getCount();
            if (spaceLeft > 0) {
                int toMove = Math.min(spaceLeft, slotStack.getCount());
                offhandSlot.increment(toMove);
                slotStack.decrement(toMove);
                if (slotStack.isEmpty()) {
                    player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                }
                LOGGER.info("Merged {} to offhand slot", slotStack.getItem());
            }
        }
    }

    private static void moveToInventory(PlayerEntity player, int slotIndex, ItemStack slotStack) {
        for (int i = 9; i < 36; i++) {
            ItemStack invSlot = player.getInventory().getStack(i);
            if (invSlot.isEmpty()) {
                player.getInventory().setStack(i, slotStack.copy());
                player.getInventory().setStack(slotIndex, ItemStack.EMPTY);
                return;
            }
        }
    }

    /**
     * 더블클릭으로 같은 아이템 모으기
     */
    public static void handleCollectItems(PlayerEntity player, int slotIndex) {
        ItemStack sourceStack = player.getInventory().getStack(slotIndex);
        if (sourceStack.isEmpty()) return;

        int totalCount = sourceStack.getCount();

        // 전체 인벤토리에서 같은 아이템 찾기
        for (int i = 0; i < 41; i++) {
            if (i == slotIndex) continue;

            ItemStack otherStack = player.getInventory().getStack(i);
            if (!otherStack.isEmpty() && ItemStack.areItemsAndComponentsEqual(otherStack, sourceStack)) {
                // 스택에 공간이 있으면 이동
                int spaceLeft = sourceStack.getMaxCount() - totalCount;
                if (spaceLeft > 0) {
                    int toMove = Math.min(spaceLeft, otherStack.getCount());
                    totalCount += toMove;
                    otherStack.decrement(toMove);
                    if (otherStack.isEmpty()) {
                        player.getInventory().setStack(i, ItemStack.EMPTY);
                    }
                }
            }
        }

        // 소스 스택 업데이트
        sourceStack.setCount(totalCount);
        LOGGER.info("Collected items: {} total", totalCount);
    }

    /**
     * 인벤토리 슬롯 클릭 처리
     */
    public static void handleSlotClick(PlayerEntity player, int slotIndex, boolean isRightClick,
                                      ItemStack draggedStack, DraggedItemState dragState) {
        // 삭제 칸 클릭 (슬롯 인덱스 41)
        if (slotIndex == 41) {
            if (!dragState.isEmpty()) {
                ItemStack itemToDelete = dragState.getStack();
                LOGGER.info("Deleted dragged item: {} x{}", itemToDelete.getItem(), itemToDelete.getCount());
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
                LOGGER.info("Picked up half stack: {} x{}", draggedStack.getItem(), draggedStack.getCount());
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
                    LOGGER.info("Finished placing items one by one");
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
                LOGGER.info("Picked up item: {} x{}", draggedStack.getItem(), draggedStack.getCount());
            }
        } else {
            // 드래그 중이면 슬롯에 놓기
            if (slotStack.isEmpty()) {
                // 빈 슬롯에 놓기
                player.getInventory().setStack(slotIndex, draggedStack.copy());
                dragState.clear();
                LOGGER.info("Placed item in empty slot");
            } else if (ItemStack.areItemsAndComponentsEqual(slotStack, draggedStack)) {
                // 같은 아이템이면 스택 합치기
                int spaceLeft = slotStack.getMaxCount() - slotStack.getCount();
                int toMove = Math.min(spaceLeft, draggedStack.getCount());
                slotStack.increment(toMove);
                draggedStack.decrement(toMove);
                if (draggedStack.isEmpty()) {
                    dragState.clear();
                }
                LOGGER.info("Combined stacks, {} remaining", draggedStack.getCount());
            } else {
                // 다른 아이템이면 교환
                ItemStack temp = slotStack.copy();
                player.getInventory().setStack(slotIndex, draggedStack.copy());
                dragState.set(temp);
                LOGGER.info("Swapped items");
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

